package id.projectLatihan.skdmaster.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.domain.model.AppThemeMode
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.model.UserPreferences
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserPreferencesRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : UserPreferencesRepository {

    override fun observePreferences(): Flow<UserPreferences> =
        context.skdPreferencesDataStore.data.map { prefs -> prefs.toUserPreferences() }

    override suspend fun getPreferences(): UserPreferences =
        context.skdPreferencesDataStore.data.first().toUserPreferences()

    override suspend fun setThemeMode(mode: AppThemeMode) {
        context.skdPreferencesDataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    override suspend fun setFontScale(scale: Float) {
        val clamped = scale.coerceIn(UserPreferences.MIN_FONT_SCALE, UserPreferences.MAX_FONT_SCALE)
        context.skdPreferencesDataStore.edit { it[KEY_FONT_SCALE] = clamped }
    }

    override suspend fun setDefaultThresholdProfile(profile: ThresholdProfile) {
        context.skdPreferencesDataStore.edit { it[KEY_DEFAULT_PROFILE] = profile.name }
    }

    override suspend fun setDailyTargetQuestions(target: Int) {
        val clamped = target.coerceIn(UserPreferences.MIN_DAILY_TARGET, UserPreferences.MAX_DAILY_TARGET)
        context.skdPreferencesDataStore.edit { it[KEY_DAILY_TARGET] = clamped }
    }

    override suspend fun setExamDateEpochDay(epochDay: Long?) {
        context.skdPreferencesDataStore.edit { prefs ->
            if (epochDay == null) {
                prefs.remove(KEY_EXAM_DATE_EPOCH_DAY)
            } else {
                prefs[KEY_EXAM_DATE_EPOCH_DAY] = epochDay
            }
        }
    }

    override suspend fun setOnlyReviewedQuestions(onlyReviewed: Boolean) {
        context.skdPreferencesDataStore.edit { it[KEY_ONLY_REVIEWED] = onlyReviewed }
    }

    override suspend fun setShowTempoIndicator(enabled: Boolean) {
        context.skdPreferencesDataStore.edit { it[KEY_SHOW_TEMPO] = enabled }
    }

    override suspend fun setAutoBackupTreeUri(uriString: String?) {
        context.skdPreferencesDataStore.edit { prefs ->
            if (uriString.isNullOrBlank()) prefs.remove(KEY_AUTO_BACKUP_URI)
            else prefs[KEY_AUTO_BACKUP_URI] = uriString
        }
    }

    override suspend fun setLastAutoBackupStatus(status: String) {
        context.skdPreferencesDataStore.edit { prefs ->
            if (status.isBlank()) prefs.remove(KEY_LAST_AUTO_BACKUP_STATUS)
            else prefs[KEY_LAST_AUTO_BACKUP_STATUS] = status
        }
    }

    override suspend fun replacePreferences(preferences: UserPreferences) {
        val safe = preferences.sanitized()
        context.skdPreferencesDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = safe.themeMode.name
            prefs[KEY_FONT_SCALE] = safe.fontScale
            prefs[KEY_DEFAULT_PROFILE] = safe.defaultThresholdProfile.name
            prefs[KEY_DAILY_TARGET] = safe.dailyTargetQuestions
            if (safe.examDateEpochDay == null) {
                prefs.remove(KEY_EXAM_DATE_EPOCH_DAY)
            } else {
                prefs[KEY_EXAM_DATE_EPOCH_DAY] = safe.examDateEpochDay
            }
            prefs[KEY_ONLY_REVIEWED] = safe.onlyReviewedQuestions
            prefs[KEY_SHOW_TEMPO] = safe.showTempoIndicator
            if (safe.autoBackupTreeUri.isNullOrBlank()) {
                prefs.remove(KEY_AUTO_BACKUP_URI)
            } else {
                prefs[KEY_AUTO_BACKUP_URI] = safe.autoBackupTreeUri
            }
            if (safe.lastAutoBackupStatus.isBlank()) {
                prefs.remove(KEY_LAST_AUTO_BACKUP_STATUS)
            } else {
                prefs[KEY_LAST_AUTO_BACKUP_STATUS] = safe.lastAutoBackupStatus
            }
        }
    }

    private fun Preferences.toUserPreferences(): UserPreferences {
        val theme = this[KEY_THEME_MODE]
            ?.let { raw -> AppThemeMode.entries.firstOrNull { it.name == raw } }
            ?: AppThemeMode.SYSTEM
        val profile = this[KEY_DEFAULT_PROFILE]
            ?.let { raw -> ThresholdProfile.entries.firstOrNull { it.name == raw } }
            ?: ThresholdProfile.UMUM
        return UserPreferences(
            themeMode = theme,
            fontScale = this[KEY_FONT_SCALE] ?: UserPreferences.DEFAULT_FONT_SCALE,
            defaultThresholdProfile = profile,
            dailyTargetQuestions = this[KEY_DAILY_TARGET] ?: UserPreferences.DEFAULT_DAILY_TARGET,
            examDateEpochDay = this[KEY_EXAM_DATE_EPOCH_DAY],
            onlyReviewedQuestions = this[KEY_ONLY_REVIEWED] ?: false,
            showTempoIndicator = this[KEY_SHOW_TEMPO] ?: true,
            autoBackupTreeUri = this[KEY_AUTO_BACKUP_URI],
            lastAutoBackupStatus = this[KEY_LAST_AUTO_BACKUP_STATUS].orEmpty(),
        ).sanitized()
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("pref_theme_mode")
        private val KEY_FONT_SCALE = floatPreferencesKey("pref_font_scale")
        private val KEY_DEFAULT_PROFILE = stringPreferencesKey("pref_default_threshold_profile")
        private val KEY_DAILY_TARGET = intPreferencesKey("pref_daily_target_questions")
        private val KEY_EXAM_DATE_EPOCH_DAY = longPreferencesKey("pref_exam_date_epoch_day")
        private val KEY_ONLY_REVIEWED = booleanPreferencesKey("pref_only_reviewed_questions")
        private val KEY_SHOW_TEMPO = booleanPreferencesKey("pref_show_tempo_indicator")
        private val KEY_AUTO_BACKUP_URI = stringPreferencesKey("pref_auto_backup_tree_uri")
        private val KEY_LAST_AUTO_BACKUP_STATUS = stringPreferencesKey("pref_last_auto_backup_status")
    }
}
