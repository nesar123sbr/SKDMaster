package id.projectLatihan.skdmaster.ui.livetest

import androidx.lifecycle.SavedStateHandle
import id.projectLatihan.skdmaster.core.AppClock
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
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.PackAttemptStats
import id.projectLatihan.skdmaster.domain.repo.PracticeAttemptRequest
import id.projectLatihan.skdmaster.domain.repo.StartLiveTestOutcome
import id.projectLatihan.skdmaster.domain.selector.LiveTestAvailability
import id.projectLatihan.skdmaster.domain.selector.LiveTestScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveTestSessionViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun liveTestPersistsAnswerFlagPositionAndSurvivesRecreate() = runTest {
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = 100_000L
        }
        val repo = InMemoryLiveTestRepo(
            attemptId = "lt-1",
            endsAtEpochMs = 100_000L + 600_000L, // 10 min left
            itemCount = 5,
        )

        val vm1 = LiveTestSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "lt-1")),
            attemptRepository = repo,
            clock = fakeClock,
        )
        dispatcher.scheduler.runCurrent()
        assertEquals(0, vm1.uiState.value.currentIndex)

        vm1.selectOption("a")
        vm1.toggleFlagCurrent()
        vm1.jumpTo(3)
        dispatcher.scheduler.runCurrent()

        assertEquals(3, vm1.uiState.value.currentIndex)
        assertEquals(1, vm1.uiState.value.answeredCount)
        assertEquals(4, vm1.uiState.value.unansweredCount)
        assertEquals(1, vm1.uiState.value.flaggedCount)

        // Simulate process death / rotation by creating a brand new ViewModel instance
        val vm2 = LiveTestSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "lt-1")),
            attemptRepository = repo,
            clock = fakeClock,
        )
        dispatcher.scheduler.runCurrent()
        assertEquals(3, vm2.uiState.value.currentIndex)
        assertEquals("a", vm2.uiState.value.items[0].selectedOptionId)
        assertTrue(vm2.uiState.value.items[0].flagged)
    }

    @Test
    fun liveTestAutoSubmitsImmediatelyWhenExpiredWhileAppWasClosed() = runTest {
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = 500_000L // past endsAtEpochMs = 400_000L
        }
        val repo = InMemoryLiveTestRepo(
            attemptId = "lt-expired",
            endsAtEpochMs = 400_000L,
            itemCount = 3,
        )
        val vm = LiveTestSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "lt-expired")),
            attemptRepository = repo,
            clock = fakeClock,
        )
        val events = mutableListOf<String>()
        val job = launch { events.add(vm.submittedEvents.first()) }

        dispatcher.scheduler.runCurrent()
        runCurrent()
        assertEquals(listOf("lt-expired"), events)
        assertEquals(AttemptStatus.COMPLETED, repo.getAttempt("lt-expired")?.status)
        job.cancel()
    }

    @Test
    fun liveTestAutoSubmitsWhenFakeClockReachesZeroDuringSession() = runTest {
        var now = 100_000L
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = now
        }
        val repo = InMemoryLiveTestRepo(
            attemptId = "lt-tick",
            endsAtEpochMs = 103_000L,
            itemCount = 2,
        )
        val vm = LiveTestSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "lt-tick")),
            attemptRepository = repo,
            clock = fakeClock,
        )
        val events = mutableListOf<String>()
        val job = launch { events.add(vm.submittedEvents.first()) }

        dispatcher.scheduler.runCurrent()
        now = 104_000L
        dispatcher.scheduler.advanceTimeBy(1_500L)
        dispatcher.scheduler.runCurrent()
        runCurrent()

        assertEquals(listOf("lt-tick"), events)
        assertEquals(AttemptStatus.COMPLETED, repo.getAttempt("lt-tick")?.status)
        job.cancel()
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
    override suspend fun createWrongRetryAttempt(sourceAttemptId: String): String = "retry"
    override suspend fun countMatchingQuestions(request: PracticeAttemptRequest): Int = itemsFlow.value.size
    override fun observePackAttemptStats(): Flow<Map<String, PackAttemptStats>> = flowOf(emptyMap())
    override suspend fun inspectLiveTestAvailability(
        scope: LiveTestScope,
        useVisualImpairmentDuration: Boolean,
        onlyReviewed: Boolean,
    ): LiveTestAvailability = error("unused")

    override suspend fun startLiveTestAttempt(
        scope: LiveTestScope,
        profile: ThresholdProfile,
        useVisualImpairmentDuration: Boolean,
        allowMiniProportional: Boolean,
        onlyReviewed: Boolean,
    ): StartLiveTestOutcome = StartLiveTestOutcome.Started(attemptFlow.value.id)

    override fun observeLatestInProgressLiveTest(): Flow<AttemptRecord?> = attemptFlow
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
    ) {
        itemsFlow.value = itemsFlow.value.map {
            if (it.id == itemId) it.copy(selectedOptionId = selectedOptionId, scoreEarned = it.resolved.scoreForOption(selectedOptionId)) else it
        }
    }

    override suspend fun toggleFlag(itemId: String, flagged: Boolean) {
        itemsFlow.value = itemsFlow.value.map { if (it.id == itemId) it.copy(flagged = flagged) else it }
    }

    override suspend fun updateCurrentPosition(attemptId: String, position: Int) {
        attemptFlow.value = attemptFlow.value.copy(currentPosition = position)
    }

    override suspend fun finishAttempt(attemptId: String): AttemptRecord {
        val done = attemptFlow.value.copy(status = AttemptStatus.COMPLETED, finishedAt = 500_000L)
        attemptFlow.value = done
        return done
    }

    override fun observeRecentAttempts(limit: Int): Flow<List<AttemptRecord>> = attemptFlow.map { listOf(it) }
}
