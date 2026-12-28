package id.projectLatihan.skdmaster.ui.livetest

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.domain.model.AppThemeMode
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.AttemptStatus
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.model.UserPreferences
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.PackAttemptStats
import id.projectLatihan.skdmaster.domain.repo.PracticeAttemptRequest
import id.projectLatihan.skdmaster.domain.repo.StartLiveTestOutcome
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import id.projectLatihan.skdmaster.domain.selector.LiveTestAvailability
import id.projectLatihan.skdmaster.domain.selector.LiveTestScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveTestSessionViewModelTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun liveTestPersistsAnswerFlagPositionAndSurvivesRecreate() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)
        val startTime = 100_000L
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = startTime + testScheduler.currentTime
        }
        val repo = InMemoryLiveTestRepo(
            attemptId = "lt-1",
            endsAtEpochMs = startTime + 600_000L, // 10 min left
            itemCount = 5,
        )

        var vm1: LiveTestSessionViewModel? = null
        var vm2: LiveTestSessionViewModel? = null
        try {
            vm1 = LiveTestSessionViewModel(
                savedStateHandle = SavedStateHandle(mapOf("attemptId" to "lt-1")),
                attemptRepository = repo,
                userPreferencesRepository = FakeLiveTestPrefsRepo(),
                clock = fakeClock,
            )
            runCurrent()
            assertEquals(0, vm1.uiState.value.currentIndex)

            vm1.selectOption("a")
            vm1.toggleFlagCurrent()
            vm1.jumpTo(3)
            runCurrent()

            assertEquals(3, vm1.uiState.value.currentIndex)
            assertEquals(1, vm1.uiState.value.answeredCount)
            assertEquals(4, vm1.uiState.value.unansweredCount)
            assertEquals(1, vm1.uiState.value.flaggedCount)

            // Simulate process death / rotation by clearing vm1 and creating a brand new ViewModel instance
            vm1.viewModelScope.cancel()
            vm2 = LiveTestSessionViewModel(
                savedStateHandle = SavedStateHandle(mapOf("attemptId" to "lt-1")),
                attemptRepository = repo,
                userPreferencesRepository = FakeLiveTestPrefsRepo(),
                clock = fakeClock,
            )
            runCurrent()
            assertEquals(3, vm2.uiState.value.currentIndex)
            assertEquals("a", vm2.uiState.value.items[0].selectedOptionId)
            assertTrue(vm2.uiState.value.items[0].flagged)
        } finally {
            vm1?.viewModelScope?.cancel()
            vm2?.viewModelScope?.cancel()
        }
    }

    @Test
    fun liveTestAutoSubmitsImmediatelyWhenExpiredWhileAppWasClosed() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)
        val startTime = 500_000L
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = startTime + testScheduler.currentTime
        }
        val repo = InMemoryLiveTestRepo(
            attemptId = "lt-expired",
            endsAtEpochMs = 400_000L,
            itemCount = 3,
        )
        val vm = LiveTestSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "lt-expired")),
            attemptRepository = repo,
            userPreferencesRepository = FakeLiveTestPrefsRepo(),
            clock = fakeClock,
        )
        try {
            runCurrent()
            assertEquals("lt-expired", vm.uiState.value.navigateToResultAttemptId)
            assertEquals(AttemptStatus.COMPLETED, repo.getAttempt("lt-expired")?.status)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun liveTestAutoSubmitsWhenFakeClockReachesZeroDuringSession() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)
        val startTime = 100_000L
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = startTime + testScheduler.currentTime
        }
        val repo = InMemoryLiveTestRepo(
            attemptId = "lt-tick",
            endsAtEpochMs = startTime + 3_000L,
            itemCount = 2,
        )
        val vm = LiveTestSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "lt-tick")),
            attemptRepository = repo,
            userPreferencesRepository = FakeLiveTestPrefsRepo(),
            clock = fakeClock,
        )
        try {
            runCurrent()
            assertNull(vm.uiState.value.navigateToResultAttemptId)
            advanceTimeBy(3_500L)
            runCurrent()

            assertEquals("lt-tick", vm.uiState.value.navigateToResultAttemptId)
            assertEquals(AttemptStatus.COMPLETED, repo.getAttempt("lt-tick")?.status)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun submitExamAndCompletedRoomEmissionsTriggerResultNavigationStrictlyOnce() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)
        val startTime = 100_000L
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = startTime + testScheduler.currentTime
        }
        val repo = InMemoryLiveTestRepo(
            attemptId = "lt-once",
            endsAtEpochMs = startTime + 600_000L,
            itemCount = 3,
        )
        val vm = LiveTestSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "lt-once")),
            attemptRepository = repo,
            userPreferencesRepository = FakeLiveTestPrefsRepo(),
            clock = fakeClock,
        )
        try {
            runCurrent()
            assertNull(vm.uiState.value.navigateToResultAttemptId)

            // Manual submit updates Room to COMPLETED AND triggers navigation once
            vm.submitExam()
            runCurrent()
            assertEquals("lt-once", vm.uiState.value.navigateToResultAttemptId)

            // UI handles navigation once
            vm.onResultNavigationHandled()
            assertNull(vm.uiState.value.navigateToResultAttemptId)

            // Subsequent Room emissions or duplicate submit calls must NEVER re-trigger navigation
            repo.reEmitCompleted()
            vm.submitExam()
            runCurrent()
            assertNull(vm.uiState.value.navigateToResultAttemptId)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun timeSpentFlushedOnJumpWithoutAnswerAndOnBackgroundPause() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)
        val startTime = 100_000L
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = startTime + testScheduler.currentTime
        }
        val repo = InMemoryLiveTestRepo(
            attemptId = "lt-time",
            endsAtEpochMs = startTime + 600_000L,
            itemCount = 3,
        )
        val vm = LiveTestSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "lt-time")),
            attemptRepository = repo,
            userPreferencesRepository = FakeLiveTestPrefsRepo(),
            clock = fakeClock,
        )
        try {
            runCurrent()
            // Spend 7s on Q0 without answering, then jump to Q1
            advanceTimeBy(7_000L)
            vm.jumpTo(1)
            runCurrent()
            assertEquals(7_000L, repo.getAttemptItems("lt-time")[0].timeSpentMs)

            // Spend 5s on Q1, go to background for 30s, resume, spend 4s more, then submit
            advanceTimeBy(5_000L)
            vm.onPauseOrStop()
            advanceTimeBy(30_000L)
            vm.onResumeOrStart()
            advanceTimeBy(4_000L)
            vm.submitExam()
            runCurrent()
            assertEquals(9_000L, repo.getAttemptItems("lt-time")[1].timeSpentMs)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun skipForLaterFlagsCurrentAndJumpsToNextUnanswered() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)
        val startTime = 100_000L
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = startTime + testScheduler.currentTime
        }
        val repo = InMemoryLiveTestRepo(
            attemptId = "lt-skip",
            endsAtEpochMs = startTime + 600_000L,
            itemCount = 4,
        )
        val vm = LiveTestSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "lt-skip")),
            attemptRepository = repo,
            userPreferencesRepository = FakeLiveTestPrefsRepo(),
            clock = fakeClock,
        )
        try {
            runCurrent()
            vm.jumpTo(1)
            runCurrent()
            vm.selectOption("a")
            runCurrent()
            vm.jumpTo(0)
            runCurrent()
            vm.skipForLater()
            runCurrent()
            assertTrue(repo.getAttemptItems("lt-skip")[0].flagged)
            assertEquals(2, vm.uiState.value.currentIndex)
        } finally {
            vm.viewModelScope.cancel()
        }
    }
}

