package id.projectLatihan.skdmaster.data.repo

import androidx.room.withTransaction
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.core.ThresholdRule
import id.projectLatihan.skdmaster.data.backup.AutoBackupTrigger
import id.projectLatihan.skdmaster.data.db.AttemptEntity
import id.projectLatihan.skdmaster.data.db.AttemptItemEntity
import id.projectLatihan.skdmaster.data.db.QuestionDeckSeenEntity
import id.projectLatihan.skdmaster.data.db.QuestionStatEntity
import id.projectLatihan.skdmaster.data.db.SeenVariationEntity
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.domain.engine.QuestionResolutionService
import id.projectLatihan.skdmaster.domain.engine.generator.ResolveContext
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.AttemptStatus
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.PackAttemptStats
import id.projectLatihan.skdmaster.domain.repo.PracticeAttemptRequest
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import id.projectLatihan.skdmaster.domain.repo.StartLiveTestOutcome
import id.projectLatihan.skdmaster.domain.scoring.SkdScorer
import id.projectLatihan.skdmaster.domain.selector.LiveTestAvailability
import id.projectLatihan.skdmaster.domain.selector.LiveTestComposer
import id.projectLatihan.skdmaster.domain.selector.LiveTestCompositionResult
import id.projectLatihan.skdmaster.domain.selector.LiveTestScope
import id.projectLatihan.skdmaster.domain.selector.QuestionSourceFilter
import id.projectLatihan.skdmaster.domain.selector.QuestionStatSnapshot
import id.projectLatihan.skdmaster.domain.selector.SeenVariationInfo
import id.projectLatihan.skdmaster.domain.selector.SelectionCriteria
import id.projectLatihan.skdmaster.domain.selector.VariationMemoryResolver
import id.projectLatihan.skdmaster.domain.selector.WeightedQuestionSelector
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AttemptRepositoryImpl @Inject constructor(
    private val database: SkdDatabase,
    private val questionRepository: QuestionRepository,
    private val resolutionService: QuestionResolutionService,
    private val skdConfig: SkdConfig,
    private val clock: AppClock,
    private val randomProvider: RandomProvider,
    private val json: Json,
    private val dispatchers: AppDispatchers,
    private val autoBackupTrigger: AutoBackupTrigger,
) : AttemptRepository {

    override suspend fun createPracticeAttempt(
        title: String,
        mode: AttemptMode,
        profile: ThresholdProfile,
        category: TestCategory?,
        subCategories: Set<SubCategory>,
        packId: String?,
        questionCount: Int,
        endsAtEpochMs: Long?,
        onlyReviewed: Boolean,
    ): String = createConfiguredPracticeAttempt(
        PracticeAttemptRequest(
            title = title,
            mode = mode,
            profile = profile,
            category = category,
            subCategories = subCategories,
            packId = packId,
            questionCount = questionCount,
            endsAtEpochMs = endsAtEpochMs,
            onlyReviewed = onlyReviewed,
            boostWeakSubCategories = mode == AttemptMode.PRACTICE_TOPIC,
        ),
    )

    override suspend fun createConfiguredPracticeAttempt(
        request: PracticeAttemptRequest,
    ): String = withContext(dispatchers.io) {
        questionRepository.ensureBundledPacksLoaded()
        // C9: Filter & rank on lightweight metadata rows without loading payloadJson!
        val eligibleMetas = questionRepository.getEligibleQuestionMetas(
            category = request.category,
            subCategories = request.subCategories,
            packId = request.packId,
            onlyReviewed = request.onlyReviewed,
        )
        require(eligibleMetas.isNotEmpty()) { "Belum ada soal yang tersedia untuk filter ini." }

        val statsById = loadStatSnapshots()
        val bookmarkedIds = database.bookmarkDao()
            .observeTargetIds(LessonRepositoryImpl.BOOKMARK_TYPE_QUESTION)
            .first()
            .toSet()

        val now = clock.nowEpochMs()
        val sessionSeed = randomProvider.nextSessionSeed(now, request.title)
        val attemptId = "att-$now-${sessionSeed.toULong().toString(16)}"
        val rng = randomProvider.create(sessionSeed)

        val weaknessMap = if (request.boostWeakSubCategories) {
            WeightedQuestionSelector.computeSubCategoryWeakness(eligibleMetas, statsById)
        } else {
            emptyMap()
        }

        val applyDeck = request.mode != AttemptMode.PRACTICE_PACK &&
            request.source != QuestionSourceFilter.WRONG_BEFORE &&
            request.source != QuestionSourceFilter.BOOKMARKED
        val enableSpaced = request.mode == AttemptMode.PRACTICE_TOPIC || request.mode == AttemptMode.MINI_QUIZ
        val deckSeenStaticIds = if (applyDeck) database.questionMemoryDao().getAllDeckSeenIds().toSet() else emptySet()
        val seenVariations = loadSeenVariations()
        val exposedKeys = database.exposureLedgerDao().getAllKeys().toSet()
        val exposedFamilyIds = database.exposureLedgerDao().getAllFamilyIds().toSet()
        val currentSessionSeq = database.questionMemoryDao().getMaxSessionSeq() + 1
        val dueReviewConceptIds = if (enableSpaced) {
            eligibleMetas
                .filter { meta ->
                    meta.conceptId.isNotBlank() &&
                        meta.conceptId != meta.subCategory.name &&
                        WeightedQuestionSelector.isDueForSpacedReview(statsById[meta.id], now)
                }
                .map { it.conceptId }
                .toSet()
        } else {
            emptySet()
        }

        val targetLimit = if (request.mode == AttemptMode.PRACTICE_PACK) {
            eligibleMetas.size
        } else {
            request.questionCount.coerceAtMost(eligibleMetas.size)
        }
        val allowRepeat = request.allowRepeat ||
            request.source == QuestionSourceFilter.WRONG_BEFORE ||
            request.source == QuestionSourceFilter.BOOKMARKED

        val orderedMetas = WeightedQuestionSelector.selectOrdered(
            candidates = eligibleMetas,
            statsById = statsById,
            bookmarkedIds = bookmarkedIds,
            criteria = SelectionCriteria(
                source = request.source,
                difficulties = request.difficulties,
                onlyReviewed = request.onlyReviewed,
                boostWeakSubCategories = request.boostWeakSubCategories,
                applyStaticDeck = applyDeck,
                enableSpacedRepetition = enableSpaced,
                excludeSealedForTryOut = request.mode != AttemptMode.LIVE_TEST,
                permanentlyExposedKeys = exposedKeys,
                permanentlyExposedFamilyIds = exposedFamilyIds,
                dueReviewConceptIds = dueReviewConceptIds,
                allowRepeat = allowRepeat,
            ),
            nowEpochMs = now,
            subCategoryWeakness = weaknessMap,
            maxCount = (targetLimit * 3).coerceAtLeast(targetLimit + 30).coerceAtMost(eligibleMetas.size),
            rng = rng,
            deckSeenStaticIds = deckSeenStaticIds,
        )
        require(orderedMetas.isNotEmpty()) {
            "Stok soal baru habis untuk filter ini. Gunakan riwayat atau tombol \"Ulangi yang Salah\" untuk mengerjakan soal lama."
        }

        val payloadsById = questionRepository.getQuestionsByIds(orderedMetas.map { it.id }).associateBy { it.id }
        val ordered = orderedMetas.mapNotNull { payloadsById[it.id] }
        require(ordered.isNotEmpty()) { "Tidak ada soal yang cocok dengan filter sumber/tingkat ini." }

        val blockedFingerprints = questionRepository.getReportedVariationFingerprints()
        val resolvedPairs = resolveUniqueItems(
            candidates = ordered,
            attemptId = attemptId,
            limit = targetLimit,
            isLiveTest = request.mode == AttemptMode.LIVE_TEST,
            blockedVariationFingerprints = blockedFingerprints,
            seenVariations = seenVariations,
            currentSessionSeq = currentSessionSeq,
            permanentlyExposedKeys = exposedKeys,
            permanentlyExposedFamilyIds = exposedFamilyIds,
            allowRepeat = allowRepeat,
        )
        val items = resolvedPairs.map { it.first }
        require(items.isNotEmpty()) {
            "Stok variasi soal baru habis untuk filter ini (tidak didaur ulang diam-diam)."
        }

        val threshold = skdConfig.thresholdFor(request.profile)
        val attemptEntity = AttemptEntity(
            id = attemptId,
            mode = request.mode.name,
            title = request.title,
            startedAt = now,
            endsAtEpochMs = request.endsAtEpochMs,
            finishedAt = null,
            status = AttemptStatus.IN_PROGRESS.name,
            profile = request.profile.name,
            thresholdsJson = json.encodeToString(ThresholdRule.serializer(), threshold),
            scoreTwk = 0,
            scoreTiu = 0,
            scoreTkp = 0,
            total = 0,
            passed = false,
            currentPosition = 0,
            packId = request.packId,
        )

        // Note: exposure_ledger is written ONLY when items are actually displayed (markItemDisplayed),
        // so unused reservations in abandoned sessions are never permanently burned!
        database.withTransaction {
            database.attemptDao().insertAttempt(attemptEntity)
            database.attemptDao().insertItems(items)
        }
        attemptId
    }

    override suspend fun createDiagnosticAttempt(profile: ThresholdProfile): String =
        withContext(dispatchers.io) {
            questionRepository.ensureBundledPacksLoaded()
            val allMetas = questionRepository.getEligibleQuestionMetas()
            val exposedKeys = database.exposureLedgerDao().getAllKeys().toSet()
            val exposedFamilyIds = database.exposureLedgerDao().getAllFamilyIds().toSet()
            val blockedFps = questionRepository.getReportedVariationFingerprints()
            val seenVars = loadSeenVariations()
            val seq = database.questionMemoryDao().getMaxSessionSeq() + 1
            val now = clock.nowEpochMs()
            val seed = randomProvider.nextSessionSeed(now, "diagnostic")
            val attemptId = "diag-$now-${seed.toULong().toString(16)}"
            val rng = randomProvider.create(seed)

            val selectedMetas = mutableListOf<id.projectLatihan.skdmaster.domain.model.QuestionMeta>()
            for (sub in skdConfig.allQuotas().keys) {
                val pick = WeightedQuestionSelector.selectOrdered(
                    candidates = allMetas.filter { it.subCategory == sub },
                    statsById = emptyMap(),
                    bookmarkedIds = emptySet(),
                    criteria = SelectionCriteria(
                        source = QuestionSourceFilter.ALL,
                        excludeSealedForTryOut = true,
                        permanentlyExposedKeys = exposedKeys,
                        permanentlyExposedFamilyIds = exposedFamilyIds,
                        allowRepeat = false,
                    ),
                    nowEpochMs = now,
                    maxCount = 1,
                    rng = rng,
                ).firstOrNull()
                if (pick != null) selectedMetas.add(pick)
            }
            require(selectedMetas.isNotEmpty()) { "Stok soal baru habis untuk diagnostik awal." }
            val byId = questionRepository.getQuestionsByIds(selectedMetas.map { it.id }).associateBy { it.id }
            val ordered = selectedMetas.mapNotNull { byId[it.id] }
            val resolvedPairs = resolveUniqueItems(
                candidates = ordered,
                attemptId = attemptId,
                limit = ordered.size,
                isLiveTest = false,
                blockedVariationFingerprints = blockedFps,
                seenVariations = seenVars,
                currentSessionSeq = seq,
                permanentlyExposedKeys = exposedKeys,
                permanentlyExposedFamilyIds = exposedFamilyIds,
                allowRepeat = false,
            )
            require(resolvedPairs.isNotEmpty()) { "Gagal menyusun soal diagnostik baru." }
            val attemptEntity = AttemptEntity(
                id = attemptId,
                mode = AttemptMode.MINI_QUIZ.name,
                title = "Diagnostik Awal (${resolvedPairs.size} Soal)",
                startedAt = now,
                endsAtEpochMs = null,
                finishedAt = null,
                status = AttemptStatus.IN_PROGRESS.name,
                profile = profile.name,
                thresholdsJson = json.encodeToString(ThresholdRule.serializer(), skdConfig.thresholdFor(profile)),
                scoreTwk = 0,
                scoreTiu = 0,
                scoreTkp = 0,
                total = 0,
                passed = false,
                currentPosition = 0,
                packId = null,
            )
            database.withTransaction {
                database.attemptDao().insertAttempt(attemptEntity)
                database.attemptDao().insertItems(resolvedPairs.map { it.first })
            }
            attemptId
        }

    override suspend fun createTodayPracticeAttempt(
        profile: ThresholdProfile,
        focusSubCategories: List<SubCategory>,
        questionCount: Int,
        title: String,
    ): String = createConfiguredPracticeAttempt(
        PracticeAttemptRequest(
            title = title,
            mode = AttemptMode.PRACTICE_TOPIC,
            profile = profile,
            subCategories = focusSubCategories.toSet(),
            questionCount = questionCount,
            boostWeakSubCategories = true,
        ),
    )

    override suspend fun createSiblingQuestionAttempt(
        subCategory: SubCategory,
        profile: ThresholdProfile,
        conceptId: String,
    ): String = withContext(dispatchers.io) {
        questionRepository.ensureBundledPacksLoaded()
        val exposedKeys = database.exposureLedgerDao().getAllKeys().toSet()
        val exposedFamilyIds = database.exposureLedgerDao().getAllFamilyIds().toSet()
        val subMetas = questionRepository.getEligibleQuestionMetas(
            category = subCategory.category,
            subCategories = setOf(subCategory),
        )
        val sameConcept = if (conceptId.isNotBlank() && conceptId != subCategory.name) {
            WeightedQuestionSelector.selectOrdered(
                candidates = subMetas.filter { it.conceptId == conceptId },
                statsById = emptyMap(),
                bookmarkedIds = emptySet(),
                criteria = SelectionCriteria(
                    excludeSealedForTryOut = true,
                    permanentlyExposedKeys = exposedKeys,
                    permanentlyExposedFamilyIds = exposedFamilyIds,
                    allowRepeat = false,
                ),
                nowEpochMs = clock.nowEpochMs(),
                maxCount = 1,
                rng = randomProvider.create(randomProvider.nextSessionSeed(clock.nowEpochMs(), "sib-$conceptId")),
            )
        } else {
            emptyList()
        }
        val targetMeta = sameConcept.firstOrNull() ?: WeightedQuestionSelector.selectOrdered(
            candidates = subMetas,
            statsById = emptyMap(),
            bookmarkedIds = emptySet(),
            criteria = SelectionCriteria(
                excludeSealedForTryOut = true,
                permanentlyExposedKeys = exposedKeys,
                permanentlyExposedFamilyIds = exposedFamilyIds,
                allowRepeat = false,
            ),
            nowEpochMs = clock.nowEpochMs(),
            maxCount = 1,
            rng = randomProvider.create(randomProvider.nextSessionSeed(clock.nowEpochMs(), "sib-${subCategory.name}")),
        ).firstOrNull() ?: error("Stok soal saudara baru untuk ${subCategory.displayTitle} sudah habis.")
        val stored = questionRepository.getQuestionsByIds(listOf(targetMeta.id))
        require(stored.isNotEmpty()) { "Soal saudara tidak ditemukan." }
        val now = clock.nowEpochMs()
        val seed = randomProvider.nextSessionSeed(now, "sib-att-${targetMeta.id}")
        val attemptId = "sib-$now-${seed.toULong().toString(16)}"
        val resolvedPairs = resolveUniqueItems(
            candidates = stored,
            attemptId = attemptId,
            limit = 1,
            isLiveTest = false,
            blockedVariationFingerprints = questionRepository.getReportedVariationFingerprints(),
            seenVariations = loadSeenVariations(),
            currentSessionSeq = database.questionMemoryDao().getMaxSessionSeq() + 1,
            permanentlyExposedKeys = exposedKeys,
            permanentlyExposedFamilyIds = exposedFamilyIds,
            allowRepeat = false,
        )
        require(resolvedPairs.isNotEmpty()) { "Stok variasi soal saudara baru sudah habis." }
        val attemptEntity = AttemptEntity(
            id = attemptId,
            mode = AttemptMode.MINI_QUIZ.name,
            title = "Soal Saudara • ${subCategory.displayTitle}",
            startedAt = now,
            endsAtEpochMs = null,
            finishedAt = null,
            status = AttemptStatus.IN_PROGRESS.name,
            profile = profile.name,
            thresholdsJson = json.encodeToString(ThresholdRule.serializer(), skdConfig.thresholdFor(profile)),
            scoreTwk = 0,
            scoreTiu = 0,
            scoreTkp = 0,
            total = 0,
            passed = false,
            currentPosition = 0,
            packId = null,
        )
        database.withTransaction {
            database.attemptDao().insertAttempt(attemptEntity)
            database.attemptDao().insertItems(resolvedPairs.map { it.first })
        }
        attemptId
    }

    override suspend fun createWrongRetryAttempt(
        sourceAttemptId: String,
        profile: ThresholdProfile,
    ): String = withContext(dispatchers.io) {
        val sourceItems = getAttemptItems(sourceAttemptId)
        val wrongIds = sourceItems
            .filter { item ->
                val earned = item.resolved.scoreForOption(item.selectedOptionId)
                item.selectedOptionId == null || earned < item.resolved.maxOptionScore
            }
            .map { it.questionId }
            .distinct()
        require(wrongIds.isNotEmpty()) { "Semua soal pada sesi sebelumnya sudah optimal." }

        val byId = questionRepository.getQuestionsByIds(wrongIds)
            .filter { it.active && !it.reportedWrong }
            .associateBy { it.id }
        val candidates = wrongIds.mapNotNull { byId[it] }
        require(candidates.isNotEmpty()) { "Soal yang salah sudah tidak aktif atau dilaporkan salah." }

        val now = clock.nowEpochMs()
        val sessionSeed = randomProvider.nextSessionSeed(now, "retry-$sourceAttemptId")
        val attemptId = "att-$now-${sessionSeed.toULong().toString(16)}"
        val rng = randomProvider.create(sessionSeed)

        val blockedFingerprints = questionRepository.getReportedVariationFingerprints()
        val seenVariations = loadSeenVariations()
        val currentSessionSeq = database.questionMemoryDao().getMaxSessionSeq() + 1
        // Explicit repeat mode ("Ulangi yang Salah"): allowRepeat = true bypasses exposure_ledger
        val resolvedPairs = resolveUniqueItems(
            candidates = candidates.shuffled(rng),
            attemptId = attemptId,
            limit = candidates.size,
            isLiveTest = false,
            blockedVariationFingerprints = blockedFingerprints,
            seenVariations = seenVariations,
            currentSessionSeq = currentSessionSeq,
            allowRepeat = true,
        )
        val items = resolvedPairs.map { it.first }
        require(items.isNotEmpty()) { "Gagal menyiapkan ulang soal yang salah." }

        val threshold = skdConfig.thresholdFor(profile)
        val attemptEntity = AttemptEntity(
            id = attemptId,
            mode = AttemptMode.PRACTICE_TOPIC.name,
            title = "Ulangi yang Salah (${items.size} Soal)",
            startedAt = now,
            endsAtEpochMs = null,
            finishedAt = null,
            status = AttemptStatus.IN_PROGRESS.name,
            profile = profile.name,
            thresholdsJson = json.encodeToString(ThresholdRule.serializer(), threshold),
            scoreTwk = 0,
            scoreTiu = 0,
            scoreTkp = 0,
            total = 0,
            passed = false,
            currentPosition = 0,
            packId = null,
        )
        database.withTransaction {
            database.attemptDao().insertAttempt(attemptEntity)
            database.attemptDao().insertItems(items)
        }
        attemptId
    }

    override suspend fun createSameAttemptReplay(
        sourceAttemptId: String,
        profile: ThresholdProfile,
    ): String = withContext(dispatchers.io) {
        val sourceItems = getAttemptItems(sourceAttemptId)
        require(sourceItems.isNotEmpty()) { "Sesi sebelumnya tidak memiliki soal." }
        val now = clock.nowEpochMs()
        val seed = randomProvider.nextSessionSeed(now, "replay-$sourceAttemptId")
        val attemptId = "rep-$now-${seed.toULong().toString(16)}"
        val threshold = skdConfig.thresholdFor(profile)
        val attemptEntity = AttemptEntity(
            id = attemptId,
            mode = AttemptMode.PRACTICE_TOPIC.name,
            title = "Kerjakan Soal Sama (${sourceItems.size} Soal)",
            startedAt = now,
            endsAtEpochMs = null,
            finishedAt = null,
            status = AttemptStatus.IN_PROGRESS.name,
            profile = profile.name,
            thresholdsJson = json.encodeToString(ThresholdRule.serializer(), threshold),
            scoreTwk = 0,
            scoreTiu = 0,
            scoreTkp = 0,
            total = 0,
            passed = false,
            currentPosition = 0,
            packId = null,
        )
        val replayItems = sourceItems.mapIndexed { idx, old ->
            AttemptItemEntity(
                id = "$attemptId#$idx",
                attemptId = attemptId,
                position = idx,
                questionId = old.questionId,
                seed = old.seed,
                resolvedJson = json.encodeToString(ResolvedQuestion.serializer(), old.resolved),
                selectedOptionId = null,
                scoreEarned = 0,
                flagged = false,
                timeSpentMs = 0L,
                answeredAt = null,
                category = old.resolved.category.name,
                subCategory = old.resolved.subCategory.name,
                maxScore = old.resolved.maxOptionScore,
            )
        }
        database.withTransaction {
            database.attemptDao().insertAttempt(attemptEntity)
            database.attemptDao().insertItems(replayItems)
        }
        attemptId
    }

    override suspend fun createSingleQuestionReplayAttempt(
        questionId: String,
        profile: ThresholdProfile,
    ): String = withContext(dispatchers.io) {
        val stored = questionRepository.getQuestionsByIds(listOf(questionId))
        require(stored.isNotEmpty()) { "Soal tidak ditemukan di bank lokal." }
        val now = clock.nowEpochMs()
        val seed = randomProvider.nextSessionSeed(now, "replay-q-$questionId")
        val attemptId = "repq-$now-${seed.toULong().toString(16)}"
        val resolvedPairs = resolveUniqueItems(
            candidates = stored,
            attemptId = attemptId,
            limit = 1,
            isLiveTest = false,
            allowRepeat = true,
        )
        require(resolvedPairs.isNotEmpty()) { "Gagal memuat ulang soal ini." }
        val attemptEntity = AttemptEntity(
            id = attemptId,
            mode = AttemptMode.MINI_QUIZ.name,
            title = "Kerjakan Soal yang Sama",
            startedAt = now,
            endsAtEpochMs = null,
            finishedAt = null,
            status = AttemptStatus.IN_PROGRESS.name,
            profile = profile.name,
            thresholdsJson = json.encodeToString(ThresholdRule.serializer(), skdConfig.thresholdFor(profile)),
            scoreTwk = 0,
            scoreTiu = 0,
            scoreTkp = 0,
            total = 0,
            passed = false,
            currentPosition = 0,
            packId = null,
        )
        database.withTransaction {
            database.attemptDao().insertAttempt(attemptEntity)
            database.attemptDao().insertItems(resolvedPairs.map { it.first })
        }
        attemptId
    }

    override suspend fun countMatchingQuestions(request: PracticeAttemptRequest): Int = withContext(dispatchers.io) {
        val eligible = questionRepository.getEligibleQuestionMetas(
            category = request.category,
            subCategories = request.subCategories,
            packId = request.packId,
            onlyReviewed = request.onlyReviewed,
        )
        val statsById = loadStatSnapshots()
        val bookmarkedIds = database.bookmarkDao()
            .observeTargetIds(LessonRepositoryImpl.BOOKMARK_TYPE_QUESTION)
            .first()
            .toSet()
        val exposedKeys = database.exposureLedgerDao().getAllKeys().toSet()
        val exposedFamilyIds = database.exposureLedgerDao().getAllFamilyIds().toSet()
        val allowRepeat = request.allowRepeat ||
            request.source == QuestionSourceFilter.WRONG_BEFORE ||
            request.source == QuestionSourceFilter.BOOKMARKED
        WeightedQuestionSelector.filterEligible(
            candidates = eligible,
            statsById = statsById,
            bookmarkedIds = bookmarkedIds,
            criteria = SelectionCriteria(
                source = request.source,
                difficulties = request.difficulties,
                onlyReviewed = request.onlyReviewed,
                boostWeakSubCategories = false,
                excludeSealedForTryOut = request.mode != AttemptMode.LIVE_TEST,
                permanentlyExposedKeys = exposedKeys,
                permanentlyExposedFamilyIds = exposedFamilyIds,
                allowRepeat = allowRepeat,
            ),
        ).size
    }

    override fun observePackAttemptStats(): Flow<Map<String, PackAttemptStats>> =
        database.attemptDao().observePackStats().map { rows ->
            rows.associate { row ->
                row.packId to PackAttemptStats(
                    packId = row.packId,
                    attemptCount = row.attemptCount,
                    bestScore = row.bestScore,
                    lastFinishedAt = row.lastFinishedAt,
                )
            }
        }

    override suspend fun inspectLiveTestAvailability(
        scope: LiveTestScope,
        useVisualImpairmentDuration: Boolean,
        onlyReviewed: Boolean,
        dailyTargetQuestions: Int,
    ): LiveTestAvailability = withContext(dispatchers.io) {
        questionRepository.ensureBundledPacksLoaded()
        // C9: Inspect availability on lightweight metadata rows without payloadJson!
        val eligibleMetas = questionRepository.getEligibleQuestionMetas(onlyReviewed = onlyReviewed)
        val exposedKeys = database.exposureLedgerDao().getAllKeys().toSet()
        val exposedFamilyIds = database.exposureLedgerDao().getAllFamilyIds().toSet()
        LiveTestComposer.inspectAvailability(
            config = skdConfig,
            scope = scope,
            eligibleQuestions = eligibleMetas,
            useVisualImpairmentDuration = useVisualImpairmentDuration,
            permanentlyExposedKeys = exposedKeys,
            dailyTargetQuestions = dailyTargetQuestions,
            permanentlyExposedFamilyIds = exposedFamilyIds,
        )
    }

    override suspend fun startLiveTestAttempt(
        scope: LiveTestScope,
        profile: ThresholdProfile,
        useVisualImpairmentDuration: Boolean,
        allowMiniProportional: Boolean,
        onlyReviewed: Boolean,
    ): StartLiveTestOutcome = withContext(dispatchers.io) {
        questionRepository.ensureBundledPacksLoaded()
        val eligibleMetas = questionRepository.getEligibleQuestionMetas(onlyReviewed = onlyReviewed)
        val statsById = loadStatSnapshots()
        val now = clock.nowEpochMs()
        val sessionSeed = randomProvider.nextSessionSeed(now, "livetest-${scope.name}")
        val attemptId = "lt-$now-${sessionSeed.toULong().toString(16)}"
        val rng = randomProvider.create(sessionSeed)

        val blockedFingerprints = questionRepository.getReportedVariationFingerprints()
        val deckSeenStaticIds = database.questionMemoryDao().getAllDeckSeenIds().toSet()
        val seenVariations = loadSeenVariations()
        val exposedKeys = database.exposureLedgerDao().getAllKeys().toSet()
        val exposedFamilyIds = database.exposureLedgerDao().getAllFamilyIds().toSet()
        val currentSessionSeq = database.questionMemoryDao().getMaxSessionSeq() + 1

        val preAvail = LiveTestComposer.inspectAvailability(
            config = skdConfig,
            scope = scope,
            eligibleQuestions = eligibleMetas,
            useVisualImpairmentDuration = useVisualImpairmentDuration,
            permanentlyExposedKeys = exposedKeys,
            permanentlyExposedFamilyIds = exposedFamilyIds,
        )
        if (!preAvail.canRunFull && !allowMiniProportional) {
            return@withContext StartLiveTestOutcome.Shortage(preAvail)
        }
        // Only load payloadJson for unexposed candidate IDs (and all dynamic TIU items)
        val neededIds = eligibleMetas.filter { m ->
            m.kind != QuestionKind.STATIC ||
                ("STATIC:${m.id}" !in exposedKeys && (m.familyId.isBlank() || m.familyId !in exposedFamilyIds))
        }.map { it.id }
        val eligible = questionRepository.getQuestionsByIds(neededIds)

        val patternCounter = java.util.concurrent.atomic.AtomicInteger(currentSessionSeq)
        val result = LiveTestComposer.compose(
            config = skdConfig,
            scope = scope,
            eligibleQuestions = eligible,
            statsById = statsById,
            nowEpochMs = now,
            attemptId = attemptId,
            useVisualImpairmentDuration = useVisualImpairmentDuration,
            allowMiniProportional = allowMiniProportional,
            rng = rng,
            blockedVariationFingerprints = blockedFingerprints,
            deckSeenStaticIds = deckSeenStaticIds,
            seenVariations = seenVariations,
            currentSessionSeq = currentSessionSeq,
            permanentlyExposedKeys = exposedKeys,
            permanentlyExposedFamilyIds = exposedFamilyIds,
            resolve = { q, seed ->
                resolutionService.resolve(
                    q,
                    seed,
                    ResolveContext(
                        isLiveTest = true,
                        preferredPatternIndex = patternCounter.getAndIncrement(),
                    ),
                )
            },
        )

        when (result) {
            is LiveTestCompositionResult.Shortage -> StartLiveTestOutcome.Shortage(result.availability)
            is LiveTestCompositionResult.Ready -> {
                val scopeLabel = when (scope) {
                    LiveTestScope.FULL_SKD -> if (result.isMiniProportional) {
                        "Live Test Mini SKD (${result.items.size} Soal)"
                    } else {
                        "Live Test SKD Penuh (${result.items.size} Soal)"
                    }
                    LiveTestScope.TWK_ONLY -> "Live Test TWK (${result.items.size} Soal)"
                    LiveTestScope.TIU_ONLY -> "Live Test TIU (${result.items.size} Soal)"
                    LiveTestScope.TKP_ONLY -> "Live Test TKP (${result.items.size} Soal)"
                }
                val endsAt = now + result.durationMinutes * 60_000L
                val threshold = skdConfig.thresholdFor(profile)
                val attemptEntity = AttemptEntity(
                    id = attemptId,
                    mode = AttemptMode.LIVE_TEST.name,
                    title = scopeLabel,
                    startedAt = now,
                    endsAtEpochMs = endsAt,
                    finishedAt = null,
                    status = AttemptStatus.IN_PROGRESS.name,
                    profile = profile.name,
                    thresholdsJson = json.encodeToString(ThresholdRule.serializer(), threshold),
                    scoreTwk = 0,
                    scoreTiu = 0,
                    scoreTkp = 0,
                    total = 0,
                    passed = false,
                    currentPosition = 0,
                    packId = null,
                )
                val itemEntities = result.items.map { item ->
                    AttemptItemEntity(
                        id = "$attemptId#${item.position}",
                        attemptId = attemptId,
                        position = item.position,
                        questionId = item.questionId,
                        seed = item.seed,
                        resolvedJson = json.encodeToString(ResolvedQuestion.serializer(), item.resolved),
                        selectedOptionId = null,
                        scoreEarned = 0,
                        flagged = false,
                        timeSpentMs = 0L,
                        answeredAt = null,
                        category = item.resolved.category.name,
                        subCategory = item.resolved.subCategory.name,
                        maxScore = item.resolved.maxOptionScore,
                    )
                }
                // Memory & exposure_ledger are recorded only when items are actually displayed (markItemDisplayed)
                database.withTransaction {
                    database.attemptDao().insertAttempt(attemptEntity)
                    database.attemptDao().insertItems(itemEntities)
                }
                StartLiveTestOutcome.Started(attemptId)
            }
        }
    }

    override fun observeLatestInProgressLiveTest(): Flow<AttemptRecord?> =
        database.attemptDao().observeLatestInProgressLiveTest().map { it?.toDomain() }

    override fun observeLatestInProgressAttempt(): Flow<AttemptRecord?> =
        database.attemptDao().observeLatestInProgress().map { it?.toDomain() }

    override suspend fun autoFinishExpiredLiveTests(): List<String> = withContext(dispatchers.io) {
        val now = clock.nowEpochMs()
        val expired = database.attemptDao().getExpiredInProgressAttempts(now)
        val finishedIds = mutableListOf<String>()
        for (attempt in expired) {
            finishAttempt(attempt.id)
            finishedIds.add(attempt.id)
        }
        finishedIds
    }

    override fun observeAttempt(attemptId: String): Flow<AttemptRecord?> =
        database.attemptDao().observeAttempt(attemptId).map { it?.toDomain() }

    override fun observeAttemptItems(attemptId: String): Flow<List<AttemptItemRecord>> =
        database.attemptDao().observeItems(attemptId).map { list -> list.mapNotNull { it.toDomain(json) } }

    override suspend fun getAttempt(attemptId: String): AttemptRecord? = withContext(dispatchers.io) {
        database.attemptDao().getAttempt(attemptId)?.toDomain()
    }

    override suspend fun getAttemptItems(attemptId: String): List<AttemptItemRecord> = withContext(dispatchers.io) {
        database.attemptDao().getItems(attemptId).mapNotNull { it.toDomain(json) }
    }

    override suspend fun recordAnswer(
        attemptId: String,
        itemId: String,
        selectedOptionId: String?,
        timeSpentDeltaMs: Long,
        updateQuestionStat: Boolean,
        confidence: String,
    ) = withContext(dispatchers.io) {
        val dao = database.attemptDao()
        val now = clock.nowEpochMs()
        database.withTransaction {
            val attempt = dao.getAttempt(attemptId) ?: return@withTransaction
            if (attempt.status != AttemptStatus.IN_PROGRESS.name) return@withTransaction
            val item = dao.getItem(itemId) ?: return@withTransaction
            val resolved = json.decodeFromString(ResolvedQuestion.serializer(), item.resolvedJson)
            val earned = resolved.scoreForOption(selectedOptionId)
            val nextOrderIndex = if (selectedOptionId != null && item.answerOrderIndex < 0) {
                dao.getMaxAnswerOrderIndex(attemptId) + 1
            } else {
                item.answerOrderIndex
            }
            dao.updateItemAnswer(
                itemId = itemId,
                selectedOptionId = selectedOptionId,
                scoreEarned = earned,
                timeSpentDeltaMs = timeSpentDeltaMs.coerceAtLeast(0L),
                answeredAt = if (selectedOptionId != null) now else null,
                confidence = confidence,
                answerOrderIndex = nextOrderIndex,
            )
            if (updateQuestionStat && selectedOptionId != null) {
                // Lucky guesses marked TEBAK never graduate mastery/spaced repetition!
                val statScore = if (confidence == "TEBAK") 0 else earned
                upsertStatForItem(item.questionId, statScore, resolved.maxOptionScore, now)
            }
            val isDeferredMode = attempt.mode == AttemptMode.LIVE_TEST.name || attempt.mode == AttemptMode.PRACTICE_PACK.name
            if (!isDeferredMode) {
                if (selectedOptionId != null && (earned < resolved.maxOptionScore || confidence == "TEBAK")) {
                    val concept = database.questionDao().getById(item.questionId)?.conceptId
                        ?.takeIf { it.isNotBlank() } ?: resolved.subCategory.name
                    database.mistakeEntryDao().upsert(
                        id.projectLatihan.skdmaster.data.db.MistakeEntryEntity(
                            attemptItemId = itemId,
                            questionId = item.questionId,
                            subCategory = resolved.subCategory.name,
                            conceptId = concept,
                            cause = "",
                            createdAt = now,
                            resolved = false,
                        ),
                    )
                } else if (selectedOptionId != null && earned >= resolved.maxOptionScore && confidence != "TEBAK") {
                    database.mistakeEntryDao().deleteByAttemptItemId(itemId)
                }
            }
        }
    }

    override suspend fun toggleFlag(itemId: String, flagged: Boolean) {
        withContext(dispatchers.io) {
            database.attemptDao().updateItemFlag(itemId, flagged)
        }
    }

    override suspend fun recordTimeSpent(itemId: String, timeSpentDeltaMs: Long) {
        val safeDelta = timeSpentDeltaMs.coerceAtLeast(0L)
        if (safeDelta <= 0L) return
        withContext(dispatchers.io) {
            database.attemptDao().addItemTimeSpent(itemId, safeDelta)
        }
    }

    private val sessionSeqByAttempt = java.util.concurrent.ConcurrentHashMap<String, Int>()

    override suspend fun markItemDisplayed(attemptId: String, itemId: String) {
        withContext(dispatchers.io) {
            val now = clock.nowEpochMs()
            database.withTransaction {
                val item = database.attemptDao().getItem(itemId) ?: return@withTransaction
                val attempt = database.attemptDao().getAttempt(attemptId) ?: return@withTransaction
                val resolved = runCatching {
                    json.decodeFromString(ResolvedQuestion.serializer(), item.resolvedJson)
                }.getOrNull() ?: return@withTransaction
                val exposureKey = if (resolved.kind == QuestionKind.STATIC) {
                    "STATIC:${item.questionId}"
                } else {
                    "VAR:${resolved.variationFingerprint()}"
                }
                val meta = database.questionDao().getById(item.questionId)
                val resolvedFamily = if (resolved.kind == QuestionKind.STATIC) {
                    resolved.familyId.ifBlank { meta?.familyId?.ifBlank { item.questionId } ?: item.questionId }
                } else {
                    resolved.familyId
                }
                database.exposureLedgerDao().insertIgnore(
                    id.projectLatihan.skdmaster.data.db.ExposureLedgerEntity(
                        exposureKey = exposureKey,
                        questionId = item.questionId,
                        familyId = resolvedFamily,
                        conceptId = meta?.conceptId?.ifBlank { resolved.subCategory.name } ?: resolved.subCategory.name,
                        kind = resolved.kind.name,
                        subCategory = resolved.subCategory.name,
                        displayedAt = now,
                        attemptId = attemptId,
                        mode = attempt.mode,
                    ),
                )
                if (resolved.kind != QuestionKind.STATIC) {
                    val seq = sessionSeqByAttempt[attemptId] ?: (database.questionMemoryDao().getMaxSessionSeq() + 1)
                        .also { sessionSeqByAttempt[attemptId] = it }
                    database.questionMemoryDao().upsertSeenVariations(
                        listOf(
                            SeenVariationEntity(
                                fingerprint = resolved.variationFingerprint(),
                                questionId = item.questionId,
                                subCategory = resolved.subCategory.name,
                                lastSessionSeq = seq,
                                lastSeenAt = now,
                            ),
                        ),
                    )
                } else {
                    database.questionMemoryDao().upsertDeckSeen(
                        listOf(QuestionDeckSeenEntity(resolved.subCategory.name, item.questionId, now)),
                    )
                }
            }
        }
    }

    override suspend fun updateCurrentPosition(attemptId: String, position: Int) {
        withContext(dispatchers.io) {
            database.attemptDao().updateCurrentPosition(attemptId, position)
        }
    }

    override suspend fun finishAttempt(attemptId: String): AttemptRecord = withContext(dispatchers.io) {
        val dao = database.attemptDao()
        val now = clock.nowEpochMs()
        val (didComplete, record) = database.withTransaction {
            val entity = dao.getAttempt(attemptId) ?: error("Attempt not found: $attemptId")
            if (entity.status != AttemptStatus.IN_PROGRESS.name) {
                val items = dao.getItems(attemptId).mapNotNull { it.toDomain(json) }
                val isFull = AttemptMode.valueOf(entity.mode) == AttemptMode.LIVE_TEST &&
                    SkdScorer.isFullSkdAttempt(items, skdConfig)
                return@withTransaction false to entity.toDomain(isFullSkd = isFull)
            }
            val items = dao.getItems(attemptId).mapNotNull { it.toDomain(json) }
            val threshold = json.decodeFromString(ThresholdRule.serializer(), entity.thresholdsJson)
            val mode = AttemptMode.valueOf(entity.mode)
            val isFullSkd = mode == AttemptMode.LIVE_TEST && SkdScorer.isFullSkdAttempt(items, skdConfig)
            val summary = SkdScorer.scoreAttempt(items, threshold, evaluateThresholds = isFullSkd)
            val updatedRows = dao.completeAttemptIfInProgress(
                attemptId = attemptId,
                status = AttemptStatus.COMPLETED.name,
                finishedAt = now,
                scoreTwk = summary.scoreTwk,
                scoreTiu = summary.scoreTiu,
                scoreTkp = summary.scoreTkp,
                total = summary.totalScore,
                passed = summary.passed,
            )
            val shouldCommitStatsAtFinish = mode == AttemptMode.LIVE_TEST || mode == AttemptMode.PRACTICE_PACK
            if (updatedRows == 1 && shouldCommitStatsAtFinish) {
                val timedOut = entity.endsAtEpochMs != null && now >= entity.endsAtEpochMs
                val mistakeBatch = mutableListOf<id.projectLatihan.skdmaster.data.db.MistakeEntryEntity>()
                for (item in items) {
                    if (item.selectedOptionId != null) {
                        val earned = item.resolved.scoreForOption(item.selectedOptionId)
                        val statScore = if (item.confidence == "TEBAK") 0 else earned
                        upsertStatForItem(item.questionId, statScore, item.resolved.maxOptionScore, now)
                        if (earned < item.resolved.maxOptionScore || item.confidence == "TEBAK") {
                            mistakeBatch.add(
                                id.projectLatihan.skdmaster.data.db.MistakeEntryEntity(
                                    attemptItemId = item.id,
                                    questionId = item.questionId,
                                    subCategory = item.resolved.subCategory.name,
                                    conceptId = database.questionDao().getById(item.questionId)?.conceptId
                                        ?.takeIf { it.isNotBlank() } ?: item.resolved.subCategory.name,
                                    cause = "",
                                    createdAt = now,
                                    resolved = false,
                                ),
                            )
                        }
                    } else {
                        // Also record unanswered/timed-out items in Mistake Book so user can review them
                        mistakeBatch.add(
                            id.projectLatihan.skdmaster.data.db.MistakeEntryEntity(
                                attemptItemId = item.id,
                                questionId = item.questionId,
                                subCategory = item.resolved.subCategory.name,
                                conceptId = database.questionDao().getById(item.questionId)?.conceptId
                                    ?.takeIf { it.isNotBlank() } ?: item.resolved.subCategory.name,
                                cause = if (timedOut) id.projectLatihan.skdmaster.domain.model.MistakeCause.KEHABISAN_WAKTU.name else "",
                                createdAt = now,
                                resolved = false,
                            ),
                        )
                    }
                }
                if (mistakeBatch.isNotEmpty()) {
                    database.mistakeEntryDao().upsertAll(mistakeBatch)
                }
            }
            val finalRecord = dao.getAttempt(attemptId)?.toDomain(isFullSkd = isFullSkd)
                ?: error("Attempt missing after finish: $attemptId")
            (updatedRows == 1) to finalRecord
        }
        if (didComplete) {
            autoBackupTrigger.runIfConfigured()
        }
        record
    }

    override fun observeRecentAttempts(limit: Int): Flow<List<AttemptRecord>> =
        database.attemptDao().observeRecentAttempts(limit).map { list -> list.map { it.toDomain() } }

    private fun resolveUniqueItems(
        candidates: List<StoredQuestion>,
        attemptId: String,
        limit: Int,
        isLiveTest: Boolean,
        blockedVariationFingerprints: Set<String> = emptySet(),
        seenVariations: Map<String, SeenVariationInfo> = emptyMap(),
        currentSessionSeq: Int = 1,
        permanentlyExposedKeys: Set<String> = emptySet(),
        permanentlyExposedFamilyIds: Set<String> = emptySet(),
        allowRepeat: Boolean = false,
    ): List<Pair<AttemptItemEntity, ResolvedQuestion>> {
        val seenRendered = HashSet<String>()
        val usedFamilyIds = HashSet<String>()
        val items = mutableListOf<Pair<AttemptItemEntity, ResolvedQuestion>>()
        for (candidate in candidates) {
            if (items.size >= limit) break
            val position = items.size
            val ctx = ResolveContext(
                isLiveTest = isLiveTest,
                preferredPatternIndex = currentSessionSeq + position,
            )
            val chosen = VariationMemoryResolver.resolveWithMemory(
                candidate = candidate,
                attemptId = attemptId,
                position = position,
                seenRendered = seenRendered,
                blockedVariationFingerprints = blockedVariationFingerprints,
                seenVariations = seenVariations,
                currentSessionSeq = currentSessionSeq,
                permanentlyExposedKeys = permanentlyExposedKeys,
                allowRepeat = allowRepeat,
                permanentlyExposedFamilyIds = if (allowRepeat) emptySet() else (permanentlyExposedFamilyIds + usedFamilyIds),
                resolve = { q, seed -> resolutionService.resolve(q, seed, ctx) },
            ) ?: continue
            val (qSeed, resolved) = chosen
            seenRendered.add(resolved.renderedDedupKey())
            if (resolved.familyId.isNotBlank()) usedFamilyIds.add(resolved.familyId)

            items.add(
                AttemptItemEntity(
                    id = "$attemptId#$position",
                    attemptId = attemptId,
                    position = position,
                    questionId = candidate.id,
                    seed = qSeed,
                    resolvedJson = json.encodeToString(ResolvedQuestion.serializer(), resolved),
                    selectedOptionId = null,
                    scoreEarned = 0,
                    flagged = false,
                    timeSpentMs = 0L,
                    answeredAt = null,
                    category = resolved.category.name,
                    subCategory = resolved.subCategory.name,
                    maxScore = resolved.maxOptionScore,
                ) to resolved,
            )
        }
        return items
    }

    private suspend fun loadSeenVariations(): Map<String, SeenVariationInfo> =
        database.questionMemoryDao().getAllSeenVariations().associate { row ->
            row.fingerprint to SeenVariationInfo(
                fingerprint = row.fingerprint,
                lastSessionSeq = row.lastSessionSeq,
                lastSeenAt = row.lastSeenAt,
            )
        }

    private suspend fun loadStatSnapshots(): Map<String, QuestionStatSnapshot> =
        database.questionStatDao().getAll().associate { s ->
            s.questionId to QuestionStatSnapshot(
                questionId = s.questionId,
                timesSeen = s.timesSeen,
                timesBest = s.timesBest,
                lastSeenAt = s.lastSeenAt,
                lastWasWrong = s.lastWasWrong,
                reviewStage = s.reviewStage,
            )
        }

    private suspend fun upsertStatForItem(
        questionId: String,
        earned: Int,
        maxOptionScore: Int,
        now: Long,
    ) {
        val statDao = database.questionStatDao()
        val prev = statDao.getByQuestionId(questionId)
        val isBest = earned >= maxOptionScore && earned > 0
        val nextStage = WeightedQuestionSelector.nextReviewStage(prev?.reviewStage ?: -1, isBest)
        statDao.upsert(
            QuestionStatEntity(
                questionId = questionId,
                timesSeen = (prev?.timesSeen ?: 0) + 1,
                timesBest = (prev?.timesBest ?: 0) + if (isBest) 1 else 0,
                lastSeenAt = now,
                lastWasWrong = !isBest,
                reviewStage = nextStage,
            ),
        )
    }
}

