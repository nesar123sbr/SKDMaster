package id.projectLatihan.skdmaster.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.domain.model.AppThemeMode
import id.projectLatihan.skdmaster.domain.model.RestoreProgressSummary
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.model.UserPreferences
import id.projectLatihan.skdmaster.domain.repo.ProgressBackupRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SettingsFeedback {
    data object ExportSuccess : SettingsFeedback
    data class RestoreSuccess(val summary: RestoreProgressSummary) : SettingsFeedback
    data object ResetSuccess : SettingsFeedback
    data class Error(val message: String) : SettingsFeedback
}

data class SettingsUiState(
    val config: SkdConfig,
    val preferences: UserPreferences = UserPreferences(),
    val isBusy: Boolean = false,
    val feedback: SettingsFeedback? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    config: SkdConfig,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val progressBackupRepository: ProgressBackupRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState(config = config))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            userPreferencesRepository.observePreferences().collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            userPreferencesRepository.setThemeMode(mode)
        }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch {
            userPreferencesRepository.setFontScale(scale)
        }
    }

    fun setDefaultThresholdProfile(profile: ThresholdProfile) {
        viewModelScope.launch {
            userPreferencesRepository.setDefaultThresholdProfile(profile)
        }
    }

    fun setDailyTargetQuestions(target: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setDailyTargetQuestions(target)
        }
    }

    fun setExamDateEpochDay(epochDay: Long?) {
        viewModelScope.launch {
            userPreferencesRepository.setExamDateEpochDay(epochDay)
        }
    }

    fun setOnlyReviewedQuestions(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setOnlyReviewedQuestions(enabled)
        }
    }

    fun setShowTempoIndicator(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setShowTempoIndicator(enabled)
        }
    }

    fun setAutoBackupTreeUri(uriString: String?) {
        viewModelScope.launch {
            userPreferencesRepository.setAutoBackupTreeUri(uriString)
        }
    }

    fun exportProgress(writeOutput: suspend (String) -> Unit) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, feedback = null) }
            runCatching {
                val jsonPayload = progressBackupRepository.exportProgressJson()
                writeOutput(jsonPayload)
            }.onSuccess {
                _uiState.update {
                    it.copy(isBusy = false, feedback = SettingsFeedback.ExportSuccess)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedback = SettingsFeedback.Error(
                            err.message ?: "Gagal menyimpan cadangan progres.",
                        ),
                    )
                }
            }
        }
    }

    fun restoreProgress(readInput: suspend () -> String) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, feedback = null) }
            runCatching {
                val rawJson = readInput()
                progressBackupRepository.restoreProgressJson(rawJson)
            }.onSuccess { summary ->
                _uiState.update {
                    it.copy(isBusy = false, feedback = SettingsFeedback.RestoreSuccess(summary))
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedback = SettingsFeedback.Error(
                            err.message ?: "Gagal memulihkan cadangan progres.",
                        ),
                    )
                }
            }
        }
    }

    fun resetAllProgress() {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, feedback = null) }
            runCatching {
                progressBackupRepository.resetAllProgress()
            }.onSuccess {
                _uiState.update {
                    it.copy(isBusy = false, feedback = SettingsFeedback.ResetSuccess)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedback = SettingsFeedback.Error(
                            err.message ?: "Gagal mereset progres belajar.",
                        ),
                    )
                }
            }
        }
    }

    fun dismissFeedback() {
        _uiState.update { it.copy(feedback = null) }
    }
}
