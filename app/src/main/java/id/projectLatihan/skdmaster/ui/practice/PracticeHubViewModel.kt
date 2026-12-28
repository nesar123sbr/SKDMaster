package id.projectLatihan.skdmaster.ui.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.PackSummary
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.PackAttemptStats
import id.projectLatihan.skdmaster.domain.repo.PracticeAttemptRequest
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import id.projectLatihan.skdmaster.domain.selector.QuestionSourceFilter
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

enum class PracticeSegment {
    TOPIK,
    PAKET,
}

data class PracticeHubUiState(
    val config: SkdConfig,
    val selectedSegment: PracticeSegment = PracticeSegment.TOPIK,
    val totalActiveQuestions: Int = 0,
    val countsByCategory: Map<TestCategory, Int> = emptyMap(),
    val packs: List<PackSummary> = emptyList(),
    val packStats: Map<String, PackAttemptStats> = emptyMap(),
    // Wizard configuration
    val selectedCategory: TestCategory? = null,
    val selectedSubCategories: Set<SubCategory> = emptySet(),
    val questionCount: Int = 10,
    val selectedDifficulties: Set<Int> = emptySet(),
    val sourceFilter: QuestionSourceFilter = QuestionSourceFilter.ALL,
    val timerMinutes: Int? = null,
    val onlyReviewedQuestions: Boolean = false,
    val defaultThresholdProfile: ThresholdProfile = ThresholdProfile.UMUM,
    val matchingCount: Int = 0,
    val isLoadingBank: Boolean = true,
    val isStartingSession: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class PracticeHubViewModel @Inject constructor(
    config: SkdConfig,
    private val questionRepository: QuestionRepository,
    private val attemptRepository: AttemptRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val clock: AppClock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PracticeHubUiState(config = config))
    val uiState: StateFlow<PracticeHubUiState> = _uiState.asStateFlow()

    private val _openAttemptEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val openAttemptEvents: SharedFlow<String> = _openAttemptEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            questionRepository.ensureBundledPacksLoaded()
            _uiState.update { it.copy(isLoadingBank = false) }
            refreshMatchingCount()
        }
        viewModelScope.launch {
            userPreferencesRepository.observePreferences().collect { prefs ->
                val changed = _uiState.value.onlyReviewedQuestions != prefs.onlyReviewedQuestions
                _uiState.update {
                    it.copy(
                        onlyReviewedQuestions = prefs.onlyReviewedQuestions,
                        defaultThresholdProfile = prefs.defaultThresholdProfile,
                    )
                }
                if (changed) {
                    refreshMatchingCount()
                }
            }
        }
        viewModelScope.launch {
            combine(
                questionRepository.observeActiveQuestionCount(),
                questionRepository.observeCategoryCounts(),
                questionRepository.observePacks(),
                attemptRepository.observePackAttemptStats(),
            ) { total, byCat, packs, packStats ->
                listOf(total, byCat, packs, packStats)
            }.collect { values ->
                @Suppress("UNCHECKED_CAST")
                _uiState.update {
                    it.copy(
                        totalActiveQuestions = values[0] as Int,
                        countsByCategory = values[1] as Map<TestCategory, Int>,
                        packs = (values[2] as List<PackSummary>).filter { p -> p.active },
                        packStats = values[3] as Map<String, PackAttemptStats>,
                    )
                }
                refreshMatchingCount()
            }
        }
    }

    fun selectSegment(segment: PracticeSegment) {
        _uiState.update { it.copy(selectedSegment = segment, errorMessage = null) }
    }

    fun selectCategory(category: TestCategory?) {
        _uiState.update {
            it.copy(
                selectedCategory = category,
                selectedSubCategories = emptySet(),
                errorMessage = null,
            )
        }
        refreshMatchingCount()
    }

    fun toggleSubCategory(sub: SubCategory) {
        _uiState.update { state ->
            val next = if (sub in state.selectedSubCategories) {
                state.selectedSubCategories - sub
            } else {
                state.selectedSubCategories + sub
            }
            state.copy(selectedSubCategories = next, errorMessage = null)
        }
        refreshMatchingCount()
    }

    fun selectQuestionCount(count: Int) {
        _uiState.update { it.copy(questionCount = count, errorMessage = null) }
    }

    fun toggleDifficulty(level: Int) {
        _uiState.update { state ->
            val next = if (level in state.selectedDifficulties) {
                state.selectedDifficulties - level
            } else {
                state.selectedDifficulties + level
            }
            state.copy(selectedDifficulties = next, errorMessage = null)
        }
        refreshMatchingCount()
    }

    fun selectSource(source: QuestionSourceFilter) {
        _uiState.update { it.copy(sourceFilter = source, errorMessage = null) }
        refreshMatchingCount()
    }

    fun selectTimerMinutes(minutes: Int?) {
        _uiState.update { it.copy(timerMinutes = minutes) }
    }

    fun startConfiguredTopicPractice() {
        val state = _uiState.value
        if (state.isStartingSession) return
        viewModelScope.launch {
            _uiState.update { it.copy(isStartingSession = true, errorMessage = null) }
            val catLabel = state.selectedCategory?.name ?: "SKD Campuran"
            val effectiveCount = state.questionCount.coerceAtMost(state.matchingCount.coerceAtLeast(1))
            val endsAt = state.timerMinutes?.let { clock.nowEpochMs() + it * 60_000L }
            val request = buildCurrentTopicRequest(
                title = "Latihan $catLabel ($effectiveCount Soal)",
                endsAtEpochMs = endsAt,
            )
            runCatching {
                attemptRepository.createConfiguredPracticeAttempt(request)
            }.onSuccess { attemptId ->
                _uiState.update { it.copy(isStartingSession = false) }
                _openAttemptEvents.tryEmit(attemptId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isStartingSession = false,
                        errorMessage = err.message ?: "Gagal memulai latihan.",
                    )
                }
            }
        }
    }

    fun startPackPractice(pack: PackSummary) {
        if (_uiState.value.isStartingSession) return
        val alreadyAttempted = _uiState.value.packStats.containsKey(pack.packId)
        viewModelScope.launch {
            _uiState.update { it.copy(isStartingSession = true, errorMessage = null) }
            val request = PracticeAttemptRequest(
                title = pack.title,
                mode = AttemptMode.PRACTICE_PACK,
                profile = _uiState.value.defaultThresholdProfile,
                packId = pack.packId,
                questionCount = pack.questionCount.coerceAtLeast(1),
                onlyReviewed = _uiState.value.onlyReviewedQuestions,
                boostWeakSubCategories = false,
                allowRepeat = alreadyAttempted,
            )
            runCatching {
                attemptRepository.createConfiguredPracticeAttempt(request)
            }.onSuccess { attemptId ->
                _uiState.update { it.copy(isStartingSession = false) }
                _openAttemptEvents.tryEmit(attemptId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isStartingSession = false,
                        errorMessage = err.message ?: "Gagal memulai paket soal.",
                    )
                }
            }
        }
    }

    private fun refreshMatchingCount() {
        viewModelScope.launch {
            val count = runCatching {
                attemptRepository.countMatchingQuestions(buildCurrentTopicRequest(title = "", endsAtEpochMs = null))
            }.getOrDefault(0)
            _uiState.update { it.copy(matchingCount = count) }
        }
    }

    private fun buildCurrentTopicRequest(title: String, endsAtEpochMs: Long?): PracticeAttemptRequest {
        val s = _uiState.value
        return PracticeAttemptRequest(
            title = title,
            mode = AttemptMode.PRACTICE_TOPIC,
            profile = s.defaultThresholdProfile,
            category = s.selectedCategory,
            subCategories = s.selectedSubCategories,
            questionCount = s.questionCount,
            difficulties = s.selectedDifficulties,
            source = s.sourceFilter,
            endsAtEpochMs = endsAtEpochMs,
            onlyReviewed = s.onlyReviewedQuestions,
            boostWeakSubCategories = true,
        )
    }
}
