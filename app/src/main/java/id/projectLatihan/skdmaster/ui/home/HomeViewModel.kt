package id.projectLatihan.skdmaster.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.LessonStatus
import id.projectLatihan.skdmaster.domain.model.LessonWithProgress
import id.projectLatihan.skdmaster.domain.model.StatsOverview
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.LessonRepository
import id.projectLatihan.skdmaster.domain.repo.MistakeRepository
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import id.projectLatihan.skdmaster.domain.repo.StatsRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import id.projectLatihan.skdmaster.domain.scoring.HomeDashboardCalculator
import id.projectLatihan.skdmaster.domain.scoring.HomeDashboardMetrics
import id.projectLatihan.skdmaster.domain.scoring.MasteryMap
import id.projectLatihan.skdmaster.domain.scoring.ResumeKind
import id.projectLatihan.skdmaster.domain.scoring.ResumeTarget
import id.projectLatihan.skdmaster.domain.scoring.TodayPlan
import id.projectLatihan.skdmaster.domain.scoring.TodayPlanCalculator
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId
import javax.inject.Inject

data class HomeUiState(
    val config: SkdConfig,
    val stats: StatsOverview = StatsOverview(),
    val dashboard: HomeDashboardMetrics = HomeDashboardMetrics(),
    val resumeTarget: ResumeTarget? = null,
    val masteryMap: MasteryMap = MasteryMap(),
    val todayPlan: TodayPlan? = null,
    val unresolvedMistakeCount: Int = 0,
    val actionMessage: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    config: SkdConfig,
    private val statsRepository: StatsRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val attemptRepository: AttemptRepository,
    private val questionRepository: QuestionRepository,
    private val lessonRepository: LessonRepository,
    private val mistakeRepository: MistakeRepository,
    private val clock: AppClock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState(config = config))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _openAttemptEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val openAttemptEvents: SharedFlow<String> = _openAttemptEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            questionRepository.ensureBundledPacksLoaded()
            lessonRepository.ensureBundledLessonsLoaded()
        }
        viewModelScope.launch {
            val metricsFlow = combine(
                statsRepository.observeStatsOverview(),
                statsRepository.observeActivityTimestamps(),
                userPreferencesRepository.observePreferences(),
            ) { overview, timestamps, prefs ->
                Triple(overview, timestamps, prefs)
            }
            val resumeFlow = combine(
                attemptRepository.observeLatestInProgressLiveTest(),
                attemptRepository.observeLatestInProgressAttempt(),
                lessonRepository.observeLessonsWithProgress(),
            ) { liveTest, anyAttempt, lessons ->
                Triple(liveTest, anyAttempt, lessons)
            }
            val learningFlow = combine(
                mistakeRepository.observeMasteryMap(),
                mistakeRepository.observeMistakes(),
            ) { mastery, mistakes ->
                mastery to mistakes.count { !it.resolved }
            }
            combine(metricsFlow, resumeFlow, learningFlow) { (overview, timestamps, prefs), (liveTest, anyAttempt, lessons), (mastery, unresolvedCount) ->
                val now = clock.nowEpochMs()
                val dashboard = HomeDashboardCalculator.calculate(
                    nowEpochMs = now,
                    zoneId = ZoneId.systemDefault(),
                    examDateEpochDay = prefs.effectiveExamDateEpochDay,
                    dailyTargetQuestions = prefs.dailyTargetQuestions,
                    answeredEpochMs = timestamps.answeredEpochMs,
                    lessonCompletedEpochMs = timestamps.lessonCompletedEpochMs,
                )
                val todayPlan = TodayPlanCalculator.build(
                    masteryMap = mastery,
                    daysUntilExam = dashboard.examCountdown?.daysRemaining,
                    activeSubCategories = config.allQuotas().keys.toList(),
                    subCategoryQuotas = config.allQuotas(),
                )
                val resume = resolveResumeTarget(
                    liveTest = liveTest,
                    anyInProgressAttempt = anyAttempt,
                    lessons = lessons,
                    nowEpochMs = now,
                )
                HomeUiState(
                    config = config,
                    stats = overview,
                    dashboard = dashboard,
                    resumeTarget = resume,
                    masteryMap = mastery,
                    todayPlan = todayPlan,
                    unresolvedMistakeCount = unresolvedCount,
                    actionMessage = _uiState.value.actionMessage,
                )
            }.collect { next ->
                _uiState.value = next
            }
        }
    }

    fun startDiagnostic() {
        viewModelScope.launch {
            val prefs = userPreferencesRepository.observePreferences().first()
            runCatching {
                attemptRepository.createDiagnosticAttempt(prefs.defaultThresholdProfile)
            }.onSuccess { attemptId ->
                _openAttemptEvents.tryEmit(attemptId)
            }.onFailure { err ->
                _uiState.update { it.copy(actionMessage = err.message ?: "Stok soal diagnostik habis.") }
            }
        }
    }

    fun startTodayPractice() {
        val plan = _uiState.value.todayPlan ?: return
        viewModelScope.launch {
            val prefs = userPreferencesRepository.observePreferences().first()
            val title = if (plan.isLightReviewHMinus1) {
                "Ulasan Ringan H-1 (${plan.recommendedQuestionCount} Soal)"
            } else {
                "Latihan Hari Ini (${plan.recommendedQuestionCount} Soal)"
            }
            runCatching {
                attemptRepository.createTodayPracticeAttempt(
                    profile = prefs.defaultThresholdProfile,
                    focusSubCategories = plan.focusSubCategories,
                    questionCount = plan.recommendedQuestionCount,
                    title = title,
                )
            }.onSuccess { attemptId ->
                _openAttemptEvents.tryEmit(attemptId)
            }.onFailure { err ->
                _uiState.update { it.copy(actionMessage = err.message ?: "Stok soal baru untuk hari ini habis.") }
            }
        }
    }

    fun dismissActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    internal fun resolveResumeTarget(
        liveTest: AttemptRecord?,
        anyInProgressAttempt: AttemptRecord?,
        lessons: List<LessonWithProgress>,
        nowEpochMs: Long,
    ): ResumeTarget? {
        if (liveTest != null && (liveTest.endsAtEpochMs == null || liveTest.endsAtEpochMs > nowEpochMs)) {
            return ResumeTarget(
                kind = ResumeKind.LIVE_TEST,
                targetId = liveTest.id,
                title = liveTest.title,
                currentQuestionNumber = liveTest.currentPosition + 1,
            )
        }
        val practice = anyInProgressAttempt?.takeIf {
            it.mode != AttemptMode.LIVE_TEST &&
                (it.endsAtEpochMs == null || it.endsAtEpochMs > nowEpochMs)
        }
        if (practice != null) {
            return ResumeTarget(
                kind = ResumeKind.PRACTICE,
                targetId = practice.id,
                title = practice.title,
                currentQuestionNumber = practice.currentPosition + 1,
            )
        }
        val activeLesson = lessons.firstOrNull { it.status == LessonStatus.IN_PROGRESS }
        if (activeLesson != null) {
            return ResumeTarget(
                kind = ResumeKind.LESSON,
                targetId = activeLesson.lesson.lessonId,
                title = activeLesson.lesson.title,
                currentQuestionNumber = null,
            )
        }
        return null
    }
}
