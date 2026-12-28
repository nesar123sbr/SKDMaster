package id.projectLatihan.skdmaster.ui.result

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.AttemptStatus
import id.projectLatihan.skdmaster.domain.model.PackSummary
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ReportedVariationRecord
import id.projectLatihan.skdmaster.domain.model.ReportedWrongExportPayload
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.pack.ImportReportSummary
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.BookmarkRepository
import id.projectLatihan.skdmaster.domain.repo.PackAttemptStats
import id.projectLatihan.skdmaster.domain.repo.PracticeAttemptRequest
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import id.projectLatihan.skdmaster.domain.repo.StartLiveTestOutcome
import id.projectLatihan.skdmaster.domain.selector.LiveTestAvailability
import id.projectLatihan.skdmaster.domain.selector.LiveTestScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResultViewModelTest {

    private val json = Json { ignoreUnknownKeys = true }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun variationFingerprintIgnoresOptionOrdering() {
        val base = ResolvedQuestion(
            questionId = "gen-1",
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TIU,
            subCategory = SubCategory.BERHITUNG,
            difficulty = 2,
            stem = "Berapa 12 + 15?",
            options = listOf(
                ResolvedOption("a", "27", 5),
                ResolvedOption("b", "25", 0),
                ResolvedOption("c", "29", 0),
            ),
            explanation = "12 + 15 = 27",
        )
        val shuffled = base.copy(options = base.options.reversed())
        assertEquals(base.variationFingerprint(), shuffled.variationFingerprint())

        val renamed = base.copy(stem = "Adi dan Budi membeli buku, lalu membayar.")
        val renamedSwap = base.copy(stem = "Cika dan Dini membeli buku lalu membayar!")
        assertEquals(renamed.variationFingerprint(), renamedSwap.variationFingerprint())
    }

    @Test
    fun reportItemWrongBlocksOnlyVariationForGeneratorAndHidesStaticQuestion() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)

        val staticItem = AttemptItemRecord(
            id = "att-1#0",
            attemptId = "att-1",
            position = 0,
            questionId = "static-q-1",
            seed = 1L,
            resolved = ResolvedQuestion(
                questionId = "static-q-1",
                kind = QuestionKind.STATIC,
                category = TestCategory.TWK,
                subCategory = SubCategory.NASIONALISME,
                difficulty = 2,
                stem = "Soal statis",
                options = listOf(ResolvedOption("a", "Benar", 5), ResolvedOption("b", "Salah", 0)),
                explanation = "Pembahasan",
            ),
            selectedOptionId = "b",
            scoreEarned = 0,
            flagged = false,
            timeSpentMs = 5_000L,
            answeredAt = 20_000L,
        )
        val generatorItem = AttemptItemRecord(
            id = "att-1#1",
            attemptId = "att-1",
            position = 1,
            questionId = "tiu-berhitung-gen-01",
            seed = 2L,
            resolved = ResolvedQuestion(
                questionId = "tiu-berhitung-gen-01",
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.BERHITUNG,
                difficulty = 2,
                stem = "Hitung 18 x 4",
                options = listOf(ResolvedOption("a", "72", 5), ResolvedOption("b", "68", 0)),
                explanation = "18 x 4 = 72",
            ),
            selectedOptionId = "b",
            scoreEarned = 0,
            flagged = false,
            timeSpentMs = 8_000L,
            answeredAt = 28_000L,
        )

        val attemptRepo = FakeResultAttemptRepo("att-1", listOf(staticItem, generatorItem))
        val questionRepo = FakeResultQuestionRepo()
        val configFile = listOf(
            java.io.File("src/main/assets/config/skd_config.json"),
            java.io.File("app/src/main/assets/config/skd_config.json"),
        ).first { it.exists() }
        val config = json.decodeFromString(id.projectLatihan.skdmaster.core.SkdConfig.serializer(), configFile.readText())
        val vm = ResultViewModel(
            savedStateHandle = SavedStateHandle(mapOf("attemptId" to "att-1")),
            attemptRepository = attemptRepo,
            questionRepository = questionRepo,
            bookmarkRepository = FakeResultBookmarkRepo(),
            skdConfig = config,
            json = json,
        )

        try {
            runCurrent()
            assertFalse(vm.uiState.value.hasAnyReportedWrong)

            // Report generator item with reason -> MUST preserve reason in export JSON
            vm.reportItemWrong(generatorItem, "Kunci jawaban salah")
            runCurrent()
            assertTrue(questionRepo.reportedStaticIds.isEmpty())
            assertEquals(1, questionRepo.reportedVariations.size)
            assertEquals(generatorItem.resolved.variationFingerprint(), questionRepo.reportedVariations.first().fingerprint)
            assertEquals("tiu-berhitung-gen-01", questionRepo.reportedVariations.first().questionId)
            assertEquals("Kunci jawaban salah", questionRepo.reportedVariations.first().reason)
            assertTrue(generatorItem.id in vm.uiState.value.reportedVariationItemIds)
            assertTrue(vm.uiState.value.hasAnyReportedWrong)

            // Report static item -> hides static question ID
            vm.reportItemWrong(staticItem)
            runCurrent()
            assertEquals(listOf("static-q-1"), questionRepo.reportedStaticIds)
            assertTrue(staticItem.id in vm.uiState.value.reportedItemIds)

            // Export JSON contains both static IDs and variation snapshots + reason
            val exportRaw = vm.buildReportedWrongExportJson()
            val payload = json.decodeFromString(ReportedWrongExportPayload.serializer(), exportRaw)
            assertEquals(listOf("static-q-1"), payload.reportedWrongQuestionIds)
            assertEquals(1, payload.reportedWrongVariations.size)
            assertEquals("Hitung 18 x 4", payload.reportedWrongVariations.first().snapshot?.stem)
            assertEquals("Kunci jawaban salah", payload.reportedWrongVariations.first().reason)
        } finally {
            vm.viewModelScope.cancel()
        }
    }
}

