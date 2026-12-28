package id.projectLatihan.skdmaster.ui.learn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.LessonBlock
import id.projectLatihan.skdmaster.domain.model.LessonWithProgress
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.LessonRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import id.projectLatihan.skdmaster.ui.nav.AppRoute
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

data class DynamicExampleState(
    val variantIndex: Int = 0,
    val question: ResolvedQuestion? = null,
    val showExplanation: Boolean = false,
    val isLoading: Boolean = true,
    val isExhausted: Boolean = false,
)

data class LessonDetailUiState(
    val isLoading: Boolean = true,
    val lessonWithProgress: LessonWithProgress? = null,
    val fontScale: Float = 1.0f,
    val examples: Map<String, DynamicExampleState> = emptyMap(),
    val isStartingQuiz: Boolean = false,
    val quizError: String? = null,
)

@HiltViewModel
class LessonDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val lessonRepository: LessonRepository,
    private val attemptRepository: AttemptRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val lessonId: String = savedStateHandle.get<String>("lessonId")
        ?: savedStateHandle.toRoute<AppRoute.LessonDetail>().lessonId

    private val _uiState = MutableStateFlow(LessonDetailUiState())
    val uiState: StateFlow<LessonDetailUiState> = _uiState.asStateFlow()

    private val _openQuizEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val openQuizEvents: SharedFlow<String> = _openQuizEvents.asSharedFlow()

    private val loadedTemplates = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            lessonRepository.ensureBundledLessonsLoaded()
            lessonRepository.updateProgress(lessonId, scrollPos = 0, completed = false)
        }
        viewModelScope.launch {
            lessonRepository.observeLesson(lessonId).collect { lwp ->
                _uiState.update { it.copy(isLoading = false, lessonWithProgress = lwp) }
            }
        }
    }

    /** Lazy-load example ONLY when its card actually enters viewport so exposure_ledger isn't burned unread. */
    fun ensureExampleLoaded(templateId: String) {
        if (loadedTemplates.add(templateId)) {
            loadExampleVariant(templateId, 0)
        }
    }

    fun increaseFont() {
        _uiState.update { it.copy(fontScale = (it.fontScale + 0.1f).coerceAtMost(1.45f)) }
    }

    fun decreaseFont() {
        _uiState.update { it.copy(fontScale = (it.fontScale - 0.1f).coerceAtLeast(0.85f)) }
    }

    fun toggleBookmark() {
        viewModelScope.launch {
            lessonRepository.toggleLessonBookmark(lessonId)
        }
    }

    fun markCompleted() {
        viewModelScope.launch {
            lessonRepository.updateProgress(lessonId, scrollPos = 100, completed = true)
        }
    }

    fun saveScrollPos(pos: Int) {
        viewModelScope.launch {
            lessonRepository.updateProgress(lessonId, scrollPos = pos, completed = false)
        }
    }

    fun nextExampleVariant(templateId: String) {
        val nextIdx = (_uiState.value.examples[templateId]?.variantIndex ?: 0) + 1
        loadExampleVariant(templateId, nextIdx)
    }

    fun toggleExampleExplanation(templateId: String) {
        _uiState.update { state ->
            val cur = state.examples[templateId] ?: DynamicExampleState()
            state.copy(examples = state.examples + (templateId to cur.copy(showExplanation = !cur.showExplanation)))
        }
    }

    private fun loadExampleVariant(templateId: String, variantIndex: Int) {
        _uiState.update { state ->
            val cur = state.examples[templateId] ?: DynamicExampleState()
            state.copy(examples = state.examples + (templateId to cur.copy(isLoading = true, isExhausted = false)))
        }
        viewModelScope.launch {
            val resolved = lessonRepository.resolveDynamicExample(templateId, variantIndex)
            _uiState.update { state ->
                state.copy(
                    examples = state.examples + (
                        templateId to DynamicExampleState(
                            variantIndex = variantIndex,
                            question = resolved,
                            showExplanation = false,
                            isLoading = false,
                            isExhausted = resolved == null,
                        )
                    ),
                )
            }
        }
    }

    fun startMiniQuiz(quizBlock: LessonBlock.Quiz) {
        if (_uiState.value.isStartingQuiz) return
        val lesson = _uiState.value.lessonWithProgress?.lesson ?: return
        val targetSub = quizBlock.subCategory?.let { SubCategory.fromCodeOrNull(it) } ?: lesson.subCategory

        viewModelScope.launch {
            _uiState.update { it.copy(isStartingQuiz = true, quizError = null) }
            val prefs = userPreferencesRepository.observePreferences().first()
            runCatching {
                attemptRepository.createPracticeAttempt(
                    title = quizBlock.title,
                    mode = AttemptMode.MINI_QUIZ,
                    profile = prefs.defaultThresholdProfile,
                    category = targetSub.category,
                    subCategories = setOf(targetSub),
                    questionCount = quizBlock.count.coerceIn(1, 10),
                    onlyReviewed = prefs.onlyReviewedQuestions,
                )
            }.onSuccess { attemptId ->
                _uiState.update { it.copy(isStartingQuiz = false) }
                _openQuizEvents.tryEmit(attemptId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isStartingQuiz = false,
                        quizError = err.message ?: "Gagal memulai mini-kuis.",
                    )
                }
            }
        }
    }
}
