package id.projectLatihan.skdmaster.data.repo

import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.data.db.AttemptEntity
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.domain.model.ActivityTimestamps
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.AttemptStatus
import id.projectLatihan.skdmaster.domain.model.CategoryAggregateInput
import id.projectLatihan.skdmaster.domain.model.SessionAggregateInput
import id.projectLatihan.skdmaster.domain.model.StatsOverview
import id.projectLatihan.skdmaster.domain.model.SubCategoryAggregateInput
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.repo.StatsRepository
import id.projectLatihan.skdmaster.domain.scoring.StatsAggregator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StatsRepositoryImpl @Inject constructor(
    private val database: SkdDatabase,
    private val skdConfig: SkdConfig,
) : StatsRepository {

    override fun observeStatsOverview(): Flow<StatsOverview> {
        val dao = database.statsDao()
        val fullCount = skdConfig.totalQuestions
        val fullCatCount = skdConfig.categories.size
        val itemPart = combine(
            dao.observeCategoryItemAggregates(),
            dao.observeSubCategoryItemAggregates(),
            dao.observeCompletedSessionScoreAggregate(fullCount, fullCatCount),
            dao.observeNonFullCompletedCount(fullCount, fullCatCount),
        ) { cats, subs, sess, nonFull ->
            ItemStatsSlice(cats, subs, sess, nonFull)
        }
        val attemptPart = combine(
            dao.observeLatestCompletedLiveTest(fullCount, fullCatCount),
            dao.observeCompletedLiveTestsAsc(fullCount, fullCatCount),
            dao.observeCompletedHistory(100),
            dao.observeFullLiveTestIds(fullCount, fullCatCount),
        ) { latestLive, liveAsc, history, fullIds ->
            val fullIdSet = fullIds.toHashSet()
            val mappedLatestLive = latestLive?.toDomainRecord(isFullSkd = true)
            AttemptStatsSlice(
                latestCompleted = mappedLatestLive,
                latestLiveTest = mappedLatestLive,
                completedLiveAsc = liveAsc.map { it.toDomainRecord(isFullSkd = true) },
                completedHistory = history.map { it.toDomainRecord(isFullSkd = it.id in fullIdSet) },
            )
        }
        return combine(itemPart, attemptPart) { itemsSlice, slice ->
            val cats = itemsSlice.cats
            val subs = itemsSlice.subs
            val sess = itemsSlice.sess
            StatsAggregator.buildOverview(
                categoryRows = cats.map { row ->
                    CategoryAggregateInput(
                        category = row.category,
                        totalCount = row.totalCount,
                        answeredCount = row.answeredCount,
                        emptyCount = row.emptyCount,
                        correctCount = row.correctCount,
                        wrongCount = row.wrongCount,
                        tkpScore5Count = row.tkpScore5Count,
                        tkpScore3To4Count = row.tkpScore3To4Count,
                        tkpScore1To2Count = row.tkpScore1To2Count,
                        totalScoreEarned = row.totalScoreEarned,
                        totalTimeSpentMs = row.totalTimeSpentMs,
                        timedCount = row.timedCount,
                    )
                },
                subCategoryRows = subs.map { row ->
                    SubCategoryAggregateInput(
                        category = row.category,
                        subCategory = row.subCategory,
                        totalCount = row.totalCount,
                        answeredCount = row.answeredCount,
                        emptyCount = row.emptyCount,
                        optimalCount = row.optimalCount,
                        wrongCount = row.wrongCount,
                        totalScoreEarned = row.totalScoreEarned,
                        totalMaxScore = row.totalMaxScore,
                        totalTimeSpentMs = row.totalTimeSpentMs,
                        timedCount = row.timedCount,
                    )
                },
                sessionAgg = SessionAggregateInput(
                    completedCount = sess.completedCount,
                    nonFullCompletedCount = itemsSlice.nonFullCount,
                    bestTwk = sess.bestTwk,
                    avgTwk = sess.avgTwk,
                    bestTiu = sess.bestTiu,
                    avgTiu = sess.avgTiu,
                    bestTkp = sess.bestTkp,
                    avgTkp = sess.avgTkp,
                    bestTotal = sess.bestTotal,
                    avgTotal = sess.avgTotal,
                    sumTotal = sess.sumTotal,
                ),
                latestCompletedAttempt = slice.latestCompleted,
                latestCompletedLiveTest = slice.latestLiveTest,
                completedLiveTestsAsc = slice.completedLiveAsc,
                completedHistory = slice.completedHistory,
                config = skdConfig,
            )
        }
    }

    override fun observeActivityTimestamps(): Flow<ActivityTimestamps> = combine(
        database.statsDao().observeAnsweredTimestamps(),
        database.lessonDao().observeCompletedTimestamps(),
    ) { answered, lessons ->
        ActivityTimestamps(
            answeredEpochMs = answered,
            lessonCompletedEpochMs = lessons,
        )
    }
}

private data class ItemStatsSlice(
    val cats: List<id.projectLatihan.skdmaster.data.db.CategoryItemAggRow>,
    val subs: List<id.projectLatihan.skdmaster.data.db.SubCategoryItemAggRow>,
    val sess: id.projectLatihan.skdmaster.data.db.SessionScoreAggRow,
    val nonFullCount: Int,
)

private data class AttemptStatsSlice(
    val latestCompleted: AttemptRecord?,
    val latestLiveTest: AttemptRecord?,
    val completedLiveAsc: List<AttemptRecord>,
    val completedHistory: List<AttemptRecord>,
)

private fun AttemptEntity.toDomainRecord(isFullSkd: Boolean = false): AttemptRecord = AttemptRecord(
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
