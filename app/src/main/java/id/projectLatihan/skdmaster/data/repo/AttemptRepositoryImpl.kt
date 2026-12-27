package id.projectLatihan.skdmaster.data.repo

import androidx.room.withTransaction
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.core.ThresholdRule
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
        val currentSessionSeq = database.questionMemoryDao().getMaxSessionSeq() + 1

        val targetLimit = if (request.mode == AttemptMode.PRACTICE_PACK) {
            eligibleMetas.size
        } else {
            request.questionCount.coerceAtMost(eligibleMetas.size)
        }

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
            ),
            nowEpochMs = now,
            subCategoryWeakness = weaknessMap,
            maxCount = (targetLimit * 2).coerceAtLeast(targetLimit + 20).coerceAtMost(eligibleMetas.size),
            rng = rng,
            deckSeenStaticIds = deckSeenStaticIds,
        )
        require(orderedMetas.isNotEmpty()) { "Tidak ada soal yang cocok dengan filter sumber/tingkat ini." }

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
        )
        val items = resolvedPairs.map { it.first }
        require(items.isNotEmpty()) { "Tidak ada soal valid yang dapat disiapkan." }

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

        database.withTransaction {
            database.attemptDao().insertAttempt(attemptEntity)
            database.attemptDao().insertItems(items)
            recordQuestionMemory(
                resolvedQuestions = resolvedPairs.map { it.second },
                eligibleStaticIdsBySub = if (applyDeck) {
                    eligibleMetas.filter { it.kind == QuestionKind.STATIC }
                        .groupBy({ it.subCategory.name }, { it.id })
                } else {
                    emptyMap()
                },
                prevDeckSeenIds = deckSeenStaticIds,
                recordStaticDeck = applyDeck,
                currentSessionSeq = currentSessionSeq,
                nowEpochMs = now,
            )
        }
        attemptId
    }

    override suspend fun createWrongRetryAttempt(sourceAttemptId: String): String = withContext(dispatchers.io) {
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
        // Deck-of-cards is explicitly EXEMPT for "Ulangi yang Salah"
        val resolvedPairs = resolveUniqueItems(
            candidates = candidates.shuffled(rng),
            attemptId = attemptId,
            limit = candidates.size,
            isLiveTest = false,
            blockedVariationFingerprints = blockedFingerprints,
            seenVariations = seenVariations,
            currentSessionSeq = currentSessionSeq,
        )
        val items = resolvedPairs.map { it.first }
        require(items.isNotEmpty()) { "Gagal menyiapkan ulang soal yang salah." }

        val threshold = skdConfig.thresholdFor(ThresholdProfile.UMUM)
        val attemptEntity = AttemptEntity(
            id = attemptId,
            mode = AttemptMode.PRACTICE_TOPIC.name,
            title = "Ulangi yang Salah (${items.size} Soal)",
            startedAt = now,
            endsAtEpochMs = null,
            finishedAt = null,
            status = AttemptStatus.IN_PROGRESS.name,
            profile = ThresholdProfile.UMUM.name,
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
            recordQuestionMemory(
                resolvedQuestions = resolvedPairs.map { it.second },
                eligibleStaticIdsBySub = emptyMap(),
                prevDeckSeenIds = emptySet(),
                recordStaticDeck = false,
                currentSessionSeq = currentSessionSeq,
                nowEpochMs = now,
            )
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
        WeightedQuestionSelector.filterEligible(
            candidates = eligible,
            statsById = statsById,
            bookmarkedIds = bookmarkedIds,
            criteria = SelectionCriteria(
                source = request.source,
                difficulties = request.difficulties,
                onlyReviewed = request.onlyReviewed,
                boostWeakSubCategories = false,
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
    ): LiveTestAvailability = withContext(dispatchers.io) {
        questionRepository.ensureBundledPacksLoaded()
        val eligible = questionRepository.getEligibleQuestions(onlyReviewed = onlyReviewed)
        LiveTestComposer.inspectAvailability(
            config = skdConfig,
            scope = scope,
            eligibleQuestions = eligible,
            useVisualImpairmentDuration = useVisualImpairmentDuration,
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
        val eligible = questionRepository.getEligibleQuestions(onlyReviewed = onlyReviewed)
        val statsById = loadStatSnapshots()
        val now = clock.nowEpochMs()
        val sessionSeed = randomProvider.nextSessionSeed(now, "livetest-${scope.name}")
        val attemptId = "lt-$now-${sessionSeed.toULong().toString(16)}"
        val rng = randomProvider.create(sessionSeed)

        val blockedFingerprints = questionRepository.getReportedVariationFingerprints()
        val deckSeenStaticIds = database.questionMemoryDao().getAllDeckSeenIds().toSet()
        val seenVariations = loadSeenVariations()
        val currentSessionSeq = database.questionMemoryDao().getMaxSessionSeq() + 1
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
            resolve = { q, seed ->
                resolutionService.resolve(q, seed, ResolveContext(isLiveTest = true))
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
                database.withTransaction {
                    database.attemptDao().insertAttempt(attemptEntity)
                    database.attemptDao().insertItems(itemEntities)
                    recordQuestionMemory(
                        resolvedQuestions = result.items.map { it.resolved },
                        eligibleStaticIdsBySub = eligible.filter { it.kind == QuestionKind.STATIC }
                            .groupBy({ it.subCategory.name }, { it.id }),
                        prevDeckSeenIds = deckSeenStaticIds,
                        recordStaticDeck = true,
                        currentSessionSeq = currentSessionSeq,
                        nowEpochMs = now,
                    )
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
    ) = withContext(dispatchers.io) {
        val dao = database.attemptDao()
        val item = dao.getItem(itemId) ?: return@withContext
        val resolved = json.decodeFromString(ResolvedQuestion.serializer(), item.resolvedJson)
        val earned = resolved.scoreForOption(selectedOptionId)
        val now = clock.nowEpochMs()

        database.withTransaction {
            dao.updateItemAnswer(
                itemId = itemId,
                selectedOptionId = selectedOptionId,
                scoreEarned = earned,
                timeSpentDeltaMs = timeSpentDeltaMs.coerceAtLeast(0L),
                answeredAt = if (selectedOptionId != null) now else null,
            )
            if (updateQuestionStat && selectedOptionId != null) {
                upsertStatForItem(item.questionId, earned, resolved.maxOptionScore, now)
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

    override suspend fun updateCurrentPosition(attemptId: String, position: Int) {
        withContext(dispatchers.io) {
            database.attemptDao().updateCurrentPosition(attemptId, position)
        }
    }

    override suspend fun finishAttempt(attemptId: String): AttemptRecord = withContext(dispatchers.io) {
        val dao = database.attemptDao()
        val now = clock.nowEpochMs()
        database.withTransaction {
            val entity = dao.getAttempt(attemptId) ?: error("Attempt not found: $attemptId")
            if (entity.status != AttemptStatus.IN_PROGRESS.name) {
                val items = dao.getItems(attemptId).mapNotNull { it.toDomain(json) }
                val isFull = AttemptMode.valueOf(entity.mode) == AttemptMode.LIVE_TEST &&
                    SkdScorer.isFullSkdAttempt(items, skdConfig)
                return@withTransaction entity.toDomain(isFullSkd = isFull)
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
                for (item in items) {
                    if (item.selectedOptionId != null) {
                        val earned = item.resolved.scoreForOption(item.selectedOptionId)
                        upsertStatForItem(item.questionId, earned, item.resolved.maxOptionScore, now)
                    }
                }
            }
            dao.getAttempt(attemptId)?.toDomain(isFullSkd = isFullSkd)
                ?: error("Attempt missing after finish: $attemptId")
        }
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
    ): List<Pair<AttemptItemEntity, ResolvedQuestion>> {
        val seenRendered = HashSet<String>()
        val items = mutableListOf<Pair<AttemptItemEntity, ResolvedQuestion>>()
        val ctx = ResolveContext(isLiveTest = isLiveTest)
        for (candidate in candidates) {
            if (items.size >= limit) break
            val position = items.size
            val chosen = VariationMemoryResolver.resolveWithMemory(
                candidate = candidate,
                attemptId = attemptId,
                position = position,
                seenRendered = seenRendered,
                blockedVariationFingerprints = blockedVariationFingerprints,
                seenVariations = seenVariations,
                currentSessionSeq = currentSessionSeq,
                resolve = { q, seed -> resolutionService.resolve(q, seed, ctx) },
            ) ?: continue
            val (qSeed, resolved) = chosen
            seenRendered.add(resolved.renderedDedupKey())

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

    private suspend fun recordQuestionMemory(
        resolvedQuestions: List<ResolvedQuestion>,
        eligibleStaticIdsBySub: Map<String, List<String>>,
        prevDeckSeenIds: Set<String>,
        recordStaticDeck: Boolean,
        currentSessionSeq: Int,
        nowEpochMs: Long,
    ) {
        val memoryDao = database.questionMemoryDao()
        val dynamicVariations = resolvedQuestions
            .filter { it.kind != QuestionKind.STATIC }
            .map { q ->
                SeenVariationEntity(
                    fingerprint = q.variationFingerprint(),
                    questionId = q.questionId,
                    subCategory = q.subCategory.name,
                    lastSessionSeq = currentSessionSeq,
                    lastSeenAt = nowEpochMs,
                )
            }
        if (dynamicVariations.isNotEmpty()) {
            memoryDao.upsertSeenVariations(dynamicVariations)
        }

        if (!recordStaticDeck) return
        val drawnStaticBySub = resolvedQuestions
            .filter { it.kind == QuestionKind.STATIC }
            .groupBy { it.subCategory.name }

        for ((subName, drawn) in drawnStaticBySub) {
            val allSubIds = eligibleStaticIdsBySub[subName]?.toSet().orEmpty()
            val drawnIds = drawn.map { it.questionId }.toSet()
            val combinedSeen = prevDeckSeenIds + drawnIds
            val completedCycle = allSubIds.isNotEmpty() && allSubIds.all { it in combinedSeen }
            if (completedCycle) {
                memoryDao.clearDeckForSubCategory(subName)
                // If this draw already wrapped into the new cycle, keep only items drawn past the wrap
                val wrappedCarry = drawnIds.filter { it in prevDeckSeenIds }
                if (wrappedCarry.isNotEmpty()) {
                    memoryDao.upsertDeckSeen(
                        wrappedCarry.map { qid ->
                            QuestionDeckSeenEntity(subName, qid, nowEpochMs)
                        },
                    )
                }
            } else {
                memoryDao.upsertDeckSeen(
                    drawnIds.map { qid ->
                        QuestionDeckSeenEntity(subName, qid, nowEpochMs)
                    },
                )
            }
        }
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
    )
}
