package id.projectLatihan.skdmaster.domain.scoring

import id.projectLatihan.skdmaster.core.SkdConfig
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
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class StatsAggregatorTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun loadConfig(): SkdConfig {
        val candidates = listOf(
            File("src/main/assets/config/skd_config.json"),
            File("app/src/main/assets/config/skd_config.json"),
        )
        return json.decodeFromString(SkdConfig.serializer(), candidates.first { it.exists() }.readText())
    }

    private fun makeItem(
        attemptId: String,
        pos: Int,
        category: TestCategory,
        subCategory: SubCategory,
        selectedOptionId: String?,
        scoreEarned: Int,
        timeSpentMs: Long,
    ): AttemptItemRecord {
        val options = if (category == TestCategory.TKP) {
            listOf(
                ResolvedOption("a", "Opsi 5", 5),
                ResolvedOption("b", "Opsi 4", 4),
                ResolvedOption("c", "Opsi 3", 3),
                ResolvedOption("d", "Opsi 2", 2),
                ResolvedOption("e", "Opsi 1", 1),
            )
        } else {
            listOf(
                ResolvedOption("a", "Benar", 5),
                ResolvedOption("b", "Salah", 0),
            )
        }
        return AttemptItemRecord(
            id = "$attemptId#$pos",
            attemptId = attemptId,
            position = pos,
            questionId = "q-$attemptId-$pos",
            seed = pos.toLong(),
            resolved = ResolvedQuestion(
                questionId = "q-$attemptId-$pos",
                kind = QuestionKind.STATIC,
                category = category,
                subCategory = subCategory,
                difficulty = 2,
                stem = "Soal $pos",
                options = options,
                explanation = "Pembahasan",
            ),
            selectedOptionId = selectedOptionId,
            scoreEarned = scoreEarned,
            flagged = false,
            timeSpentMs = timeSpentMs,
            answeredAt = if (selectedOptionId != null) 1_000L else null,
        )
    }

    @Test
    fun handCalculatedStatsMatchCountingRulesExactly() {
        val config = loadConfig()

        // Session 1: COMPLETED LIVE_TEST (UMUM, finishedAt = 1000) -> TWK 5, TIU 5, TKP 9, Total 19
        val s1 = AttemptRecord(
            id = "s1",
            mode = AttemptMode.LIVE_TEST,
            title = "Live Test 1",
            startedAt = 500L,
            endsAtEpochMs = 600_500L,
            finishedAt = 1_000L,
            status = AttemptStatus.COMPLETED,
            profile = ThresholdProfile.UMUM,
            thresholdsJson = """{"profile":"UMUM","minTwk":65,"minTiu":80,"minTkp":166}""",
            scoreTwk = 5,
            scoreTiu = 5,
            scoreTkp = 9,
            total = 19,
            passed = false,
            currentPosition = 6,
        )
        // Session 2: COMPLETED LIVE_TEST (DISABILITAS_PAPUA, finishedAt = 2000) -> TWK 5, TIU 0, TKP 4, Total 9
        val s2 = AttemptRecord(
            id = "s2",
            mode = AttemptMode.LIVE_TEST,
            title = "Live Test 2",
            startedAt = 1_500L,
            endsAtEpochMs = 601_500L,
            finishedAt = 2_000L,
            status = AttemptStatus.COMPLETED,
            profile = ThresholdProfile.DISABILITAS_PAPUA,
            thresholdsJson = """{"profile":"DISABILITAS_PAPUA","minTotal":286,"minTiu":60}""",
            scoreTwk = 5,
            scoreTiu = 0,
            scoreTkp = 4,
            total = 9,
            passed = false,
            currentPosition = 3,
        )
        // Session 3: IN_PROGRESS PRACTICE_TOPIC (left abandoned) -> checked item counts; unchecked does NOT; score excluded!
        val s3 = AttemptRecord(
            id = "s3",
            mode = AttemptMode.PRACTICE_TOPIC,
            title = "Latihan Topik Belum Selesai",
            startedAt = 2_500L,
            endsAtEpochMs = null,
            finishedAt = null,
            status = AttemptStatus.IN_PROGRESS,
            profile = ThresholdProfile.UMUM,
            thresholdsJson = """{"profile":"UMUM","minTwk":65,"minTiu":80,"minTkp":166}""",
            scoreTwk = 5,
            scoreTiu = 0,
            scoreTkp = 0,
            total = 5,
            passed = false,
            currentPosition = 1,
        )
        // Session 4: IN_PROGRESS LIVE_TEST -> neither items nor scores count yet!
        val s4 = AttemptRecord(
            id = "s4",
            mode = AttemptMode.LIVE_TEST,
            title = "Live Test Aktif",
            startedAt = 3_000L,
            endsAtEpochMs = 900_000L,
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
        )

        val items = listOf(
            // s1 (all 7 count)
            makeItem("s1", 0, TestCategory.TWK, SubCategory.NASIONALISME, "a", 5, 10_000L),
            makeItem("s1", 1, TestCategory.TWK, SubCategory.INTEGRITAS, "b", 0, 20_000L),
            makeItem("s1", 2, TestCategory.TIU, SubCategory.BERHITUNG, "a", 5, 15_000L),
            makeItem("s1", 3, TestCategory.TIU, SubCategory.SILOGISME, null, 0, 0L),
            makeItem("s1", 4, TestCategory.TKP, SubCategory.PELAYANAN_PUBLIK, "a", 5, 12_000L),
            makeItem("s1", 5, TestCategory.TKP, SubCategory.PELAYANAN_PUBLIK, "b", 4, 18_000L),
            makeItem("s1", 6, TestCategory.TKP, SubCategory.PROFESIONALISME, null, 0, 0L),
            // s2 (all 4 count)
            makeItem("s2", 0, TestCategory.TWK, SubCategory.NASIONALISME, "a", 5, 8_000L),
            makeItem("s2", 1, TestCategory.TIU, SubCategory.SILOGISME, "b", 0, 25_000L),
            makeItem("s2", 2, TestCategory.TKP, SubCategory.JEJARING_KERJA, "c", 3, 10_000L),
            makeItem("s2", 3, TestCategory.TKP, SubCategory.PROFESIONALISME, "e", 1, 20_000L),
            // s3 (only pos 0 checked counts; pos 1 unchecked excluded)
            makeItem("s3", 0, TestCategory.TWK, SubCategory.NASIONALISME, "a", 5, 6_000L),
            makeItem("s3", 1, TestCategory.TIU, SubCategory.BERHITUNG, null, 0, 0L),
            // s4 (in-progress LIVE_TEST -> completely excluded)
            makeItem("s4", 0, TestCategory.TIU, SubCategory.BERHITUNG, "a", 5, 5_000L),
        )

        val stats = StatsAggregator.computeFromRawRecords(
            attempts = listOf(s1, s2, s3, s4),
            items = items,
            config = config,
        )

        // TWK: 4 total, 3 correct, 1 wrong, 0 empty, 75.0% accuracy, avg time = (10+20+8+6)/4 = 11.0s
        assertEquals(4, stats.twk.total)
        assertEquals(3, stats.twk.correct)
        assertEquals(1, stats.twk.wrong)
        assertEquals(0, stats.twk.empty)
        assertEquals(75.0, stats.twk.accuracyPercent, 0.001)
        assertEquals(11.0, stats.twk.avgTimeSeconds, 0.001)

        // TIU: 3 total, 1 correct, 1 wrong, 1 empty, 33.333% accuracy, avg time = (15+25)/2 = 20.0s
        assertEquals(3, stats.tiu.total)
        assertEquals(1, stats.tiu.correct)
        assertEquals(1, stats.tiu.wrong)
        assertEquals(1, stats.tiu.empty)
        assertEquals(100.0 / 3.0, stats.tiu.accuracyPercent, 0.001)
        assertEquals(20.0, stats.tiu.avgTimeSeconds, 0.001)

        // TKP: 5 total, score5=1, score3To4=2, score1To2=1, empty=1, avgScore=(5+4+0+3+1)/5 = 2.6, avgTime=(12+18+10+20)/4 = 15.0s
        assertEquals(5, stats.tkp.total)
        assertEquals(1, stats.tkp.score5Count)
        assertEquals(2, stats.tkp.score3To4Count)
        assertEquals(1, stats.tkp.score1To2Count)
        assertEquals(1, stats.tkp.emptyCount)
        assertEquals(2.6, stats.tkp.averageScore, 0.001)
        assertEquals(15.0, stats.tkp.avgTimeSeconds, 0.001)

        // Overall: 12 items counted, 10 timed (44 + 40 + 60 = 144s -> 14.4s/question)
        assertEquals(12, stats.totalQuestionsAttempted)
        assertEquals(4, stats.overallBinaryCorrect)
        assertEquals(2, stats.overallBinaryWrong)
        assertEquals(1, stats.overallBinaryEmpty)
        assertEquals(14.4, stats.overallAvgTimeSeconds, 0.001)

        // Session scores: C8 separates mini/partial attempts from full 110-question SKD Try Outs!
        // Neither s1 (7 items) nor s2 (4 items) is a full 110-question SKD attempt.
        assertEquals(0, stats.sessionScores.completedCount)
        assertEquals(2, stats.sessionScores.nonFullCompletedCount)
        assertEquals(0, stats.liveTestTrend.size)
        assertNull(stats.latestLiveTest)
        assertEquals(listOf("s2", "s1"), stats.completedHistory.map { it.id })
        assertEquals(listOf(false, false), stats.completedHistory.map { it.isFullSkd })

        // Weakest 3 subcategories:
        // SILOGISME: 0/10 (0%), INTEGRITAS: 0/5 (0%), PROFESIONALISME: 1/10 (10%)
        assertEquals(3, stats.weakestSubCategories.size)
        assertEquals(SubCategory.SILOGISME, stats.weakestSubCategories[0].subCategory)
        assertEquals(SubCategory.INTEGRITAS, stats.weakestSubCategories[1].subCategory)
        assertEquals(SubCategory.PROFESIONALISME, stats.weakestSubCategories[2].subCategory)
    }

    @Test
    fun fullSkdTryOutIsCountedInSessionSummaryAndTrendWhileMiniIsSeparated() {
        val config = loadConfig()
        val fullItems = buildList {
            repeat(30) { i -> add(makeItem("full", i, TestCategory.TWK, SubCategory.NASIONALISME, "a", 5, 10_000L)) }
            repeat(35) { i -> add(makeItem("full", 30 + i, TestCategory.TIU, SubCategory.BERHITUNG, "a", 5, 10_000L)) }
            repeat(45) { i -> add(makeItem("full", 65 + i, TestCategory.TKP, SubCategory.PELAYANAN_PUBLIK, "a", 5, 10_000L)) }
        }
        val miniItems = listOf(makeItem("mini", 0, TestCategory.TWK, SubCategory.NASIONALISME, "a", 5, 5_000L))
        val fullAtt = AttemptRecord(
            id = "full",
            mode = AttemptMode.LIVE_TEST,
            title = "Live Test SKD Penuh",
            startedAt = 1_000L,
            endsAtEpochMs = 6_001_000L,
            finishedAt = 2_000_000L,
            status = AttemptStatus.COMPLETED,
            profile = ThresholdProfile.OLAHRAGAWAN_BERPRESTASI,
            thresholdsJson = """{"profile":"OLAHRAGAWAN_BERPRESTASI"}""",
            scoreTwk = 150,
            scoreTiu = 175,
            scoreTkp = 225,
            total = 550,
            passed = false,
            currentPosition = 109,
        )
        val miniAtt = AttemptRecord(
            id = "mini",
            mode = AttemptMode.MINI_QUIZ,
            title = "Mini Kuis",
            startedAt = 2_500_000L,
            endsAtEpochMs = null,
            finishedAt = 2_600_000L,
            status = AttemptStatus.COMPLETED,
            profile = ThresholdProfile.UMUM,
            thresholdsJson = """{"profile":"UMUM","minTwk":65,"minTiu":80,"minTkp":166}""",
            scoreTwk = 5,
            scoreTiu = 0,
            scoreTkp = 0,
            total = 5,
            passed = false,
            currentPosition = 0,
        )
        val stats = StatsAggregator.computeFromRawRecords(listOf(fullAtt, miniAtt), fullItems + miniItems, config)
        assertEquals(1, stats.sessionScores.completedCount)
        assertEquals(1, stats.sessionScores.nonFullCompletedCount)
        assertEquals(550, stats.sessionScores.bestTotal)
        assertEquals(550.0, stats.sessionScores.avgTotal, 0.001)
        assertEquals(1, stats.liveTestTrend.size)
        assertNull(stats.liveTestTrend.first().thresholdTotalLine)
        assertEquals("full", stats.latestLiveTest?.id)
    }

    @Test
    fun backfillMetadataParserExtractsCategorySubCategoryAndMaxScore() {
        val sample = ResolvedQuestion(
            questionId = "q-1",
            kind = QuestionKind.STATIC,
            category = TestCategory.TKP,
            subCategory = SubCategory.ADAPTASI_TIK,
            difficulty = 2,
            stem = "Contoh",
            options = listOf(
                ResolvedOption("a", "A", 5),
                ResolvedOption("b", "B", 4),
                ResolvedOption("c", "C", 3),
                ResolvedOption("d", "D", 2),
                ResolvedOption("e", "E", 1),
            ),
            explanation = "Penjelasan",
        )
        val encoded = json.encodeToString(ResolvedQuestion.serializer(), sample)
        val parsed = StatsAggregator.extractItemMetadataFromResolvedJson(encoded)
        assertEquals(ItemMetadataBackfill("TKP", "ADAPTASI_TIK", 5), parsed)
        assertNull(StatsAggregator.extractItemMetadataFromResolvedJson("{not-valid-json"))
    }
}