private class FakeResultBookmarkRepo : BookmarkRepository {
    override fun observeBookmarkedIds(targetType: String): Flow<Set<String>> = flowOf(emptySet())
    override suspend fun toggleBookmark(targetType: String, targetId: String) = Unit
}

private class FakeResultQuestionRepo : QuestionRepository {
    val reportedStaticIds = mutableListOf<String>()
    val reportedVariations = mutableListOf<ReportedVariationRecord>()

    override suspend fun ensureBundledPacksLoaded() = Unit
    override fun observeActiveQuestionCount(): Flow<Int> = flowOf(0)
    override fun observeCategoryCounts(): Flow<Map<TestCategory, Int>> = flowOf(emptyMap())
    override fun observePacks(): Flow<List<PackSummary>> = flowOf(emptyList())
    override fun observeImportReports(): Flow<List<ImportReportSummary>> = flowOf(emptyList())
    override suspend fun getEligibleQuestions(
        category: TestCategory?,
        subCategories: Set<SubCategory>,
        packId: String?,
        onlyReviewed: Boolean,
    ): List<StoredQuestion> = emptyList()
    override suspend fun getEligibleQuestionMetas(
        category: TestCategory?,
        subCategories: Set<SubCategory>,
        packId: String?,
        onlyReviewed: Boolean,
    ): List<id.projectLatihan.skdmaster.domain.model.QuestionMeta> = emptyList()
    override suspend fun getQuestionsByIds(ids: List<String>): List<StoredQuestion> = emptyList()
    override suspend fun setPackActive(packId: String, active: Boolean) = Unit
    override suspend fun deletePack(packId: String) = Unit
    override suspend fun markQuestionReportedWrong(questionId: String) {
        if (questionId !in reportedStaticIds) reportedStaticIds.add(questionId)
    }
    override suspend fun clearQuestionReportedWrong(questionId: String) {
        reportedStaticIds.remove(questionId)
    }
    override suspend fun getReportedWrongIds(): List<String> = reportedStaticIds.toList()
    override suspend fun reportVariationWrong(resolved: ResolvedQuestion, snapshotJson: String, reason: String) {
        val fp = resolved.variationFingerprint()
        reportedVariations.removeAll { it.fingerprint == fp }
        reportedVariations.add(
            ReportedVariationRecord(
                fingerprint = fp,
                questionId = resolved.questionId,
                kind = resolved.kind,
                subCategory = resolved.subCategory,
                snapshotJson = snapshotJson,
                reportedAt = 99_000L,
                reason = reason,
            ),
        )
    }
    override suspend fun getReportedVariationFingerprints(): Set<String> =
        reportedVariations.map { it.fingerprint }.toSet()
    override suspend fun getReportedVariations(): List<ReportedVariationRecord> =
        reportedVariations.toList()
    override suspend fun clearReportedVariation(fingerprint: String) {
        reportedVariations.removeAll { it.fingerprint == fingerprint }
    }
    override fun observeUnreviewedAiQuestions(): Flow<List<StoredQuestion>> = flowOf(emptyList())
    override suspend fun markQuestionReviewed(questionId: String) = Unit
    override suspend fun getExistingStemSnippets(subCategory: SubCategory, limit: Int): List<String> = emptyList()
}

private class FakeResultAttemptRepo(
    attemptId: String,
    items: List<AttemptItemRecord>,
) : AttemptRepository {
    private val attemptFlow = MutableStateFlow(
        AttemptRecord(
            id = attemptId,
            mode = AttemptMode.LIVE_TEST,
            title = "Live Test",
            startedAt = 10_000L,
            endsAtEpochMs = 600_000L,
            finishedAt = 70_000L,
            status = AttemptStatus.COMPLETED,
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
    private val itemsFlow = MutableStateFlow(items)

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
    override suspend fun countMatchingQuestions(request: PracticeAttemptRequest): Int = 0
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
    ) = Unit
    override suspend fun toggleFlag(itemId: String, flagged: Boolean) = Unit
    override suspend fun recordTimeSpent(itemId: String, timeSpentDeltaMs: Long) = Unit
    override suspend fun markItemDisplayed(attemptId: String, itemId: String) = Unit
    override suspend fun updateCurrentPosition(attemptId: String, position: Int) = Unit
    override suspend fun finishAttempt(attemptId: String): AttemptRecord = attemptFlow.value
    override fun observeRecentAttempts(limit: Int): Flow<List<AttemptRecord>> = flowOf(listOf(attemptFlow.value))
}
