package id.projectLatihan.skdmaster.ui.mistakes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.domain.model.MistakeCause
import id.projectLatihan.skdmaster.domain.model.MistakeEntryRecord
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.MistakeRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MistakeBookUiState(
    val isLoading: Boolean = true,
    val entries: List<MistakeEntryRecord> = emptyList(),
    val showResolved: Boolean = false,
    val message: String? = null,
) {
    val visibleEntries: List<MistakeEntryRecord>
        get() = if (showResolved) entries else entries.filter { !it.resolved }

    val unresolvedCount: Int
        get() = entries.count { !it.resolved }
}

@HiltViewModel
class MistakeBookViewModel @Inject constructor(
    private val mistakeRepository: MistakeRepository,
    private val attemptRepository: AttemptRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MistakeBookUiState())
    val uiState: StateFlow<MistakeBookUiState> = _uiState.asStateFlow()

    private val _openAttemptEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val openAttemptEvents: SharedFlow<String> = _openAttemptEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            mistakeRepository.observeMistakes().collect { list ->
                _uiState.update { it.copy(isLoading = false, entries = list) }
            }
        }
    }

    fun toggleShowResolved() {
        _uiState.update { it.copy(showResolved = !it.showResolved) }
    }

    fun tagCause(attemptItemId: String, cause: MistakeCause) {
        viewModelScope.launch {
            mistakeRepository.updateCause(attemptItemId, cause)
        }
    }

    fun toggleResolved(entry: MistakeEntryRecord) {
        viewModelScope.launch {
            mistakeRepository.setResolved(entry.attemptItemId, !entry.resolved)
        }
    }

    fun openSiblingQuestion(entry: MistakeEntryRecord) {
        viewModelScope.launch {
            val prefs = userPreferencesRepository.observePreferences().first()
            runCatching {
                attemptRepository.createSiblingQuestionAttempt(
                    subCategory = entry.subCategory,
                    profile = prefs.defaultThresholdProfile,
                    conceptId = entry.conceptId,
                )
            }.onSuccess { attemptId ->
                _openAttemptEvents.tryEmit(attemptId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(message = err.message ?: "Stok soal saudara baru sedang habis.")
                }
            }
        }
    }

    fun replaySameQuestion(entry: MistakeEntryRecord) {
        viewModelScope.launch {
            val prefs = userPreferencesRepository.observePreferences().first()
            runCatching {
                attemptRepository.createSingleQuestionReplayAttempt(
                    questionId = entry.questionId,
                    profile = prefs.defaultThresholdProfile,
                )
            }.onSuccess { attemptId ->
                _openAttemptEvents.tryEmit(attemptId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(message = err.message ?: "Soal tidak dapat dimuat ulang.")
                }
            }
        }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
