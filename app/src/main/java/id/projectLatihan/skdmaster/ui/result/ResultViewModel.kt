package id.projectLatihan.skdmaster.ui.result

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.core.ThresholdRule
import id.projectLatihan.skdmaster.data.repo.LessonRepositoryImpl
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ReportedVariationExportItem
import id.projectLatihan.skdmaster.domain.model.ReportedWrongExportPayload
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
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
    val reportedItemIds: Set<String> = emptySet(),
    val reportedVariationItemIds: Set<String> = emptySet(),
    val hasAnyReportedWrong: Boolean = false,
    val bookmarkedQuestionIds: Set<String> = emptySet(),
    val isStartingRetry: Boolean = false,
    val exportMessage: String? = null,
) {
    val totalDurationMs: Long
        get() {
            val att = attempt
            if (att != null && att.finishedAt != null && att.finishedAt >= att.startedAt) {
                return att.finishedAt - att.startedAt
            }
            return items.sumOf { it.timeSpentMs }
        }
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
    private val skdConfig: SkdConfig,
    private val json: Json,
) : ViewModel() {

    private val attemptId: String = savedStateHandle.get<String>("attemptId")
        ?: savedStateHandle.toRoute<AppRoute.AttemptResult>().attemptId

    private val _uiState = MutableStateFlow(ResultUiState())
    val uiState: StateFlow<ResultUiState> = _uiState.asStateFlow()

    private val _retryAttemptEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val retryAttemptEvents: SharedFlow<String> = _retryAttemptEvents.asSharedFlow()

    init {
        val reportedFlow = MutableStateFlow<Pair<Set<String>, Set<String>>>(emptySet<String>() to emptySet())
        viewModelScope.launch {
            val reportedIds = questionRepository.getReportedWrongIds().toSet()
            val reportedFps = questionRepository.getReportedVariationFingerprints()
            reportedFlow.value = reportedIds to reportedFps
        }
        viewModelScope.launch {
            combine(
                attemptRepository.observeAttempt(attemptId),
                attemptRepository.observeAttemptItems(attemptId),
                bookmarkRepository.observeBookmarkedIds(LessonRepositoryImpl.BOOKMARK_TYPE_QUESTION),
                reportedFlow,
            ) { attempt, items, bookmarks, (reportedIds, reportedFps) ->
                if (attempt == null) {
                    return@combine null
                }
                val rule = runCatching {
                    json.decodeFromString(ThresholdRule.serializer(), attempt.thresholdsJson)
                }.getOrNull()
                val isFullSkd = attempt.mode == id.projectLatihan.skdmaster.domain.model.AttemptMode.LIVE_TEST &&
                    SkdScorer.isFullSkdAttempt(items, skdConfig)
                val summary = rule?.let {
                    SkdScorer.scoreAttempt(items, it, evaluateThresholds = isFullSkd)
                }
                val staticMarked = items
                    .filter { it.resolved.kind == QuestionKind.STATIC && it.questionId in reportedIds }
                    .map { it.id }
                    .toSet()
                val variationMarked = items
                    .filter { it.resolved.kind != QuestionKind.STATIC && it.resolved.variationFingerprint() in reportedFps }
                    .map { it.id }
                    .toSet()
                Quad(attempt.copy(isFullSkd = isFullSkd), items, bookmarks, Triple(summary to rule, staticMarked to variationMarked, reportedIds.isNotEmpty() || reportedFps.isNotEmpty()))
            }.collect { payload ->
                if (payload == null) {
                    _uiState.update { it.copy(isLoading = false) }
                    return@collect
                }
                val (attempt, items, bookmarks, meta) = payload
                val (summaryRule, marked, hasAny) = meta
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        attempt = attempt,
                        items = items,
                        summary = summaryRule.first,
                        thresholdRule = summaryRule.second,
                        bookmarkedQuestionIds = bookmarks,
                        reportedItemIds = state.reportedItemIds + marked.first,
                        reportedVariationItemIds = state.reportedVariationItemIds + marked.second,
                        hasAnyReportedWrong = state.hasAnyReportedWrong || hasAny,
                    )
                }
            }
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    fun setFilter(filter: ReviewFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun toggleBookmark(questionId: String) {
        viewModelScope.launch {
            bookmarkRepository.toggleBookmark(LessonRepositoryImpl.BOOKMARK_TYPE_QUESTION, questionId)
        }
    }

    fun reportItemWrong(item: AttemptItemRecord, reason: String = "") {
        viewModelScope.launch {
            if (item.resolved.kind == QuestionKind.STATIC) {
                questionRepository.markQuestionReportedWrong(item.questionId)
                // Always record reason snapshot for static reports too so export carries the reason
                val snapshotJson = json.encodeToString(ResolvedQuestion.serializer(), item.resolved)
                if (reason.isNotBlank()) {
                    questionRepository.reportVariationWrong(item.resolved, snapshotJson, reason)
                }
                _uiState.update {
                    it.copy(
                        reportedItemIds = it.reportedItemIds + item.id,
                        hasAnyReportedWrong = true,
                    )
                }
            } else {
                val snapshotJson = json.encodeToString(ResolvedQuestion.serializer(), item.resolved)
                questionRepository.reportVariationWrong(item.resolved, snapshotJson, reason)
                _uiState.update {
                    it.copy(
                        reportedVariationItemIds = it.reportedVariationItemIds + item.id,
                        hasAnyReportedWrong = true,
                    )
                }
            }
        }
    }

    suspend fun buildReportedWrongExportJson(): String {
        val ids = questionRepository.getReportedWrongIds()
        val variations = questionRepository.getReportedVariations().map { v ->
            val snapshot = runCatching {
                json.decodeFromString(ResolvedQuestion.serializer(), v.snapshotJson)
            }.getOrNull()
            ReportedVariationExportItem(
                fingerprint = v.fingerprint,
                questionId = v.questionId,
                kind = v.kind.name,
                subCategory = v.subCategory.name,
                reportedAt = v.reportedAt,
                reason = v.reason,
                snapshot = snapshot,
            )
        }
        return json.encodeToString(
            ReportedWrongExportPayload.serializer(),
            ReportedWrongExportPayload(
                reportedWrongQuestionIds = ids,
                reportedWrongVariations = variations,
            ),
        )
    }

    fun setExportMessage(msg: String?) {
        _uiState.update { it.copy(exportMessage = msg) }
    }

    fun retryWrongQuestions() {
        if (_uiState.value.isStartingRetry || _uiState.value.wrongOrSuboptimalCount == 0) return
        val profile = _uiState.value.attempt?.profile ?: id.projectLatihan.skdmaster.domain.model.ThresholdProfile.UMUM
        viewModelScope.launch {
            _uiState.update { it.copy(isStartingRetry = true) }
            runCatching {
                attemptRepository.createWrongRetryAttempt(attemptId, profile)
            }.onSuccess { newAttemptId ->
                _uiState.update { it.copy(isStartingRetry = false) }
                _retryAttemptEvents.tryEmit(newAttemptId)
            }.onFailure {
                _uiState.update { it.copy(isStartingRetry = false) }
            }
        }
    }

    fun replaySameAttempt() {
        if (_uiState.value.isStartingRetry) return
        val profile = _uiState.value.attempt?.profile ?: id.projectLatihan.skdmaster.domain.model.ThresholdProfile.UMUM
        viewModelScope.launch {
            _uiState.update { it.copy(isStartingRetry = true) }
            runCatching {
                attemptRepository.createSameAttemptReplay(attemptId, profile)
            }.onSuccess { newAttemptId ->
                _uiState.update { it.copy(isStartingRetry = false) }
                _retryAttemptEvents.tryEmit(newAttemptId)
            }.onFailure {
                _uiState.update { it.copy(isStartingRetry = false) }
            }
        }
    }
}
