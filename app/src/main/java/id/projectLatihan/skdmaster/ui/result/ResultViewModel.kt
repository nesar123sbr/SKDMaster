package id.projectLatihan.skdmaster.ui.result

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.ThresholdRule
import id.projectLatihan.skdmaster.data.repo.LessonRepositoryImpl
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.BookmarkRepository
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import id.projectLatihan.skdmaster.domain.scoring.AttemptScoreSummary
import id.projectLatihan.skdmaster.domain.scoring.SkdScorer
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
import kotlinx.serialization.json.Json
import javax.inject.Inject

enum class ReviewFilter {
    ALL,
    NEEDS_WORK,
    OPTIMAL,
}

data class ResultUiState(
    val isLoading: Boolean = true,
    val attempt: AttemptRecord? = null,
    val items: List<AttemptItemRecord> = emptyList(),
    val summary: AttemptScoreSummary? = null,
    val thresholdRule: ThresholdRule? = null,
    val filter: ReviewFilter = ReviewFilter.ALL,
    val reportedQuestionIds: Set<String> = emptySet(),
    val bookmarkedQuestionIds: Set<String> = emptySet(),
    val isStartingRetry: Boolean = false,
    val exportMessage: String? = null,
) {
    val wrongOrSuboptimalCount: Int
        get() = items.count {
            val earned = it.resolved.scoreForOption(it.selectedOptionId)
            it.selectedOptionId == null || earned < it.resolved.maxOptionScore
        }

    val filteredItems: List<AttemptItemRecord>
        get() = when (filter) {
            ReviewFilter.ALL -> items
            ReviewFilter.OPTIMAL -> items.filter {
                val earned = it.resolved.scoreForOption(it.selectedOptionId)
                earned >= it.resolved.maxOptionScore && earned > 0
            }
            ReviewFilter.NEEDS_WORK -> items.filter {
                val earned = it.resolved.scoreForOption(it.selectedOptionId)
                earned < it.resolved.maxOptionScore || it.selectedOptionId == null
            }
        }
}

@HiltViewModel
class ResultViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val attemptRepository: AttemptRepository,
    private val questionRepository: QuestionRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val json: Json,
) : ViewModel() {

    private val attemptId: String = savedStateHandle.get<String>("attemptId")
        ?: savedStateHandle.toRoute<AppRoute.AttemptResult>().attemptId

    private val _uiState = MutableStateFlow(ResultUiState())
    val uiState: StateFlow<ResultUiState> = _uiState.asStateFlow()

    private val _retryAttemptEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val retryAttemptEvents: SharedFlow<String> = _retryAttemptEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(
                attemptRepository.observeAttempt(attemptId),
                attemptRepository.observeAttemptItems(attemptId),
                bookmarkRepository.observeBookmarkedIds(LessonRepositoryImpl.BOOKMARK_TYPE_QUESTION),
            ) { attempt, items, bookmarks ->
                Triple(attempt, items, bookmarks)
            }.collect { (attempt, items, bookmarks) ->
                if (attempt == null) {
                    _uiState.update { it.copy(isLoading = false) }
                    return@collect
                }
                val rule = runCatching {
                    json.decodeFromString(ThresholdRule.serializer(), attempt.thresholdsJson)
                }.getOrNull()
                val summary = rule?.let { SkdScorer.scoreAttempt(items, it) }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        attempt = attempt,
                        items = items,
                        summary = summary,
                        thresholdRule = rule,
                        bookmarkedQuestionIds = bookmarks,
                    )
                }
            }
        }
    }

    fun setFilter(filter: ReviewFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun toggleBookmark(questionId: String) {
        viewModelScope.launch {
            bookmarkRepository.toggleBookmark(LessonRepositoryImpl.BOOKMARK_TYPE_QUESTION, questionId)
        }
    }

    fun reportQuestionWrong(questionId: String) {
        viewModelScope.launch {
            questionRepository.markQuestionReportedWrong(questionId)
            _uiState.update { it.copy(reportedQuestionIds = it.reportedQuestionIds + questionId) }
        }
    }

    suspend fun buildReportedWrongExportJson(): String {
        val ids = questionRepository.getReportedWrongIds()
        val quoted = ids.joinToString(",") { "\"${it.replace("\"", "\\\"")}\"" }
        return """{"reportedWrongQuestionIds":[$quoted]}"""
    }

    fun setExportMessage(msg: String?) {
        _uiState.update { it.copy(exportMessage = msg) }
    }

    fun retryWrongQuestions() {
        if (_uiState.value.isStartingRetry || _uiState.value.wrongOrSuboptimalCount == 0) return
        viewModelScope.launch {
            _uiState.update { it.copy(isStartingRetry = true) }
            runCatching {
                attemptRepository.createWrongRetryAttempt(attemptId)
            }.onSuccess { newAttemptId ->
                _uiState.update { it.copy(isStartingRetry = false) }
                _retryAttemptEvents.tryEmit(newAttemptId)
            }.onFailure {
                _uiState.update { it.copy(isStartingRetry = false) }
            }
        }
    }
}
