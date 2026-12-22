package id.projectLatihan.skdmaster.domain.scoring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class HomeDashboardCalculatorTest {

    private val wib: ZoneId = ZoneId.of("Asia/Jakarta")

    private fun localMs(date: LocalDate, hour: Int = 10): Long =
        date.atTime(hour, 0).atZone(wib).toInstant().toEpochMilli()

    @Test
    fun calculatesExamCountdownFutureTodayPastAndUnset() {
        val today = LocalDate.of(2026, 8, 10)
        val nowMs = localMs(today, 9)

        val unset = HomeDashboardCalculator.calculate(
            nowEpochMs = nowMs,
            zoneId = wib,
            examDateEpochDay = null,
            dailyTargetQuestions = 20,
            answeredEpochMs = emptyList(),
            lessonCompletedEpochMs = emptyList(),
        )
        assertNull(unset.examCountdown)

        val future = HomeDashboardCalculator.calculate(
            nowEpochMs = nowMs,
            zoneId = wib,
            examDateEpochDay = today.plusDays(45).toEpochDay(),
            dailyTargetQuestions = 20,
            answeredEpochMs = emptyList(),
            lessonCompletedEpochMs = emptyList(),
        )
        assertEquals(45L, future.examCountdown?.daysRemaining)

        val onExamDay = HomeDashboardCalculator.calculate(
            nowEpochMs = nowMs,
            zoneId = wib,
            examDateEpochDay = today.toEpochDay(),
            dailyTargetQuestions = 20,
            answeredEpochMs = emptyList(),
            lessonCompletedEpochMs = emptyList(),
        )
        assertEquals(0L, onExamDay.examCountdown?.daysRemaining)

        val past = HomeDashboardCalculator.calculate(
            nowEpochMs = nowMs,
            zoneId = wib,
            examDateEpochDay = today.minusDays(3).toEpochDay(),
            dailyTargetQuestions = 20,
            answeredEpochMs = emptyList(),
            lessonCompletedEpochMs = emptyList(),
        )
        assertEquals(-3L, past.examCountdown?.daysRemaining)
    }

    @Test
    fun countsOnlyTodayAnswersForDailyTargetAndComputesConsecutiveStreak() {
        val today = LocalDate.of(2026, 8, 10)
        val nowMs = localMs(today, 14)

        val answered = listOf(
            localMs(today, 8),
            localMs(today, 9),
            localMs(today, 11),
            localMs(today.minusDays(1), 20),
            localMs(today.minusDays(2), 18),
            // Gap at minusDays(3), older activity at minusDays(4) must not join streak
            localMs(today.minusDays(4), 12),
        )

        val metrics = HomeDashboardCalculator.calculate(
            nowEpochMs = nowMs,
            zoneId = wib,
            examDateEpochDay = null,
            dailyTargetQuestions = 3,
            answeredEpochMs = answered,
            lessonCompletedEpochMs = emptyList(),
        )

        assertEquals(3, metrics.todayAnsweredCount)
        assertTrue(metrics.dailyTargetReached)
        assertEquals(1.0f, metrics.dailyProgressFraction, 0.001f)
        assertEquals(3, metrics.currentStreakDays)
    }

    @Test
    fun keepsStreakAliveFromYesterdayAndCountsLessonCompletion() {
        val today = LocalDate.of(2026, 8, 10)
        val nowMs = localMs(today, 7)

        // No activity yet today, but answered yesterday and completed a lesson 2 days ago
        val metrics = HomeDashboardCalculator.calculate(
            nowEpochMs = nowMs,
            zoneId = wib,
            examDateEpochDay = null,
            dailyTargetQuestions = 20,
            answeredEpochMs = listOf(localMs(today.minusDays(1), 21)),
            lessonCompletedEpochMs = listOf(localMs(today.minusDays(2), 15)),
        )

        assertEquals(0, metrics.todayAnsweredCount)
        assertFalse(metrics.dailyTargetReached)
        assertEquals(2, metrics.currentStreakDays)

        // If last activity was 2 days ago (yesterday missed), streak resets to 0
        val broken = HomeDashboardCalculator.calculate(
            nowEpochMs = nowMs,
            zoneId = wib,
            examDateEpochDay = null,
            dailyTargetQuestions = 20,
            answeredEpochMs = listOf(localMs(today.minusDays(2), 15)),
            lessonCompletedEpochMs = emptyList(),
        )
        assertEquals(0, broken.currentStreakDays)
    }
}
