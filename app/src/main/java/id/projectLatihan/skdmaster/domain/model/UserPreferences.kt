package id.projectLatihan.skdmaster.domain.model

import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val fontScale: Float = DEFAULT_FONT_SCALE,
    val defaultThresholdProfile: ThresholdProfile = ThresholdProfile.UMUM,
    val dailyTargetQuestions: Int = DEFAULT_DAILY_TARGET,
    val examDateEpochDay: Long? = null,
    val onlyReviewedQuestions: Boolean = false,
    val showTempoIndicator: Boolean = true,
    val autoBackupTreeUri: String? = null,
    val lastAutoBackupStatus: String = "",
) {
    val effectiveExamDateEpochDay: Long
        get() = examDateEpochDay ?: DEFAULT_EXAM_DATE_EPOCH_DAY

    fun sanitized(): UserPreferences = copy(
        fontScale = fontScale.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE),
        dailyTargetQuestions = dailyTargetQuestions.coerceIn(MIN_DAILY_TARGET, MAX_DAILY_TARGET),
    )

    companion object {
        const val MIN_FONT_SCALE = 0.85f
        const val DEFAULT_FONT_SCALE = 1.0f
        const val MAX_FONT_SCALE = 1.35f
        const val MIN_DAILY_TARGET = 5
        const val DEFAULT_DAILY_TARGET = 20
        const val MAX_DAILY_TARGET = 200
        /** Bawaan sesuai Surat Kepala BKN 7758/B-KS.04.01/SD/K/2026: 2 Februari 2027. */
        val DEFAULT_EXAM_DATE_EPOCH_DAY: Long = LocalDate.of(2027, 2, 2).toEpochDay()
    }
}

data class ActivityTimestamps(
    val answeredEpochMs: List<Long> = emptyList(),
    val lessonCompletedEpochMs: List<Long> = emptyList(),
)
