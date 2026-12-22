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
        val itemPart = combine(
            dao.observeCategoryItemAggregates(),
            dao.observeSubCategoryItemAggregates(),
            dao.observeCompletedSessionScoreAggregate(),
        ) { cats, subs, sess ->
            Triple(cats, subs, sess)
        }
        val attemptPart = combine(
            dao.observeLatestCompletedAttempt(),
            dao.observeLatestCompletedLiveTest(),
            dao.observeCompletedLiveTestsAsc(),
            dao.observeCompletedHistory(100),
        ) { latestAll, latestLive, liveAsc, history ->
            AttemptStatsSlice(
                latestCompleted = latestAll?.toDomainRecord(),
                latestLiveTest = latestLive?.toDomainRecord(),
                completedLiveAsc = liveAsc.map { it.toDomainRecord() },
                completedHistory = history.map { it.toDomainRecord() },
            )
        }
        return combine(itemPart, attemptPart) { (cats, subs, sess), slice ->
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

private data class AttemptStatsSlice(
    val latestCompleted: AttemptRecord?,
    val latestLiveTest: AttemptRecord?,
    val completedLiveAsc: List<AttemptRecord>,
    val completedHistory: List<AttemptRecord>,
)

private fun AttemptEntity.toDomainRecord(): AttemptRecord = AttemptRecord(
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
