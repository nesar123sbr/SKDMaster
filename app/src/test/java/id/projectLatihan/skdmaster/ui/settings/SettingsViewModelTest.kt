package id.projectLatihan.skdmaster.ui.settings

import androidx.lifecycle.viewModelScope
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.domain.model.AppThemeMode
import id.projectLatihan.skdmaster.domain.model.RestoreProgressSummary
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.model.UserPreferences
import id.projectLatihan.skdmaster.domain.repo.ProgressBackupRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val json = Json { ignoreUnknownKeys = true }

    private fun loadConfig(): SkdConfig {
        val candidates = listOf(
            File("src/main/assets/config/skd_config.json"),
            File("app/src/main/assets/config/skd_config.json"),
        )
        return json.decodeFromString(SkdConfig.serializer(), candidates.first { it.exists() }.readText())
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun updatesPreferencesExportsRestoresAndResetsProgress() = runTest(testDispatcher) {
        val prefsRepo = FakeUserPrefsRepo()
        val backupRepo = FakeBackupRepo()
        val vm = SettingsViewModel(
            config = loadConfig(),
            userPreferencesRepository = prefsRepo,
            progressBackupRepository = backupRepo,
        )
        try {
            advanceUntilIdle()

            vm.setThemeMode(AppThemeMode.DARK)
            vm.setFontScale(1.15f)
            vm.setDefaultThresholdProfile(ThresholdProfile.DISABILITAS_PAPUA)
            vm.setDailyTargetQuestions(50)
            vm.setExamDateEpochDay(20_700L)
            vm.setOnlyReviewedQuestions(true)
            vm.setShowTempoIndicator(false)
            vm.setAutoBackupTreeUri("content://com.android.externalstorage.documents/tree/primary%3ABackups")
            advanceUntilIdle()

            val prefs = vm.uiState.value.preferences
            assertEquals(AppThemeMode.DARK, prefs.themeMode)
            assertEquals(1.15f, prefs.fontScale, 0.001f)
            assertEquals(ThresholdProfile.DISABILITAS_PAPUA, prefs.defaultThresholdProfile)
            assertEquals(50, prefs.dailyTargetQuestions)
            assertEquals(20_700L, prefs.examDateEpochDay)
            assertTrue(prefs.onlyReviewedQuestions)
            assertEquals(false, prefs.showTempoIndicator)
            assertEquals("content://com.android.externalstorage.documents/tree/primary%3ABackups", prefs.autoBackupTreeUri)

            var exportedPayload = ""
            vm.exportProgress { exportedPayload = it }
            advanceUntilIdle()
            assertEquals("""{"schemaVersion":1}""", exportedPayload)
            assertEquals(SettingsFeedback.ExportSuccess, vm.uiState.value.feedback)

            vm.restoreProgress { exportedPayload }
            advanceUntilIdle()
            val restoreFb = vm.uiState.value.feedback as SettingsFeedback.RestoreSuccess
            assertEquals(3, restoreFb.summary.attemptsRestored)

            vm.resetAllProgress()
            advanceUntilIdle()
            assertEquals(1, backupRepo.resetCount)
            assertEquals(SettingsFeedback.ResetSuccess, vm.uiState.value.feedback)
        } finally {
            vm.viewModelScope.cancel()
        }
    }
}

private class FakeUserPrefsRepo : UserPreferencesRepository {
    private val state = MutableStateFlow(UserPreferences())

    override fun observePreferences(): Flow<UserPreferences> = state
    override suspend fun getPreferences(): UserPreferences = state.value
    override suspend fun setThemeMode(mode: AppThemeMode) {
        state.value = state.value.copy(themeMode = mode)
    }

    override suspend fun setFontScale(scale: Float) {
        state.value = state.value.copy(fontScale = scale).sanitized()
    }

    override suspend fun setDefaultThresholdProfile(profile: ThresholdProfile) {
        state.value = state.value.copy(defaultThresholdProfile = profile)
    }

    override suspend fun setDailyTargetQuestions(target: Int) {
        state.value = state.value.copy(dailyTargetQuestions = target).sanitized()
    }

    override suspend fun setExamDateEpochDay(epochDay: Long?) {
        state.value = state.value.copy(examDateEpochDay = epochDay)
    }

    override suspend fun setOnlyReviewedQuestions(onlyReviewed: Boolean) {
        state.value = state.value.copy(onlyReviewedQuestions = onlyReviewed)
    }

    override suspend fun setShowTempoIndicator(enabled: Boolean) {
        state.value = state.value.copy(showTempoIndicator = enabled)
    }

    override suspend fun setAutoBackupTreeUri(uriString: String?) {
        state.value = state.value.copy(autoBackupTreeUri = uriString)
    }

    override suspend fun setLastAutoBackupStatus(status: String) {
        state.value = state.value.copy(lastAutoBackupStatus = status)
    }

    override suspend fun replacePreferences(preferences: UserPreferences) {
        state.value = preferences.sanitized()
    }
}

private class FakeBackupRepo : ProgressBackupRepository {
    var resetCount = 0

    override suspend fun exportProgressJson(): String = """{"schemaVersion":1}"""

    override suspend fun restoreProgressJson(rawJson: String): RestoreProgressSummary =
        RestoreProgressSummary(
            attemptsRestored = 3,
            itemsRestored = 40,
            lessonsRestored = 5,
            bookmarksRestored = 2,
            statsRestored = 35,
        )

    override suspend fun resetAllProgress() {
        resetCount++
    }
}
