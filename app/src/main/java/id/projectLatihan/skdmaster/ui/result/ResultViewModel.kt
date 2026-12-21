package id.projectLatihan.skdmaster.ui.result

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.ThresholdRule
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import id.projectLatihan.skdmaster.domain.scoring.AttemptScoreSummary
import id.projectLatihan.skdmaster.domain.scoring.SkdScorer
import id.projectLatihan.skdmaster.ui.nav.AppRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
) {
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
    private val json: Json,
) : ViewModel() {

    private val attemptId: String = savedStateHandle.get<String>("attemptId")
        ?: savedStateHandle.toRoute<AppRoute.AttemptResult>().attemptId

    private val _uiState = MutableStateFlow(ResultUiState())
    val uiState: StateFlow<ResultUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                attemptRepository.observeAttempt(attemptId),
                attemptRepository.observeAttemptItems(attemptId),
            ) { attempt, items ->
                attempt to items
            }.collect { (attempt, items) ->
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
                    )
                }
            }
        }
    }

    fun setFilter(filter: ReviewFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun reportQuestionWrong(questionId: String) {
        viewModelScope.launch {
            questionRepository.markQuestionReportedWrong(questionId)
            _uiState.update { it.copy(reportedQuestionIds = it.reportedQuestionIds + questionId) }
        }
    }
}
