package id.projectLatihan.skdmaster.ui.practice

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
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
import id.projectLatihan.skdmaster.domain.repo.BookmarkRepository
import id.projectLatihan.skdmaster.domain.repo.PackAttemptStats
import id.projectLatihan.skdmaster.domain.repo.PracticeAttemptRequest
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import id.projectLatihan.skdmaster.domain.repo.StartLiveTestOutcome
import id.projectLatihan.skdmaster.domain.model.PackSummary
import id.projectLatihan.skdmaster.domain.model.QuestionMeta
import id.projectLatihan.skdmaster.domain.model.ReportedVariationRecord
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.pack.ImportReportSummary
import kotlinx.serialization.json.Json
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PracticeSessionViewModelTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun practiceFlowChecksAnswerAdvancesAndFinishesAttempt() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)
        val startTime = 1_000L
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = startTime + testScheduler.currentTime
        }
        val fakeRepo = FakeAttemptRepository("att-test-1", itemCount = 2)
        val fakeBookmarks = FakeBookmarkRepository()
        val vm = PracticeSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "att-test-1")),
            attemptRepository = fakeRepo,
            bookmarkRepository = fakeBookmarks,
            questionRepository = FakePracticeQuestionRepository(),
            json = Json { ignoreUnknownKeys = true },
            clock = fakeClock,
        )
        try {
            runCurrent()
            assertEquals(0, vm.uiState.value.currentIndex)
            assertEquals(2, vm.uiState.value.items.size)

            vm.toggleBookmarkCurrent()
            runCurrent()
            assertTrue(vm.uiState.value.isCurrentBookmarked)

            advanceTimeBy(4_000L)
            vm.selectOption("a")
            vm.checkAnswer()
            runCurrent()

            assertTrue(vm.uiState.value.isCurrentChecked)
            assertEquals(4_000L, vm.uiState.value.items[0].timeSpentMs)

            vm.nextOrFinish()
            runCurrent()
            assertEquals(1, vm.uiState.value.currentIndex)
            assertTrue(vm.uiState.value.isLastQuestion)

            advanceTimeBy(4_000L)
            vm.selectOption("a")
            vm.checkAnswer()
            runCurrent()
            vm.nextOrFinish()
            runCurrent()

            assertEquals("att-test-1", vm.uiState.value.navigateToResultAttemptId)
            assertEquals(AttemptStatus.COMPLETED, fakeRepo.getAttempt("att-test-1")?.status)
            vm.onResultNavigationHandled()
            assertNull(vm.uiState.value.navigateToResultAttemptId)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun workbookPackModeSavesWithoutImmediateFeedbackAndAllowsPrevNext() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)
        val startTime = 10_000L
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = startTime + testScheduler.currentTime
        }
        val fakeRepo = FakeAttemptRepository("att-pack-1", itemCount = 2, mode = AttemptMode.PRACTICE_PACK)
        val vm = PracticeSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "att-pack-1")),
            attemptRepository = fakeRepo,
            bookmarkRepository = FakeBookmarkRepository(),
            questionRepository = FakePracticeQuestionRepository(),
            json = Json { ignoreUnknownKeys = true },
            clock = fakeClock,
        )
        try {
            runCurrent()
            assertTrue(vm.uiState.value.isPackWorkbookMode)

            vm.selectOption("a")
            runCurrent()
            assertFalse(vm.uiState.value.isCurrentChecked) // No immediate feedback in Pack mode!
            assertEquals("a", vm.uiState.value.items[0].selectedOptionId)

            vm.nextOrFinish()
            runCurrent()
            assertEquals(1, vm.uiState.value.currentIndex)
            vm.goPrevious()
            runCurrent()
            assertEquals(0, vm.uiState.value.currentIndex)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun optionalTimerAutoFinishesWhenFakeClockExpires() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)
        val startTime = 10_000L
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = startTime + testScheduler.currentTime
        }
        val fakeRepo = FakeAttemptRepository(
            attemptId = "att-timed",
            itemCount = 2,
            endsAtEpochMs = startTime + 2_000L, // 2 seconds left
        )
        val vm = PracticeSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "att-timed")),
            attemptRepository = fakeRepo,
            bookmarkRepository = FakeBookmarkRepository(),
            questionRepository = FakePracticeQuestionRepository(),
            json = Json { ignoreUnknownKeys = true },
            clock = fakeClock,
        )
        try {
            runCurrent()
            advanceTimeBy(2_500L)
            runCurrent()

            assertEquals("att-timed", vm.uiState.value.navigateToResultAttemptId)
            assertEquals(AttemptStatus.COMPLETED, fakeRepo.getAttempt("att-timed")?.status)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun packModeFlushesTimeSpentOnUnansweredJumpAndBackgroundPause() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)
        val startTime = 20_000L
        val fakeClock = object : AppClock {
            override fun nowEpochMs(): Long = startTime + testScheduler.currentTime
        }
        val fakeRepo = FakeAttemptRepository("att-pack-time", itemCount = 2, mode = AttemptMode.PRACTICE_PACK)
        val vm = PracticeSessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "att-pack-time")),
            attemptRepository = fakeRepo,
            bookmarkRepository = FakeBookmarkRepository(),
            questionRepository = FakePracticeQuestionRepository(),
            json = Json { ignoreUnknownKeys = true },
            clock = fakeClock,
        )
        try {
            runCurrent()
            advanceTimeBy(6_000L)
            vm.nextOrFinish() // jump Q0 -> Q1 without answering
            runCurrent()
            assertEquals(6_000L, fakeRepo.getAttemptItems("att-pack-time")[0].timeSpentMs)

            advanceTimeBy(3_000L)
            vm.onPauseOrStop()
            advanceTimeBy(15_000L)
            vm.onResumeOrStart()
            advanceTimeBy(2_000L)
            vm.finishSession()
            runCurrent()
            assertEquals(5_000L, fakeRepo.getAttemptItems("att-pack-time")[1].timeSpentMs)
        } finally {
            vm.viewModelScope.cancel()
        }
    }
}

