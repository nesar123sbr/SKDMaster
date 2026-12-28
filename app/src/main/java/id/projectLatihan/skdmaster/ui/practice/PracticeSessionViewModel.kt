package id.projectLatihan.skdmaster.ui.practice

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.data.repo.LessonRepositoryImpl
import id.projectLatihan.skdmaster.domain.model.AnswerConfidence
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.AttemptStatus
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.BookmarkRepository
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import id.projectLatihan.skdmaster.ui.nav.AppRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import javax.inject.Inject

data class PracticeSessionUiState(
    val isLoading: Boolean = true,
    val attempt: AttemptRecord? = null,
    val items: List<AttemptItemRecord> = emptyList(),
    val currentIndex: Int = 0,
    val pendingOptionId: String? = null,
    val selectedConfidence: AnswerConfidence? = null,
    val bookmarkedQuestionIds: Set<String> = emptySet(),
    val reportedItemIds: Set<String> = emptySet(),
    val remainingSeconds: Long? = null,
    val isFinishing: Boolean = false,
    val navigateToResultAttemptId: String? = null,
) {
    val currentItem: AttemptItemRecord?
        get() = items.getOrNull(currentIndex)

    val isPackWorkbookMode: Boolean
        get() = attempt?.mode == AttemptMode.PRACTICE_PACK

    val isCurrentChecked: Boolean
        get() = !isPackWorkbookMode && currentItem?.selectedOptionId != null

    val isCurrentBookmarked: Boolean
        get() = currentItem?.questionId?.let { it in bookmarkedQuestionIds } == true

    val isLastQuestion: Boolean
        get() = items.isNotEmpty() && currentIndex == items.lastIndex

    val answeredCount: Int
        get() = items.count { it.selectedOptionId != null }
}