private class FakeLiveTestPrefsRepo : UserPreferencesRepository {
    private val state = MutableStateFlow(UserPreferences())
    override fun observePreferences(): Flow<UserPreferences> = state
    override suspend fun getPreferences(): UserPreferences = state.value
    override suspend fun setThemeMode(mode: AppThemeMode) = Unit
    override suspend fun setFontScale(scale: Float) = Unit
    override suspend fun setDefaultThresholdProfile(profile: ThresholdProfile) = Unit
    override suspend fun setDailyTargetQuestions(target: Int) = Unit
    override suspend fun setExamDateEpochDay(epochDay: Long?) = Unit
    override suspend fun setOnlyReviewedQuestions(onlyReviewed: Boolean) = Unit
    override suspend fun setShowTempoIndicator(enabled: Boolean) {
        state.value = state.value.copy(showTempoIndicator = enabled)
    }
    override suspend fun setAutoBackupTreeUri(uriString: String?) {
        state.value = state.value.copy(autoBackupTreeUri = uriString)
    }
    override suspend fun setLastAutoBackupStatus(status: String) {
        state.value = state.value.copy(lastAutoBackupStatus = status)
    }
    override suspend fun replacePreferences(preferences: UserPreferences) {
        state.value = preferences
    }
}

private class InMemoryLiveTestRepo(
    attemptId: String,
    endsAtEpochMs: Long,
    itemCount: Int,
) : AttemptRepository {
    private val attemptFlow = MutableStateFlow(
        AttemptRecord(
            id = attemptId,
            mode = AttemptMode.LIVE_TEST,
            title = "Live Test Simulasi",
            startedAt = 100_000L,
            endsAtEpochMs = endsAtEpochMs,
            finishedAt = null,
            status = AttemptStatus.IN_PROGRESS,
            profile = ThresholdProfile.UMUM,
            thresholdsJson = """{"profile":"UMUM","minTwk":65,"minTiu":80,"minTkp":166}""",
            scoreTwk = 0,
            scoreTiu = 0,
            scoreTkp = 0,
            total = 0,
            passed = false,
            currentPosition = 0,
        ),
    )

    private val itemsFlow = MutableStateFlow(
        List(itemCount) { pos ->
            AttemptItemRecord(
                id = "$attemptId#$pos",
                attemptId = attemptId,
                position = pos,
                questionId = "q-$pos",
                seed = pos.toLong(),
                resolved = ResolvedQuestion(
                    questionId = "q-$pos",
                    kind = QuestionKind.STATIC,
                    category = TestCategory.TWK,
                    subCategory = SubCategory.NASIONALISME,
                    difficulty = 2,
                    stem = "Soal CAT $pos",
                    options = listOf(ResolvedOption("a", "Benar", 5), ResolvedOption("b", "Salah", 0)),
                    explanation = "Pembahasan",
                ),
                selectedOptionId = null,
                scoreEarned = 0,
                flagged = false,
                timeSpentMs = 0L,
                answeredAt = null,
            )
        },
    )

    override suspend fun createPracticeAttempt(
        title: String,
        mode: AttemptMode,
        profile: ThresholdProfile,
        category: TestCategory?,
        subCategories: Set<SubCategory>,
        packId: String?,
        questionCount: Int,
        endsAtEpochMs: Long?,
        onlyReviewed: Boolean,
    ): String = attemptFlow.value.id

    override suspend fun createConfiguredPracticeAttempt(request: PracticeAttemptRequest): String = attemptFlow.value.id
    override suspend fun createDiagnosticAttempt(profile: ThresholdProfile): String = "diag"
    override suspend fun createTodayPracticeAttempt(
        profile: ThresholdProfile,
        focusSubCategories: List<SubCategory>,
        questionCount: Int,
        title: String,
    ): String = "today"
    override suspend fun createSiblingQuestionAttempt(
        subCategory: SubCategory,
        profile: ThresholdProfile,
        conceptId: String,
    ): String = "sibling"
    override suspend fun createWrongRetryAttempt(
        sourceAttemptId: String,
        profile: ThresholdProfile,
    ): String = "retry"
    override suspend fun countMatchingQuestions(request: PracticeAttemptRequest): Int = itemsFlow.value.size
    override fun observePackAttemptStats(): Flow<Map<String, PackAttemptStats>> = flowOf(emptyMap())
    override suspend fun inspectLiveTestAvailability(
        scope: LiveTestScope,
        useVisualImpairmentDuration: Boolean,
        onlyReviewed: Boolean,
        dailyTargetQuestions: Int,
    ): LiveTestAvailability = error("unused")

    override suspend fun startLiveTestAttempt(
        scope: LiveTestScope,
        profile: ThresholdProfile,
        useVisualImpairmentDuration: Boolean,
        allowMiniProportional: Boolean,
        onlyReviewed: Boolean,
    ): StartLiveTestOutcome = StartLiveTestOutcome.Started(attemptFlow.value.id)

    override fun observeLatestInProgressLiveTest(): Flow<AttemptRecord?> = attemptFlow
    override fun observeLatestInProgressAttempt(): Flow<AttemptRecord?> = attemptFlow
    override suspend fun autoFinishExpiredLiveTests(): List<String> = emptyList()
    override fun observeAttempt(attemptId: String): Flow<AttemptRecord?> = attemptFlow
    override fun observeAttemptItems(attemptId: String): Flow<List<AttemptItemRecord>> = itemsFlow
    override suspend fun getAttempt(attemptId: String): AttemptRecord? = attemptFlow.value
    override suspend fun getAttemptItems(attemptId: String): List<AttemptItemRecord> = itemsFlow.value

    override suspend fun recordAnswer(
        attemptId: String,
        itemId: String,
        selectedOptionId: String?,
        timeSpentDeltaMs: Long,
        updateQuestionStat: Boolean,
        confidence: String,
    ) {
        itemsFlow.value = itemsFlow.value.map {
            if (it.id == itemId) it.copy(selectedOptionId = selectedOptionId, scoreEarned = it.resolved.scoreForOption(selectedOptionId)) else it
        }
    }

    override suspend fun toggleFlag(itemId: String, flagged: Boolean) {
        itemsFlow.value = itemsFlow.value.map { if (it.id == itemId) it.copy(flagged = flagged) else it }
    }

    override suspend fun recordTimeSpent(itemId: String, timeSpentDeltaMs: Long) {
        itemsFlow.value = itemsFlow.value.map {
            if (it.id == itemId) it.copy(timeSpentMs = it.timeSpentMs + timeSpentDeltaMs.coerceAtLeast(0L)) else it
        }
    }

    override suspend fun markItemDisplayed(attemptId: String, itemId: String) = Unit

    override suspend fun updateCurrentPosition(attemptId: String, position: Int) {
        attemptFlow.value = attemptFlow.value.copy(currentPosition = position)
    }

    override suspend fun finishAttempt(attemptId: String): AttemptRecord {
        val done = attemptFlow.value.copy(status = AttemptStatus.COMPLETED, finishedAt = 500_000L)
        attemptFlow.value = done
        return done
    }

    fun reEmitCompleted() {
        attemptFlow.value = attemptFlow.value.copy(
            status = AttemptStatus.COMPLETED,
            finishedAt = (attemptFlow.value.finishedAt ?: 500_000L) + 1L,
        )
    }

    override fun observeRecentAttempts(limit: Int): Flow<List<AttemptRecord>> = attemptFlow.map { listOf(it) }
}