private class FakePracticeQuestionRepository : QuestionRepository {
    override suspend fun ensureBundledPacksLoaded() = Unit
    override fun observeActiveQuestionCount(): Flow<Int> = flowOf(0)
    override fun observeCategoryCounts(): Flow<Map<TestCategory, Int>> = flowOf(emptyMap())
    override fun observePacks(): Flow<List<PackSummary>> = flowOf(emptyList())
    override fun observeImportReports(): Flow<List<ImportReportSummary>> = flowOf(emptyList())
    override suspend fun getEligibleQuestions(category: TestCategory?, subCategories: Set<SubCategory>, packId: String?, onlyReviewed: Boolean): List<StoredQuestion> = emptyList()
    override suspend fun getEligibleQuestionMetas(category: TestCategory?, subCategories: Set<SubCategory>, packId: String?, onlyReviewed: Boolean): List<QuestionMeta> = emptyList()
    override suspend fun getQuestionsByIds(ids: List<String>): List<StoredQuestion> = emptyList()
    override suspend fun setPackActive(packId: String, active: Boolean) = Unit
    override suspend fun deletePack(packId: String) = Unit
    override suspend fun markQuestionReportedWrong(questionId: String) = Unit
    override suspend fun clearQuestionReportedWrong(questionId: String) = Unit
    override suspend fun getReportedWrongIds(): List<String> = emptyList()
    override suspend fun reportVariationWrong(resolved: ResolvedQuestion, snapshotJson: String, reason: String) = Unit
    override suspend fun getReportedVariationFingerprints(): Set<String> = emptySet()
    override suspend fun getReportedVariations(): List<ReportedVariationRecord> = emptyList()
    override suspend fun clearReportedVariation(fingerprint: String) = Unit
    override fun observeUnreviewedAiQuestions(): Flow<List<StoredQuestion>> = flowOf(emptyList())
    override suspend fun markQuestionReviewed(questionId: String) = Unit
    override suspend fun getExistingStemSnippets(subCategory: SubCategory, limit: Int): List<String> = emptyList()
}

private class FakeBookmarkRepository : BookmarkRepository {
    private val sets = MutableStateFlow<Set<String>>(emptySet())
    override fun observeBookmarkedIds(targetType: String): Flow<Set<String>> = sets
    override suspend fun toggleBookmark(targetType: String, targetId: String) {
        sets.value = if (targetId in sets.value) sets.value - targetId else sets.value + targetId
    }
}

private class FakeAttemptRepository(
    attemptId: String,
    itemCount: Int,
    mode: AttemptMode = AttemptMode.PRACTICE_TOPIC,
    endsAtEpochMs: Long? = null,
) : AttemptRepository {
    private val attemptFlow = MutableStateFlow(
        AttemptRecord(
            id = attemptId,
            mode = mode,
            title = "Latihan Tes",
            startedAt = 1_000L,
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
                    difficulty = 1,
                    stem = "Soal $pos",
                    options = listOf(
                        ResolvedOption("a", "Benar", 5),
                        ResolvedOption("b", "Salah", 0),
                    ),
                    explanation = "Pembahasan $pos",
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

    override suspend fun createConfiguredPracticeAttempt(request: PracticeAttemptRequest): String =
        attemptFlow.value.id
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
    ): String = "retry-$sourceAttemptId"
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
    override fun observeLatestInProgressLiveTest(): Flow<AttemptRecord?> = flowOf(null)
    override fun observeLatestInProgressAttempt(): Flow<AttemptRecord?> = flowOf(null)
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
        itemsFlow.value = itemsFlow.value.map { item ->
            if (item.id == itemId) {
                item.copy(
                    selectedOptionId = selectedOptionId,
                    scoreEarned = item.resolved.scoreForOption(selectedOptionId),
                    timeSpentMs = item.timeSpentMs + timeSpentDeltaMs,
                    answeredAt = 5_000L,
                )
            } else {
                item
            }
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
        val completed = attemptFlow.value.copy(
            status = AttemptStatus.COMPLETED,
            finishedAt = 10_000L,
            total = itemsFlow.value.sumOf { it.scoreEarned },
        )
        attemptFlow.value = completed
        return completed
    }

    override fun observeRecentAttempts(limit: Int): Flow<List<AttemptRecord>> =
        attemptFlow.map { listOf(it) }
}
