package id.projectLatihan.skdmaster.domain.model

import kotlinx.serialization.Serializable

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
) {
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
    }
}

data class ActivityTimestamps(
    val answeredEpochMs: List<Long> = emptyList(),
    val lessonCompletedEpochMs: List<Long> = emptyList(),
)
