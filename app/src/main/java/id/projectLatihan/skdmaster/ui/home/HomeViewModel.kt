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
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import id.projectLatihan.skdmaster.domain.repo.StatsRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import id.projectLatihan.skdmaster.domain.scoring.HomeDashboardCalculator
import id.projectLatihan.skdmaster.domain.scoring.HomeDashboardMetrics
import id.projectLatihan.skdmaster.domain.scoring.ResumeKind
import id.projectLatihan.skdmaster.domain.scoring.ResumeTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId
import javax.inject.Inject

data class HomeUiState(
    val config: SkdConfig,
    val stats: StatsOverview = StatsOverview(),
    val dashboard: HomeDashboardMetrics = HomeDashboardMetrics(),
    val resumeTarget: ResumeTarget? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    config: SkdConfig,
    private val statsRepository: StatsRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val attemptRepository: AttemptRepository,
    private val questionRepository: QuestionRepository,
    private val lessonRepository: LessonRepository,
    private val clock: AppClock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState(config = config))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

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
            combine(metricsFlow, resumeFlow) { (overview, timestamps, prefs), (liveTest, anyAttempt, lessons) ->
                val now = clock.nowEpochMs()
                val dashboard = HomeDashboardCalculator.calculate(
                    nowEpochMs = now,
                    zoneId = ZoneId.systemDefault(),
                    examDateEpochDay = prefs.examDateEpochDay,
                    dailyTargetQuestions = prefs.dailyTargetQuestions,
                    answeredEpochMs = timestamps.answeredEpochMs,
                    lessonCompletedEpochMs = timestamps.lessonCompletedEpochMs,
                )
                val resume = resolveResumeTarget(
                    liveTest = liveTest,
                    anyInProgressAttempt = anyAttempt,
                    lessons = lessons,
                    nowEpochMs = now,
                )
                Triple(overview, dashboard, resume)
            }.collect { (overview, dashboard, resume) ->
                _uiState.update {
                    it.copy(
                        stats = overview,
                        dashboard = dashboard,
                        resumeTarget = resume,
                    )
                }
            }
        }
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
