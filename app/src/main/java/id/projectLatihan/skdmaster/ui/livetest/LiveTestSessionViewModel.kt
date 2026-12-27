package id.projectLatihan.skdmaster.ui.livetest

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.AttemptStatus
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import id.projectLatihan.skdmaster.ui.nav.AppRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LiveTestSessionUiState(
    val isLoading: Boolean = true,
    val attempt: AttemptRecord? = null,
    val items: List<AttemptItemRecord> = emptyList(),
    val currentIndex: Int = 0,
    val remainingSeconds: Long = 0L,
    val currentItemElapsedSeconds: Long = 0L,
    val showTempoIndicator: Boolean = true,
    val isSubmitting: Boolean = false,
    val navigateToResultAttemptId: String? = null,
) {
    val currentItem: AttemptItemRecord?
        get() = items.getOrNull(currentIndex)

    val answeredCount: Int
        get() = items.count { it.selectedOptionId != null }

    val unansweredCount: Int
        get() = items.count { it.selectedOptionId == null }

    val flaggedCount: Int
        get() = items.count { it.flagged }
}

@HiltViewModel
class LiveTestSessionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val attemptRepository: AttemptRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val clock: AppClock,
) : ViewModel() {

    val attemptId: String = savedStateHandle.get<String>("attemptId")
        ?: savedStateHandle.toRoute<AppRoute.LiveTestSession>().attemptId

    private val _uiState = MutableStateFlow(LiveTestSessionUiState())
    val uiState: StateFlow<LiveTestSessionUiState> = _uiState.asStateFlow()

    private var hasSyncedPosition = false
    private var timerStarted = false
    private var hasTriggeredResultNavigation = false
    private var timerJob: Job? = null
    private var enteredQuestionAtMs = clock.nowEpochMs()
    private var isForegroundActive = true
    private var lastDisplayedItemId: String? = null

    init {
        viewModelScope.launch {
            userPreferencesRepository.observePreferences().collect { prefs ->
                _uiState.update { it.copy(showTempoIndicator = prefs.showTempoIndicator) }
            }
        }
        viewModelScope.launch {
            combine(
                attemptRepository.observeAttempt(attemptId),
                attemptRepository.observeAttemptItems(attemptId),
            ) { attempt, items ->
                attempt to items
            }.collect { (attempt, items) ->
                if (attempt != null && attempt.status == AttemptStatus.COMPLETED) {
                    _uiState.update { it.copy(isLoading = false, attempt = attempt, items = items) }
                    triggerResultNavigationOnce()
                    return@collect
                }
                val endMs = attempt?.endsAtEpochMs
                val remSec = endMs?.let { ((it - clock.nowEpochMs()) / 1_000L).coerceAtLeast(0L) } ?: 0L

                _uiState.update { prev ->
                    val idx = if (!hasSyncedPosition && attempt != null && items.isNotEmpty()) {
                        hasSyncedPosition = true
                        attempt.currentPosition.coerceIn(0, items.lastIndex)
                    } else {
                        prev.currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                    }
                    prev.copy(
                        isLoading = false,
                        attempt = attempt,
                        items = items,
                        currentIndex = idx,
                        remainingSeconds = remSec,
                    )
                }

                if (endMs != null && attempt.status == AttemptStatus.IN_PROGRESS && !timerStarted) {
                    timerStarted = true
                    if (clock.nowEpochMs() >= endMs) {
                        submitExam()
                    } else {
                        startCountdown(endMs)
                    }
                }
                val shownItem = _uiState.value.currentItem
                if (attempt?.status == AttemptStatus.IN_PROGRESS && shownItem != null && shownItem.id != lastDisplayedItemId) {
                    lastDisplayedItemId = shownItem.id
                    viewModelScope.launch { attemptRepository.markItemDisplayed(attemptId, shownItem.id) }
                }
            }
        }
    }

    private fun startCountdown(endsAtEpochMs: Long) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val now = clock.nowEpochMs()
                val rem = ((endsAtEpochMs - now) / 1_000L).coerceAtLeast(0L)
                val cur = _uiState.value.currentItem
                val curElapsedMs = (cur?.timeSpentMs ?: 0L) +
                    if (isForegroundActive) (now - enteredQuestionAtMs).coerceAtLeast(0L) else 0L
                _uiState.update {
                    it.copy(
                        remainingSeconds = rem,
                        currentItemElapsedSeconds = curElapsedMs / 1_000L,
                    )
                }
                if (rem <= 0L) {
                    submitExam()
                    break
                }
                delay(1_000L)
            }
        }
    }

    fun selectOption(optionId: String) {
        val item = _uiState.value.currentItem ?: return
        val elapsed = consumeElapsedTimeMs()
        viewModelScope.launch {
            attemptRepository.recordAnswer(
                attemptId = attemptId,
                itemId = item.id,
                selectedOptionId = optionId,
                timeSpentDeltaMs = elapsed,
                updateQuestionStat = false,
            )
        }
    }

    fun toggleFlagCurrent() {
        val item = _uiState.value.currentItem ?: return
        viewModelScope.launch {
            attemptRepository.toggleFlag(item.id, !item.flagged)
        }
    }

    fun onPauseOrStop() {
        flushCurrentTimeSpent()
        isForegroundActive = false
    }

    fun onResumeOrStart() {
        enteredQuestionAtMs = clock.nowEpochMs()
        isForegroundActive = true
    }

    fun jumpTo(index: Int) {
        val state = _uiState.value
        if (state.items.isEmpty()) return
        val clamped = index.coerceIn(0, state.items.lastIndex)
        if (clamped != state.currentIndex) {
            flushCurrentTimeSpent()
        }
        enteredQuestionAtMs = clock.nowEpochMs()
        val targetElapsedSec = (state.items[clamped].timeSpentMs / 1_000L)
        _uiState.update { it.copy(currentIndex = clamped, currentItemElapsedSeconds = targetElapsedSec) }
        viewModelScope.launch {
            attemptRepository.updateCurrentPosition(attemptId, clamped)
        }
    }

    /**
     * CAT "lewati dulu" drill: flags the current question for review and jumps
     * to the next unanswered question (searching forward first, then wrapping).
     */
    fun skipForLater() {
        val state = _uiState.value
        val cur = state.currentItem ?: return
        if (!cur.flagged) {
            viewModelScope.launch {
                attemptRepository.toggleFlag(cur.id, true)
            }
        }
        val n = state.items.size
        if (n <= 1) return
        val nextUnanswered = (1 until n)
            .map { offset -> (state.currentIndex + offset) % n }
            .firstOrNull { idx -> state.items[idx].selectedOptionId == null }
        val target = nextUnanswered ?: ((state.currentIndex + 1) % n)
        jumpTo(target)
    }

    fun goNext() {
        val s = _uiState.value
        if (s.currentIndex < s.items.lastIndex) jumpTo(s.currentIndex + 1)
    }

    fun goPrevious() {
        val s = _uiState.value
        if (s.currentIndex > 0) jumpTo(s.currentIndex - 1)
    }

    fun submitExam() {
        if (_uiState.value.isSubmitting || hasTriggeredResultNavigation) return
        timerJob?.cancel()
        val item = _uiState.value.currentItem
        val finalElapsed = consumeElapsedTimeMs()
        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            if (item != null && finalElapsed > 0L) {
                attemptRepository.recordTimeSpent(item.id, finalElapsed)
            }
            attemptRepository.finishAttempt(attemptId)
            triggerResultNavigationOnce()
        }
    }

    private fun consumeElapsedTimeMs(): Long {
        if (!isForegroundActive) return 0L
        val now = clock.nowEpochMs()
        val elapsed = (now - enteredQuestionAtMs).coerceAtLeast(0L)
        enteredQuestionAtMs = now
        return elapsed
    }

    private fun flushCurrentTimeSpent() {
        val item = _uiState.value.currentItem ?: return
        val elapsed = consumeElapsedTimeMs()
        if (elapsed > 0L) {
            viewModelScope.launch {
                attemptRepository.recordTimeSpent(item.id, elapsed)
            }
        }
    }

    fun onResultNavigationHandled() {
        _uiState.update { it.copy(navigateToResultAttemptId = null) }
    }

    private fun triggerResultNavigationOnce() {
        if (hasTriggeredResultNavigation) return
        hasTriggeredResultNavigation = true
        timerJob?.cancel()
        _uiState.update { it.copy(navigateToResultAttemptId = attemptId) }
    }
}