private fun AttemptEntity.toDomain(isFullSkd: Boolean = false): AttemptRecord = AttemptRecord(
    id = id,
    mode = AttemptMode.valueOf(mode),
    title = title,
    startedAt = startedAt,
    endsAtEpochMs = endsAtEpochMs,
    finishedAt = finishedAt,
    status = AttemptStatus.valueOf(status),
    profile = ThresholdProfile.valueOf(profile),
    thresholdsJson = thresholdsJson,
    scoreTwk = scoreTwk,
    scoreTiu = scoreTiu,
    scoreTkp = scoreTkp,
    total = total,
    passed = passed,
    currentPosition = currentPosition,
    isFullSkd = isFullSkd,
)

private fun AttemptItemEntity.toDomain(json: Json): AttemptItemRecord? {
    val resolved = runCatching {
        json.decodeFromString(ResolvedQuestion.serializer(), resolvedJson)
    }.getOrElse {
        // Safely preserve historical attempts containing removed 2024 subCategories (KISI2)
        when {
            resolvedJson.contains("\"ANALOGI_KATA\"") -> runCatching {
                json.decodeFromString(
                    ResolvedQuestion.serializer(),
                    resolvedJson.replace("\"ANALOGI_KATA\"", "\"INDUKTIF\""),
                ).copy(legacySubCategoryLabel = "Analogi Kata (arsip 2024)")
            }.getOrNull()
            resolvedJson.contains("\"KETIDAKSAMAAN_GAMBAR\"") -> runCatching {
                json.decodeFromString(
                    ResolvedQuestion.serializer(),
                    resolvedJson.replace("\"KETIDAKSAMAAN_GAMBAR\"", "\"FIGURAL_ANALOGI\""),
                ).copy(legacySubCategoryLabel = "Ketidaksamaan Gambar (arsip 2024)")
            }.getOrNull()
            else -> null
        }
    } ?: return null
    return AttemptItemRecord(
        id = id,
        attemptId = attemptId,
        position = position,
        questionId = questionId,
        seed = seed,
        resolved = resolved,
        selectedOptionId = selectedOptionId,
        scoreEarned = scoreEarned,
        flagged = flagged,
        timeSpentMs = timeSpentMs,
        answeredAt = answeredAt,
        confidence = confidence,
        answerOrderIndex = answerOrderIndex,
    )
}
