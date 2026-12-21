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
import id.projectLatihan.skdmaster.data.db.QuestionStatEntity
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.domain.engine.QuestionResolutionService
import id.projectLatihan.skdmaster.domain.engine.generator.ResolveContext
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.AttemptStatus
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import id.projectLatihan.skdmaster.domain.scoring.SkdScorer
import kotlinx.coroutines.flow.Flow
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
    ): String = withContext(dispatchers.io) {
        questionRepository.ensureBundledPacksLoaded()
        val eligible = questionRepository.getEligibleQuestions(
            category = category,
            subCategories = subCategories,
            packId = packId,
            onlyReviewed = onlyReviewed,
        )
        require(eligible.isNotEmpty()) { "Belum ada soal yang tersedia untuk filter ini." }

        val now = clock.nowEpochMs()
        val sessionSeed = randomProvider.nextSessionSeed(now, title)
        val attemptId = "att-${now}-${sessionSeed.toULong().toString(16)}"
        val rng = randomProvider.create(sessionSeed)

        val candidates = eligible.shuffled(rng)
        val seenRenderedStems = mutableSetOf<String>()
        val items = mutableListOf<AttemptItemEntity>()

        for (candidate in candidates) {
            if (items.size >= questionCount) break
            val position = items.size
            val qSeed = StableSeed.questionSeed(candidate.id, attemptId, position)
            val resolved = resolutionService.resolve(
                question = candidate,
                seed = qSeed,
                context = ResolveContext(isLiveTest = mode == AttemptMode.LIVE_TEST),
            ) ?: continue
            val stemKey = resolved.stem.trim().lowercase()
            if (!seenRenderedStems.add(stemKey)) continue

            val resolvedJson = json.encodeToString(ResolvedQuestion.serializer(), resolved)
            items.add(
                AttemptItemEntity(
                    id = "$attemptId#$position",
                    attemptId = attemptId,
                    position = position,
                    questionId = candidate.id,
                    seed = qSeed,
                    resolvedJson = resolvedJson,
                    selectedOptionId = null,
                    scoreEarned = 0,
                    flagged = false,
                    timeSpentMs = 0L,
                    answeredAt = null,
                ),
            )
        }
        require(items.isNotEmpty()) { "Tidak ada soal valid yang dapat disiapkan." }

        val threshold = skdConfig.thresholdFor(profile)
        val attemptEntity = AttemptEntity(
            id = attemptId,
            mode = mode.name,
            title = title,
            startedAt = now,
            endsAtEpochMs = endsAtEpochMs,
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
        )

        database.withTransaction {
            database.attemptDao().insertAttempt(attemptEntity)
            database.attemptDao().insertItems(items)
        }
        attemptId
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

    override suspend fun updateCurrentPosition(attemptId: String, position: Int) {
        withContext(dispatchers.io) {
            database.attemptDao().updateCurrentPosition(attemptId, position)
        }
    }

    override suspend fun finishAttempt(attemptId: String): AttemptRecord = withContext(dispatchers.io) {
        val dao = database.attemptDao()
        val entity = dao.getAttempt(attemptId) ?: error("Attempt not found: $attemptId")
        val items = dao.getItems(attemptId).mapNotNull { it.toDomain(json) }
        val threshold = json.decodeFromString(ThresholdRule.serializer(), entity.thresholdsJson)
        val summary = SkdScorer.scoreAttempt(items, threshold)
        val now = clock.nowEpochMs()

        val mode = AttemptMode.valueOf(entity.mode)
        val shouldCommitStatsAtFinish = mode == AttemptMode.LIVE_TEST || mode == AttemptMode.PRACTICE_PACK

        database.withTransaction {
            dao.completeAttempt(
                attemptId = attemptId,
                status = AttemptStatus.COMPLETED.name,
                finishedAt = now,
                scoreTwk = summary.scoreTwk,
                scoreTiu = summary.scoreTiu,
                scoreTkp = summary.scoreTkp,
                total = summary.totalScore,
                passed = summary.passed,
            )
            if (shouldCommitStatsAtFinish) {
                for (item in items) {
                    if (item.selectedOptionId != null) {
                        val earned = item.resolved.scoreForOption(item.selectedOptionId)
                        upsertStatForItem(item.questionId, earned, item.resolved.maxOptionScore, now)
                    }
                }
            }
        }
        dao.getAttempt(attemptId)?.toDomain() ?: error("Attempt missing after finish: $attemptId")
    }

    override fun observeRecentAttempts(limit: Int): Flow<List<AttemptRecord>> =
        database.attemptDao().observeRecentAttempts(limit).map { list -> list.map { it.toDomain() } }

    private suspend fun upsertStatForItem(
        questionId: String,
        earned: Int,
        maxOptionScore: Int,
        now: Long,
    ) {
        val statDao = database.questionStatDao()
        val prev = statDao.getByQuestionId(questionId)
        val isBest = earned >= maxOptionScore && earned > 0
        statDao.upsert(
            QuestionStatEntity(
                questionId = questionId,
                timesSeen = (prev?.timesSeen ?: 0) + 1,
                timesBest = (prev?.timesBest ?: 0) + if (isBest) 1 else 0,
                lastSeenAt = now,
                lastWasWrong = !isBest,
            ),
        )
    }
}

private fun AttemptEntity.toDomain(): AttemptRecord = AttemptRecord(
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
)

private fun AttemptItemEntity.toDomain(json: Json): AttemptItemRecord? {
    val resolved = runCatching {
        json.decodeFromString(ResolvedQuestion.serializer(), resolvedJson)
    }.getOrNull() ?: return null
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
