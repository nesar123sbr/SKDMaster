package id.projectLatihan.skdmaster.ui.practice

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.ui.nav.AppRoute
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PracticeSessionUiState(
    val isLoading: Boolean = true,
    val attempt: AttemptRecord? = null,
    val items: List<AttemptItemRecord> = emptyList(),
    val currentIndex: Int = 0,
    val pendingOptionId: String? = null,
    val isFinishing: Boolean = false,
) {
    val currentItem: AttemptItemRecord?
        get() = items.getOrNull(currentIndex)

    val isCurrentChecked: Boolean
        get() = currentItem?.selectedOptionId != null

    val isLastQuestion: Boolean
        get() = items.isNotEmpty() && currentIndex == items.lastIndex
}

@HiltViewModel
class PracticeSessionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val attemptRepository: AttemptRepository,
    private val clock: AppClock,
) : ViewModel() {

    val attemptId: String = savedStateHandle.get<String>("attemptId")
        ?: savedStateHandle.toRoute<AppRoute.PracticeSession>().attemptId

    private val _uiState = MutableStateFlow(PracticeSessionUiState())
    val uiState: StateFlow<PracticeSessionUiState> = _uiState.asStateFlow()

    private val _finishedEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val finishedEvents: SharedFlow<String> = _finishedEvents.asSharedFlow()

    private var questionEnteredAtMs: Long = clock.nowEpochMs()
    private var hasSyncedInitialPosition = false

    init {
        viewModelScope.launch {
            combine(
                attemptRepository.observeAttempt(attemptId),
                attemptRepository.observeAttemptItems(attemptId),
            ) { attempt, items ->
                attempt to items
            }.collect { (attempt, items) ->
                _uiState.update { prev ->
                    val targetIdx = if (!hasSyncedInitialPosition && attempt != null && items.isNotEmpty()) {
                        hasSyncedInitialPosition = true
                        attempt.currentPosition.coerceIn(0, items.lastIndex)
                    } else {
                        prev.currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                    }
                    val activeItem = items.getOrNull(targetIdx)
                    prev.copy(
                        isLoading = false,
                        attempt = attempt,
                        items = items,
                        currentIndex = targetIdx,
                        pendingOptionId = activeItem?.selectedOptionId ?: prev.pendingOptionId,
                    )
                }
            }
        }
    }

    fun selectOption(optionId: String) {
        if (_uiState.value.isCurrentChecked) return
        _uiState.update { it.copy(pendingOptionId = optionId) }
    }

    fun checkAnswer() {
        val state = _uiState.value
        val item = state.currentItem ?: return
        val chosen = state.pendingOptionId ?: return
        if (item.selectedOptionId != null) return

        val elapsed = (clock.nowEpochMs() - questionEnteredAtMs).coerceAtLeast(0L)
        viewModelScope.launch {
            attemptRepository.recordAnswer(
                attemptId = attemptId,
                itemId = item.id,
                selectedOptionId = chosen,
                timeSpentDeltaMs = elapsed,
                updateQuestionStat = true,
            )
        }
    }

    fun nextOrFinish() {
        val state = _uiState.value
        if (state.items.isEmpty()) return
        if (state.isLastQuestion) {
            if (state.isFinishing) return
            _uiState.update { it.copy(isFinishing = true) }
            viewModelScope.launch {
                attemptRepository.finishAttempt(attemptId)
                _finishedEvents.tryEmit(attemptId)
            }
        } else {
            val nextIdx = (state.currentIndex + 1).coerceAtMost(state.items.lastIndex)
            val nextSelected = state.items.getOrNull(nextIdx)?.selectedOptionId
            questionEnteredAtMs = clock.nowEpochMs()
            _uiState.update {
                it.copy(
                    currentIndex = nextIdx,
                    pendingOptionId = nextSelected,
                )
            }
            viewModelScope.launch {
                attemptRepository.updateCurrentPosition(attemptId, nextIdx)
            }
        }
    }
}
