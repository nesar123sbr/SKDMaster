package id.projectLatihan.skdmaster.domain.engine

import id.projectLatihan.skdmaster.core.SeededRandomProvider
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralSerialGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.AnalyticalGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.ArithmeticGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.GeneratorRegistry
import id.projectLatihan.skdmaster.domain.engine.generator.InductiveGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.NumberSeriesGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.QuantCompareGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.SyllogismGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.WordProblemGenerator
import id.projectLatihan.skdmaster.domain.engine.template.TemplateEngine
import id.projectLatihan.skdmaster.domain.model.PackFileJson
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.selector.QuestionSourceFilter
import id.projectLatihan.skdmaster.domain.selector.QuestionStatSnapshot
import id.projectLatihan.skdmaster.domain.selector.SeenVariationInfo
import id.projectLatihan.skdmaster.domain.selector.SelectionCriteria
import id.projectLatihan.skdmaster.domain.selector.VariationMemoryResolver
import id.projectLatihan.skdmaster.domain.selector.WeightedQuestionSelector
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EngineV2DiversityAndMemoryTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val rngProvider = SeededRandomProvider()

    private fun assetFile(rel: String): File {
        val candidates = listOf(File("src/main/assets/$rel"), File("app/src/main/assets/$rel"))
        return candidates.first { it.exists() }
    }

    private fun loadPoolsMap(): Map<String, List<String>> = json.decodeFromString(
        MapSerializer(String.serializer(), ListSerializer(String.serializer())),
        assetFile("pools/pools.json").readText(),
    )

    private fun loadFacts(): FactDataProvider = InMemoryFactDataProvider(
        logicPools = json.decodeFromString(LogicPoolsData.serializer(), assetFile("facts/logic_pools.json").readText()),
        twkFacts = json.decodeFromString(TwkFactTableData.serializer(), assetFile("facts/twk_facts.json").readText()),
        bahasaIndonesia = json.decodeFromString(BahasaIndonesiaData.serializer(), assetFile("facts/bahasa_indonesia.json").readText()),
    )

    /**
     * Strips person names / pool words so uniqueness measures genuine NUMERICAL variation
     * (never inflated by name swaps).
     */
    private fun numericalSignature(stem: String, bestAnswer: String, names: List<String>): String {
        var normalized = stem
        for (name in names.sortedByDescending { it.length }) {
            normalized = normalized.replace(name, "<N>")
        }
        return "$normalized||$bestAnswer"
    }

    @Test
    fun everyNumericTemplateAndGeneratorProducesAtLeast50UniqueNumericalVariationsIn500Seeds() {
        val poolsMap = loadPoolsMap()
        val pools = MapPoolProvider(poolsMap)
        val namesAndWords = poolsMap["names"].orEmpty() + poolsMap["items"].orEmpty() + poolsMap["tasks"].orEmpty()
        val templateEngine = TemplateEngine(rngProvider, pools)
        val registry = GeneratorRegistry(
            listOf(
                ArithmeticGenerator(rngProvider),
                NumberSeriesGenerator(rngProvider),
                QuantCompareGenerator(rngProvider),
                WordProblemGenerator(rngProvider, pools),
            ),
        )

        val pack = json.decodeFromString(
            PackFileJson.serializer(),
            assetFile("packs/pack_dinamis_numerik_2026.json").readText(),
        )

        for (raw in pack.questions) {
            val uniqueNumeric = HashSet<String>()
            for (i in 0 until 500) {
                val seed = StableSeed.questionSeed(raw.id, "div-500", i)
                val resolved = when (raw.kind) {
                    "TEMPLATE" -> templateEngine.resolve(raw, seed)
                    "GENERATOR" -> registry.get(raw.generator.orEmpty())?.generate(raw, seed)
                    else -> null
                }
                assertNotNull("Failed to resolve ${raw.id} at seed #$i", resolved)
                val q = resolved!!
                val best = q.options.single { it.score == 5 }.text
                uniqueNumeric.add(numericalSignature(q.stem, best, namesAndWords))
            }
            assertTrue(
                "Expected >= 50 unique numerical variations for ${raw.id} in 500 seeds, got ${uniqueNumeric.size}",
                uniqueNumeric.size >= 50,
            )
        }
    }

    @Test
    fun quantCompareXLessThanZeroAndQuadraticAreNotPredictableByPattern() {
        val gen = QuantCompareGenerator(rngProvider)
        val xLtZeroAnswers = mutableSetOf<String>()
        val quadraticAnswers = mutableSetOf<String>()

        for (diff in listOf(2, 3)) {
            val raw = RawQuestionJson(
                id = "qc-d$diff",
                kind = "GENERATOR",
                category = "TIU",
                subCategory = "PERBANDINGAN_KUANTITATIF",
                difficulty = diff,
                generator = "numeric.quant_compare",
            )
            for (i in 0 until 600) {
                val q = gen.generate(raw, StableSeed.questionSeed(raw.id, "qc-check", i))
                assertNotNull(q)
                val bestId = q!!.options.single { it.score == 5 }.id
                if (q.stem.contains("x < 0")) xLtZeroAnswers.add(bestId)
                if (q.stem.contains("x²")) quadraticAnswers.add(bestId)
            }
        }

        // x < 0 must NOT always be "gt" (P > Q)! Must include gt, lt, eq, and nd!
        assertTrue("Expected x < 0 to vary beyond P>Q, got $xLtZeroAnswers", xLtZeroAnswers.containsAll(setOf("gt", "lt", "eq", "nd")))
        // x² vs kx must NOT always be "nd"! Must include gt, lt, eq, and nd!
        assertTrue("Expected quadratic to vary beyond indeterminate, got $quadraticAnswers", quadraticAnswers.containsAll(setOf("gt", "lt", "eq", "nd")))
    }

    @Test
    fun difficultyLevelControlsRealComplexityAcrossGenerators() {
        val facts = loadFacts()
        val pools = MapPoolProvider(loadPoolsMap())

        // 1. Syllogism: diff 1 uses direct figure-1 moods (Barbara/Celarent/Darii/Ferio, balanced universal & particular
        //    to defeat Tebak Curang), diff 3 includes figure-2 contraposition / SOME_NOT moods (Camestres/Baroco).
        val sylGen = SyllogismGenerator(rngProvider, facts)
        val syl1 = (0 until 40).mapNotNull {
            sylGen.generate(RawQuestionJson("s1", "GENERATOR", "TIU", "SILOGISME", difficulty = 1, generator = "logic.syllogism"), it.toLong())
        }
        val syl3 = (0 until 40).mapNotNull {
            sylGen.generate(RawQuestionJson("s3", "GENERATOR", "TIU", "SILOGISME", difficulty = 3, generator = "logic.syllogism"), it.toLong())
        }
        assertTrue(syl1.all { !it.explanation.contains("pasti bukan") }) // No Baroco figure-2 in diff 1
        assertTrue(syl3.any { it.stem.contains("bukan") && it.explanation.contains("pasti bukan") }) // Baroco present in diff 3
        assertTrue(syl3.any { it.stem.contains("Beberapa") })

        // 2. Analytical: random constraint assembly works reliably across 300 seeds and diff 3 avoids direct AtPosition anchors
        val anaGen = AnalyticalGenerator(rngProvider, pools, facts)
        val ana3Stems = (0 until 300).map { i ->
            val q = anaGen.generate(RawQuestionJson("a3", "GENERATOR", "TIU", "ANALITIS", difficulty = 3, generator = "logic.analytical"), i.toLong() + 10L)
            assertNotNull("Analytical diff=3 failed at #$i", q)
            q!!.stem
        }
        assertTrue("Expected varied analytical puzzles", ana3Stems.toSet().size >= 150)

        // 3. Figural Serial: diff 3 generates dual-element figures while diff 1 generates single-element figures
        val figGen = FiguralSerialGenerator(rngProvider, json)
        val fig1 = (0 until 30).mapNotNull {
            figGen.generate(RawQuestionJson("f1", "GENERATOR", "TIU", "FIGURAL_SERIAL", difficulty = 1, generator = "figural.serial"), it.toLong())
        }
        val fig3 = (0 until 30).mapNotNull {
            figGen.generate(RawQuestionJson("f3", "GENERATOR", "TIU", "FIGURAL_SERIAL", difficulty = 3, generator = "figural.serial"), it.toLong())
        }
        assertTrue(fig1.none { it.explanation.contains("kecil bergerak") })
        assertTrue(fig3.any { it.explanation.contains("kecil bergerak") })

        // 4. Inductive diff 3 includes quadratic tables
        val indGen = InductiveGenerator(rngProvider, facts)
        val ind3 = (0 until 60).mapNotNull {
            indGen.generate(RawQuestionJson("i3", "GENERATOR", "TIU", "INDUKTIF", difficulty = 3, generator = "logic.inductive"), it.toLong())
        }
        assertTrue(ind3.any { it.explanation.contains("kuadratik") })
    }

    @Test
    fun staticDeckOfCardsDoesNotRepeatUntilExhaustedAndExemptsSpecialModes() {
        val statics = (1..6).map { i ->
            StoredQuestion(
                id = "st-$i",
                packId = "p1",
                kind = QuestionKind.STATIC,
                category = TestCategory.TWK,
                subCategory = SubCategory.NASIONALISME,
                tags = emptyList(),
                difficulty = 2,
                payloadJson = "{}",
                contentHash = "h$i",
                reviewed = true,
                active = true,
                reportedWrong = false,
            )
        }
        val alreadySeenInDeck = setOf("st-1", "st-2", "st-3")

        // Deck active: MUST draw strictly from unseen deck cards {st-4, st-5, st-6} first!
        val deckDraw = WeightedQuestionSelector.selectOrdered(
            candidates = statics,
            statsById = emptyMap(),
            bookmarkedIds = emptySet(),
            criteria = SelectionCriteria(source = QuestionSourceFilter.ALL, applyStaticDeck = true),
            nowEpochMs = 10_000L,
            maxCount = 3,
            rng = rngProvider.create(42L),
            deckSeenStaticIds = alreadySeenInDeck,
        )
        assertEquals(setOf("st-4", "st-5", "st-6"), deckDraw.map { it.id }.toSet())

        // Deck EXEMPT for BOOKMARKED filter!
        val bookmarkedDraw = WeightedQuestionSelector.selectOrdered(
            candidates = statics,
            statsById = emptyMap(),
            bookmarkedIds = setOf("st-1", "st-2"),
            criteria = SelectionCriteria(source = QuestionSourceFilter.BOOKMARKED, applyStaticDeck = true),
            nowEpochMs = 10_000L,
            maxCount = 2,
            rng = rngProvider.create(42L),
            deckSeenStaticIds = alreadySeenInDeck,
        )
        assertEquals(setOf("st-1", "st-2"), bookmarkedDraw.map { it.id }.toSet())

        // Deck EXEMPT for WRONG_BEFORE filter!
        val wrongStats = mapOf(
            "st-1" to QuestionStatSnapshot("st-1", 1, 0, 1_000L, lastWasWrong = true, reviewStage = 0),
            "st-2" to QuestionStatSnapshot("st-2", 1, 0, 1_000L, lastWasWrong = true, reviewStage = 0),
        )
        val wrongDraw = WeightedQuestionSelector.selectOrdered(
            candidates = statics,
            statsById = wrongStats,
            bookmarkedIds = emptySet(),
            criteria = SelectionCriteria(source = QuestionSourceFilter.WRONG_BEFORE, applyStaticDeck = true),
            nowEpochMs = 10_000L,
            maxCount = 2,
            rng = rngProvider.create(42L),
            deckSeenStaticIds = alreadySeenInDeck,
        )
        assertEquals(setOf("st-1", "st-2"), wrongDraw.map { it.id }.toSet())
    }

    @Test
    fun variationMemoryAvoidsSeenVariationsAndRefusesSilentRecycling() {
        val candidate = StoredQuestion(
            id = "gen-x",
            packId = "p1",
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TIU,
            subCategory = SubCategory.BERHITUNG,
            tags = emptyList(),
            difficulty = 2,
            payloadJson = "{}",
            contentHash = "h",
            reviewed = true,
            active = true,
            reportedWrong = false,
        )
        fun fakeVar(variantIdx: Int) = ResolvedQuestion(
            questionId = "gen-x",
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TIU,
            subCategory = SubCategory.BERHITUNG,
            difficulty = 2,
            stem = "Hitung variasi #$variantIdx",
            options = listOf(ResolvedOption("a", "$variantIdx", 5), ResolvedOption("b", "${variantIdx + 1}", 0)),
            explanation = "E",
        )
        val vars = listOf(fakeVar(0), fakeVar(1), fakeVar(2))
        val fp0 = vars[0].variationFingerprint()
        val fp1 = vars[1].variationFingerprint()
        val fp2 = vars[2].variationFingerprint()

        // Case A: fp0 & fp1 already seen, fp2 fresh -> MUST pick fp2!
        val partialSeen = mapOf(
            fp0 to SeenVariationInfo(fp0, lastSessionSeq = 18, lastSeenAt = 1800L),
            fp1 to SeenVariationInfo(fp1, lastSessionSeq = 15, lastSeenAt = 1500L),
        )
        val pickedFresh = VariationMemoryResolver.resolveWithMemory(
            candidate = candidate,
            attemptId = "a-20",
            position = 0,
            seenRendered = emptySet(),
            blockedVariationFingerprints = emptySet(),
            seenVariations = partialSeen,
            currentSessionSeq = 20,
            resolve = { _, seed -> vars[(seed.toULong() % 3UL).toInt()] },
        )
        assertNotNull(pickedFresh)
        assertEquals(fp2, pickedFresh!!.second.variationFingerprint())

        // Case B (V4 Section 7): ALL 3 seen -> MUST return null (honest exhaustion), NEVER silently recycle!
        val allRecent = mapOf(
            fp0 to SeenVariationInfo(fp0, lastSessionSeq = 18, lastSeenAt = 1800L),
            fp1 to SeenVariationInfo(fp1, lastSessionSeq = 12, lastSeenAt = 1200L),
            fp2 to SeenVariationInfo(fp2, lastSessionSeq = 16, lastSeenAt = 1600L),
        )
        val pickedExhausted = VariationMemoryResolver.resolveWithMemory(
            candidate = candidate,
            attemptId = "a-20",
            position = 0,
            seenRendered = emptySet(),
            blockedVariationFingerprints = emptySet(),
            seenVariations = allRecent,
            currentSessionSeq = 20,
            resolve = { _, seed -> vars[(seed.toULong() % 3UL).toInt()] },
        )
        assertTrue("Expected null on exhausted variation pool (no silent recycling)", pickedExhausted == null)

        // Explicit repeat (allowRepeat = true) still works when user taps "Kerjakan soal yang sama lagi"
        val explicitRepeat = VariationMemoryResolver.resolveWithMemory(
            candidate = candidate,
            attemptId = "a-20",
            position = 0,
            seenRendered = emptySet(),
            blockedVariationFingerprints = emptySet(),
            seenVariations = allRecent,
            currentSessionSeq = 20,
            allowRepeat = true,
            resolve = { _, seed -> vars[(seed.toULong() % 3UL).toInt()] },
        )
        assertNotNull(explicitRepeat)
    }

    @Test
    fun spacedRepetitionResurfacesWrongQuestionsAt1_3_7DaysWithFreshGeneratorNumbers() {
        val dayMs = WeightedQuestionSelector.DAY_MS
        val t0 = 1_000_000_000L

        // Wrong answer -> stage 0 (due in 1 day)
        val stageAfterWrong = WeightedQuestionSelector.nextReviewStage(-1, isBest = false)
        assertEquals(0, stageAfterWrong)
        val statDay0 = QuestionStatSnapshot("q-gen", 1, 0, t0, lastWasWrong = true, reviewStage = stageAfterWrong)
        assertFalse(WeightedQuestionSelector.isDueForSpacedReview(statDay0, t0 + dayMs / 2))
        assertTrue(WeightedQuestionSelector.isDueForSpacedReview(statDay0, t0 + dayMs))

        // Correct at Day 1 -> stage 1 (due in 3 days)
        val stageAfterDay1 = WeightedQuestionSelector.nextReviewStage(stageAfterWrong, isBest = true)
        assertEquals(1, stageAfterDay1)
        val statDay1 = QuestionStatSnapshot("q-gen", 2, 1, t0 + dayMs, lastWasWrong = false, reviewStage = stageAfterDay1)
        assertFalse(WeightedQuestionSelector.isDueForSpacedReview(statDay1, t0 + 3 * dayMs)) // only 2 days elapsed
        assertTrue(WeightedQuestionSelector.isDueForSpacedReview(statDay1, t0 + 4 * dayMs)) // 3 days elapsed!

        // Correct at Day 4 -> stage 2 (due in 7 days)
        val stageAfterDay4 = WeightedQuestionSelector.nextReviewStage(stageAfterDay1, isBest = true)
        assertEquals(2, stageAfterDay4)
        val statDay4 = QuestionStatSnapshot("q-gen", 3, 2, t0 + 4 * dayMs, lastWasWrong = false, reviewStage = stageAfterDay4)
        assertFalse(WeightedQuestionSelector.isDueForSpacedReview(statDay4, t0 + 10 * dayMs)) // 6 days elapsed
        assertTrue(WeightedQuestionSelector.isDueForSpacedReview(statDay4, t0 + 11 * dayMs)) // 7 days elapsed!

        // Correct at Day 11 -> stage 3 (graduated, no longer due)
        val stageGraduated = WeightedQuestionSelector.nextReviewStage(stageAfterDay4, isBest = true)
        assertEquals(3, stageGraduated)
        val statDone = QuestionStatSnapshot("q-gen", 4, 3, t0 + 11 * dayMs, lastWasWrong = false, reviewStage = stageGraduated)
        assertFalse(WeightedQuestionSelector.isDueForSpacedReview(statDone, t0 + 30 * dayMs))

        // Verify generator question produces fresh numbers across Day 0 vs Day 1 vs Day 4 sessions
        val gen = ArithmeticGenerator(rngProvider)
        val raw = RawQuestionJson("tiu-hit-gen-02", "GENERATOR", "TIU", "BERHITUNG", difficulty = 2, generator = "numeric.arithmetic")
        val qDay0 = gen.generate(raw, StableSeed.questionSeed(raw.id, "practice-day0", 0))!!
        val qDay1 = gen.generate(raw, StableSeed.questionSeed(raw.id, "practice-day1", 0))!!
        val qDay4 = gen.generate(raw, StableSeed.questionSeed(raw.id, "practice-day4", 0))!!
        assertTrue(setOf(qDay0.stem, qDay1.stem, qDay4.stem).size >= 2)
    }
}
