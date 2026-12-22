package id.projectLatihan.skdmaster.domain.scoring

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class ResumeKind {
    LIVE_TEST,
    PRACTICE,
    LESSON,
}

data class ResumeTarget(
    val kind: ResumeKind,
    val targetId: String,
    val title: String,
    val currentQuestionNumber: Int? = null,
)

data class ExamCountdown(
    val examDateEpochDay: Long,
    val daysRemaining: Long,
)

data class HomeDashboardMetrics(
    val examCountdown: ExamCountdown? = null,
    val todayAnsweredCount: Int = 0,
    val dailyTargetQuestions: Int = 20,
    val currentStreakDays: Int = 0,
) {
    val dailyProgressFraction: Float
        get() = if (dailyTargetQuestions <= 0) {
            0f
        } else {
            (todayAnsweredCount.toFloat() / dailyTargetQuestions.toFloat()).coerceIn(0f, 1f)
        }

    val dailyTargetReached: Boolean
        get() = dailyTargetQuestions > 0 && todayAnsweredCount >= dailyTargetQuestions
}

/**
 * Pure-Kotlin calculator for Home dashboard widgets (exam countdown, daily target, and study streak).
 * Uses injected clock timestamp + ZoneId so tests remain 100% deterministic.
 */
object HomeDashboardCalculator {

    fun calculate(
        nowEpochMs: Long,
        zoneId: ZoneId,
        examDateEpochDay: Long?,
        dailyTargetQuestions: Int,
        answeredEpochMs: List<Long>,
        lessonCompletedEpochMs: List<Long>,
    ): HomeDashboardMetrics {
        val today = epochMsToLocalDate(nowEpochMs, zoneId)

        val countdown = examDateEpochDay?.let { targetDay ->
            ExamCountdown(
                examDateEpochDay = targetDay,
                daysRemaining = targetDay - today.toEpochDay(),
            )
        }

        val todayAnsweredCount = answeredEpochMs.count { ts ->
            ts > 0L && epochMsToLocalDate(ts, zoneId) == today
        }

        val activeDays = HashSet<LocalDate>()
        for (ts in answeredEpochMs) {
            if (ts > 0L) activeDays.add(epochMsToLocalDate(ts, zoneId))
        }
        for (ts in lessonCompletedEpochMs) {
            if (ts > 0L) activeDays.add(epochMsToLocalDate(ts, zoneId))
        }

        val streak = computeCurrentStreak(today = today, activeDays = activeDays)

        return HomeDashboardMetrics(
            examCountdown = countdown,
            todayAnsweredCount = todayAnsweredCount,
            dailyTargetQuestions = dailyTargetQuestions.coerceAtLeast(1),
            currentStreakDays = streak,
        )
    }

    internal fun computeCurrentStreak(today: LocalDate, activeDays: Set<LocalDate>): Int {
        if (activeDays.isEmpty()) return 0
        var cursor = when {
            today in activeDays -> today
            today.minusDays(1) in activeDays -> today.minusDays(1)
            else -> return 0
        }
        var count = 0
        while (cursor in activeDays) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }

    private fun epochMsToLocalDate(epochMs: Long, zoneId: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
}