@HiltViewModel
class PracticeSessionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val attemptRepository: AttemptRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val questionRepository: QuestionRepository,
    private val json: Json,
    private val clock: AppClock,
) : ViewModel() {

    val attemptId: String = savedStateHandle.get<String>("attemptId")
        ?: savedStateHandle.toRoute<AppRoute.PracticeSession>().attemptId

    private val _uiState = MutableStateFlow(PracticeSessionUiState())
    val uiState: StateFlow<PracticeSessionUiState> = _uiState.asStateFlow()

    private var questionEnteredAtMs: Long = clock.nowEpochMs()
    private var isForegroundActive = true
    private var lastDisplayedItemId: String? = null
    private var hasSyncedInitialPosition = false
    private var timerStarted = false
    private var hasTriggeredResultNavigation = false
    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                attemptRepository.observeAttempt(attemptId),
                attemptRepository.observeAttemptItems(attemptId),
                bookmarkRepository.observeBookmarkedIds(LessonRepositoryImpl.BOOKMARK_TYPE_QUESTION),
            ) { attempt, items, bookmarks ->
                Triple(attempt, items, bookmarks)
            }.collect { (attempt, items, bookmarks) ->
                if (attempt != null && attempt.status == AttemptStatus.COMPLETED) {
                    _uiState.update { it.copy(isLoading = false, attempt = attempt, items = items) }
                    triggerResultNavigationOnce()
                    return@collect
                }
                _uiState.update { prev ->
                    val targetIdx = if (!hasSyncedInitialPosition && attempt != null && items.isNotEmpty()) {
                        hasSyncedInitialPosition = true
                        attempt.currentPosition.coerceIn(0, items.lastIndex)
                    } else {
                        prev.currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                    }
                    val activeItem = items.getOrNull(targetIdx)
                    val remaining = attempt?.endsAtEpochMs?.let { endMs ->
                        ((endMs - clock.nowEpochMs()) / 1_000L).coerceAtLeast(0L)
                    }
                    prev.copy(
                        isLoading = false,
                        attempt = attempt,
                        items = items,
                        currentIndex = targetIdx,
                        pendingOptionId = activeItem?.selectedOptionId ?: prev.pendingOptionId,
                        bookmarkedQuestionIds = bookmarks,
                        remainingSeconds = remaining,
                    )
                }
                val endMs = attempt?.endsAtEpochMs
                if (endMs != null && attempt.status == AttemptStatus.IN_PROGRESS && !timerStarted) {
                    timerStarted = true
                    startCountdownLoop(endMs)
                }
                val shownItem = _uiState.value.currentItem
                if (attempt?.status == AttemptStatus.IN_PROGRESS && shownItem != null && shownItem.id != lastDisplayedItemId) {
                    lastDisplayedItemId = shownItem.id
                    viewModelScope.launch { attemptRepository.markItemDisplayed(attemptId, shownItem.id) }
                }
            }
        }
    }

    private fun startCountdownLoop(endsAtEpochMs: Long) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val remSec = ((endsAtEpochMs - clock.nowEpochMs()) / 1_000L).coerceAtLeast(0L)
                _uiState.update { it.copy(remainingSeconds = remSec) }
                if (remSec <= 0L) {
                    finishSession()
                    break
                }
                delay(1_000L)
            }
        }
    }

    fun selectOption(optionId: String) {
        val state = _uiState.value
        if (state.isCurrentChecked) return
        _uiState.update { it.copy(pendingOptionId = optionId) }
        if (state.isPackWorkbookMode) {
            val item = state.currentItem ?: return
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
    }

    fun selectConfidence(confidence: AnswerConfidence) {
        if (_uiState.value.isCurrentChecked) return
        _uiState.update { prev ->
            prev.copy(selectedConfidence = if (prev.selectedConfidence == confidence) null else confidence)
        }
    }

    fun checkAnswer() {
        val state = _uiState.value
        if (state.isPackWorkbookMode) return
        val item = state.currentItem ?: return
        val chosen = state.pendingOptionId ?: return
        if (item.selectedOptionId != null) return

        val elapsed = consumeElapsedTimeMs()
        val confidenceName = state.selectedConfidence?.name.orEmpty()
        viewModelScope.launch {
            attemptRepository.recordAnswer(
                attemptId = attemptId,
                itemId = item.id,
                selectedOptionId = chosen,
                timeSpentDeltaMs = elapsed,
                updateQuestionStat = true,
                confidence = confidenceName,
            )
        }
    }

    fun onPauseOrStop() {
        flushCurrentTimeSpent()
        isForegroundActive = false
    }

    fun onResumeOrStart() {
        questionEnteredAtMs = clock.nowEpochMs()
        isForegroundActive = true
    }

    fun goPrevious() {
        val state = _uiState.value
        if (state.currentIndex <= 0) return
        jumpTo(state.currentIndex - 1)
    }

    fun nextOrFinish() {
        val state = _uiState.value
        if (state.items.isEmpty()) return
        if (state.isLastQuestion) {
            finishSession()
        } else {
            jumpTo(state.currentIndex + 1)
        }
    }

    fun finishSession() {
        if (_uiState.value.isFinishing || hasTriggeredResultNavigation) return
        timerJob?.cancel()
        val item = _uiState.value.currentItem
        val finalElapsed = consumeElapsedTimeMs()
        _uiState.update { it.copy(isFinishing = true) }
        viewModelScope.launch {
            if (item != null && finalElapsed > 0L) {
                attemptRepository.recordTimeSpent(item.id, finalElapsed)
            }
            attemptRepository.finishAttempt(attemptId)
            triggerResultNavigationOnce()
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

    fun toggleBookmarkCurrent() {
        val qid = _uiState.value.currentItem?.questionId ?: return
        viewModelScope.launch {
            bookmarkRepository.toggleBookmark(LessonRepositoryImpl.BOOKMARK_TYPE_QUESTION, qid)
        }
    }

    fun reportCurrentItemWrong(reason: String) {
        val item = _uiState.value.currentItem ?: return
        viewModelScope.launch {
            val snapshotJson = json.encodeToString(ResolvedQuestion.serializer(), item.resolved)
            if (item.resolved.kind == QuestionKind.STATIC) {
                questionRepository.markQuestionReportedWrong(item.questionId)
                if (reason.isNotBlank()) {
                    questionRepository.reportVariationWrong(item.resolved, snapshotJson, reason)
                }
            } else {
                questionRepository.reportVariationWrong(item.resolved, snapshotJson, reason)
            }
            _uiState.update { it.copy(reportedItemIds = it.reportedItemIds + item.id) }
        }
    }

    private fun jumpTo(index: Int) {
        val state = _uiState.value
        val clamped = index.coerceIn(0, state.items.lastIndex)
        if (clamped != state.currentIndex) {
            flushCurrentTimeSpent()
        }
        val nextSelected = state.items.getOrNull(clamped)?.selectedOptionId
        questionEnteredAtMs = clock.nowEpochMs()
        _uiState.update {
            it.copy(
                currentIndex = clamped,
                pendingOptionId = nextSelected,
                selectedConfidence = null,
            )
        }
        viewModelScope.launch {
            attemptRepository.updateCurrentPosition(attemptId, clamped)
        }
    }

    private fun consumeElapsedTimeMs(): Long {
        if (!isForegroundActive) return 0L
        val now = clock.nowEpochMs()
        val elapsed = (now - questionEnteredAtMs).coerceAtLeast(0L)
        questionEnteredAtMs = now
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
}
