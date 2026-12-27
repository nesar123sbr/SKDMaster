package id.projectLatihan.skdmaster.ui.livetest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import id.projectLatihan.skdmaster.domain.repo.StartLiveTestOutcome
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import id.projectLatihan.skdmaster.domain.selector.LiveTestAvailability
import id.projectLatihan.skdmaster.domain.selector.LiveTestScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LiveTestHubUiState(
    val config: SkdConfig,
    val selectedScope: LiveTestScope = LiveTestScope.FULL_SKD,
    val selectedProfile: ThresholdProfile = ThresholdProfile.UMUM,
    val onlyReviewedQuestions: Boolean = false,
    val dailyTargetQuestions: Int = 20,
    val useVisualImpairmentDuration: Boolean = false,
    val availability: LiveTestAvailability? = null,
    val activeAttempt: AttemptRecord? = null,
    val autoSubmittedAttemptId: String? = null,
    val isStarting: Boolean = false,
    val errorMessage: String? = null,
) {
    fun remainingActiveMinutes(nowMs: Long): Long {
        val end = activeAttempt?.endsAtEpochMs ?: return 0L
        return ((end - nowMs) / 60_000L).coerceAtLeast(0L)
    }
}

@HiltViewModel
class LiveTestHubViewModel @Inject constructor(
    config: SkdConfig,
    private val questionRepository: QuestionRepository,
    private val attemptRepository: AttemptRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    val clock: AppClock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveTestHubUiState(config = config))
    val uiState: StateFlow<LiveTestHubUiState> = _uiState.asStateFlow()

    private val _openSessionEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val openSessionEvents: SharedFlow<String> = _openSessionEvents.asSharedFlow()

    private var userOverrodeProfile = false

    init {
        viewModelScope.launch {
            questionRepository.ensureBundledPacksLoaded()
            val expiredIds = attemptRepository.autoFinishExpiredLiveTests()
            if (expiredIds.isNotEmpty()) {
                _uiState.update { it.copy(autoSubmittedAttemptId = expiredIds.first()) }
            }
            refreshAvailability()
        }
        viewModelScope.launch {
            userPreferencesRepository.observePreferences().collect { prefs ->
                val needsRefresh = _uiState.value.onlyReviewedQuestions != prefs.onlyReviewedQuestions ||
                    _uiState.value.dailyTargetQuestions != prefs.dailyTargetQuestions
                _uiState.update { state ->
                    state.copy(
                        selectedProfile = if (userOverrodeProfile) state.selectedProfile else prefs.defaultThresholdProfile,
                        onlyReviewedQuestions = prefs.onlyReviewedQuestions,
                        dailyTargetQuestions = prefs.dailyTargetQuestions,
                    )
                }
                if (needsRefresh) {
                    refreshAvailability()
                }
            }
        }
        viewModelScope.launch {
            attemptRepository.observeLatestInProgressLiveTest().collect { active ->
                if (active != null && active.endsAtEpochMs != null && clock.nowEpochMs() >= active.endsAtEpochMs) {
                    attemptRepository.finishAttempt(active.id)
                    _uiState.update { it.copy(activeAttempt = null, autoSubmittedAttemptId = active.id) }
                } else {
                    _uiState.update { it.copy(activeAttempt = active) }
                }
            }
        }
    }

    fun selectScope(scope: LiveTestScope) {
        _uiState.update { it.copy(selectedScope = scope, errorMessage = null) }
        refreshAvailability()
    }

    fun selectProfile(profile: ThresholdProfile) {
        userOverrodeProfile = true
        _uiState.update { it.copy(selectedProfile = profile) }
    }

    fun setVisualImpairmentDuration(enabled: Boolean) {
        _uiState.update { it.copy(useVisualImpairmentDuration = enabled) }
        refreshAvailability()
    }

    fun dismissAutoSubmittedNotice() {
        _uiState.update { it.copy(autoSubmittedAttemptId = null) }
    }

    fun startLiveTest(allowMiniProportional: Boolean) {
        val state = _uiState.value
        if (state.isStarting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isStarting = true, errorMessage = null) }
            runCatching {
                attemptRepository.startLiveTestAttempt(
                    scope = state.selectedScope,
                    profile = state.selectedProfile,
                    useVisualImpairmentDuration = state.useVisualImpairmentDuration,
                    allowMiniProportional = allowMiniProportional,
                    onlyReviewed = state.onlyReviewedQuestions,
                )
            }.onSuccess { outcome ->
                when (outcome) {
                    is StartLiveTestOutcome.Started -> {
                        _uiState.update { it.copy(isStarting = false) }
                        _openSessionEvents.tryEmit(outcome.attemptId)
                    }
                    is StartLiveTestOutcome.Shortage -> {
                        _uiState.update {
                            it.copy(
                                isStarting = false,
                                availability = outcome.availability,
                            )
                        }
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isStarting = false,
                        errorMessage = err.message ?: "Gagal memulai Live Test.",
                    )
                }
            }
        }
    }

    private fun refreshAvailability() {
        viewModelScope.launch {
            val s = _uiState.value
            val avail = runCatching {
                attemptRepository.inspectLiveTestAvailability(
                    scope = s.selectedScope,
                    useVisualImpairmentDuration = s.useVisualImpairmentDuration,
                    onlyReviewed = s.onlyReviewedQuestions,
                    dailyTargetQuestions = s.dailyTargetQuestions,
                )
            }.getOrNull()
            _uiState.update { it.copy(availability = avail) }
        }
    }
}
