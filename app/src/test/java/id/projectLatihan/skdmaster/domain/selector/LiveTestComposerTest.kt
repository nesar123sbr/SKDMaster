package id.projectLatihan.skdmaster.domain.selector

import id.projectLatihan.skdmaster.core.SeededRandomProvider
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.domain.engine.BahasaIndonesiaData
import id.projectLatihan.skdmaster.domain.engine.DefaultQuestionResolutionService
import id.projectLatihan.skdmaster.domain.engine.InMemoryFactDataProvider
import id.projectLatihan.skdmaster.domain.engine.LogicPoolsData
import id.projectLatihan.skdmaster.domain.engine.MapPoolProvider
import id.projectLatihan.skdmaster.domain.engine.StaticQuestionResolver
import id.projectLatihan.skdmaster.domain.engine.TwkFactTableData
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralAnalogyGenerator
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralMatrixGenerator
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralSerialGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.AnalyticalGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.ArithmeticGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.BahasaIndonesiaGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.GeneratorRegistry
import id.projectLatihan.skdmaster.domain.engine.generator.InductiveGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.NumberSeriesGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.QuantCompareGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.ResolveContext
import id.projectLatihan.skdmaster.domain.engine.generator.SyllogismGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.TwkFactGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.WordProblemGenerator
import id.projectLatihan.skdmaster.domain.engine.template.TemplateEngine
import id.projectLatihan.skdmaster.domain.model.PackFileJson
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LiveTestComposerTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val rngProvider = SeededRandomProvider()

    private fun assetFile(relPath: String): File {
        val candidates = listOf(
            File("src/main/assets/$relPath"),
            File("app/src/main/assets/$relPath"),
        )
        return candidates.first { it.exists() }
    }

    private fun loadConfig(): SkdConfig =
        json.decodeFromString(SkdConfig.serializer(), assetFile("config/skd_config.json").readText())

    private fun loadAllBundledQuestions(): List<StoredQuestion> {
        val dir = assetFile("packs")
        val out = mutableListOf<StoredQuestion>()
        for (f in dir.listFiles { it.extension == "json" }.orEmpty().sortedBy { it.name }) {
            val pack = json.decodeFromString(PackFileJson.serializer(), f.readText())
            for (q in pack.questions) {
                val sub = SubCategory.fromCodeOrNull(q.subCategory) ?: continue
                out.add(
                    StoredQuestion(
                        id = q.id,
                        packId = pack.packId,
                        kind = QuestionKind.valueOf(q.kind),
                        category = TestCategory.valueOf(q.category),
                        subCategory = sub,
                        tags = q.tags,
                        difficulty = q.difficulty,
                        payloadJson = json.encodeToString(RawQuestionJson.serializer(), q),
                        contentHash = "h",
                        reviewed = q.reviewed,
                        active = true,
                        reportedWrong = false,
                    ),
                )
            }
        }
        return out
    }

    private fun buildResolutionService(): DefaultQuestionResolutionService {
        val pools = MapPoolProvider(
            json.decodeFromString(
                MapSerializer(String.serializer(), ListSerializer(String.serializer())),
                assetFile("pools/pools.json").readText(),
            ),
        )
        val facts = InMemoryFactDataProvider(
            logicPools = json.decodeFromString(LogicPoolsData.serializer(), assetFile("facts/logic_pools.json").readText()),
            twkFacts = json.decodeFromString(TwkFactTableData.serializer(), assetFile("facts/twk_facts.json").readText()),
            bahasaIndonesia = json.decodeFromString(BahasaIndonesiaData.serializer(), assetFile("facts/bahasa_indonesia.json").readText()),
        )
        return DefaultQuestionResolutionService(
            json = json,
            staticResolver = StaticQuestionResolver(rngProvider),
            templateEngine = TemplateEngine(rngProvider, pools),
            generatorRegistry = GeneratorRegistry(
                listOf(
                    ArithmeticGenerator(rngProvider),
                    NumberSeriesGenerator(rngProvider),
                    QuantCompareGenerator(rngProvider),
                    WordProblemGenerator(rngProvider, pools),
                    SyllogismGenerator(rngProvider, facts),
                    AnalyticalGenerator(rngProvider, pools, facts),
                    InductiveGenerator(rngProvider, facts),
                    TwkFactGenerator(rngProvider, facts),
                    BahasaIndonesiaGenerator(rngProvider, facts),
                    FiguralSerialGenerator(rngProvider, json),
                    FiguralAnalogyGenerator(rngProvider, json),
                    FiguralMatrixGenerator(rngProvider, json),
                ),
            ),
        )
    }

    @Test
    fun fullLiveTestComposesExact30Twk35Tiu45TkpWithoutDuplicates() {
        val config = loadConfig()
        val questions = loadAllBundledQuestions()
        val resolver = buildResolutionService()

        val result = LiveTestComposer.compose(
            config = config,
            scope = LiveTestScope.FULL_SKD,
            eligibleQuestions = questions,
            statsById = emptyMap(),
            nowEpochMs = 1_000_000L,
            attemptId = "lt-full-1",
            useVisualImpairmentDuration = false,
            allowMiniProportional = false,
            rng = rngProvider.create(12345L),
            resolve = { q, seed -> resolver.resolve(q, seed, ResolveContext(isLiveTest = true)) },
        )

        assertTrue("Expected full Live Test to succeed, got $result", result is LiveTestCompositionResult.Ready)
        val ready = result as LiveTestCompositionResult.Ready
        assertFalse(ready.isMiniProportional)
        assertEquals(110, ready.items.size)
        assertEquals(100, ready.durationMinutes)

        assertEquals(30, ready.items.count { it.resolved.category == TestCategory.TWK })
        assertEquals(35, ready.items.count { it.resolved.category == TestCategory.TIU })
        assertEquals(45, ready.items.count { it.resolved.category == TestCategory.TKP })

        // Verify order TWK (0..29) -> TIU (30..64) -> TKP (65..109)
        assertTrue(ready.items.subList(0, 30).all { it.resolved.category == TestCategory.TWK })
        assertTrue(ready.items.subList(30, 65).all { it.resolved.category == TestCategory.TIU })
        assertTrue(ready.items.subList(65, 110).all { it.resolved.category == TestCategory.TKP })

        // Zero duplicate question IDs AND zero duplicate rendered content
        assertEquals(110, ready.items.map { it.questionId }.toSet().size)
        assertEquals(110, ready.items.map { it.resolved.renderedDedupKey() }.toSet().size)

        // Unverified TWK fact must NEVER appear in Live Test
        assertTrue(
            ready.items.none { item ->
                item.resolved.stem.contains("Kesederhanaan") ||
                    item.resolved.options.any { it.text.contains("Kesederhanaan") }
            },
        )
    }

    @Test
    fun bankShortageNeverSilentlyDuplicatesAndOffersProportionalMiniSimulation() {
        val config = loadConfig()
        val allQuestions = loadAllBundledQuestions()
        val resolver = buildResolutionService()

        // Trim TKP down to exactly 18 questions (just like Spec Section 7 example: "Soal TKP baru 18 dari 45")
        val trimmedPool = allQuestions.filter { it.category != TestCategory.TKP } +
            allQuestions.filter { it.category == TestCategory.TKP }.take(18)

        val blocked = LiveTestComposer.compose(
            config = config,
            scope = LiveTestScope.FULL_SKD,
            eligibleQuestions = trimmedPool,
            statsById = emptyMap(),
            nowEpochMs = 1_000_000L,
            attemptId = "lt-short-1",
            useVisualImpairmentDuration = false,
            allowMiniProportional = false,
            rng = rngProvider.create(99L),
            resolve = { q, seed -> resolver.resolve(q, seed, ResolveContext(isLiveTest = true)) },
        )

        assertTrue(blocked is LiveTestCompositionResult.Shortage)
        val avail = (blocked as LiveTestCompositionResult.Shortage).availability
        assertEquals(1, avail.shortages.size)
        assertEquals(TestCategory.TKP, avail.shortages.first().category)
        assertEquals(18, avail.shortages.first().available)
        assertEquals(45, avail.shortages.first().required)
        // 18/45 = 0.4 -> TWK=12, TIU=14, TKP=18 -> total 44 questions, 40 minutes
        assertEquals(44, avail.miniQuestionCount)
        assertEquals(40, avail.miniDurationMinutes)

        val mini = LiveTestComposer.compose(
            config = config,
            scope = LiveTestScope.FULL_SKD,
            eligibleQuestions = trimmedPool,
            statsById = emptyMap(),
            nowEpochMs = 1_000_000L,
            attemptId = "lt-mini-1",
            useVisualImpairmentDuration = false,
            allowMiniProportional = true,
            rng = rngProvider.create(99L),
            resolve = { q, seed -> resolver.resolve(q, seed, ResolveContext(isLiveTest = true)) },
        )
        assertTrue(mini is LiveTestCompositionResult.Ready)
        val miniReady = mini as LiveTestCompositionResult.Ready
        assertTrue(miniReady.isMiniProportional)
        assertEquals(44, miniReady.items.size)
        assertEquals(44, miniReady.items.map { it.questionId }.toSet().size)
        assertEquals(12, miniReady.items.count { it.resolved.category == TestCategory.TWK })
        assertEquals(14, miniReady.items.count { it.resolved.category == TestCategory.TIU })
        assertEquals(18, miniReady.items.count { it.resolved.category == TestCategory.TKP })
    }

    @Test
    fun blockedVariationFingerprintSkipsOnlyThatVariationAndKeepsGeneratorActive() {
        val config = loadConfig()
        val questions = loadAllBundledQuestions()
        val resolver = buildResolutionService()

        val first = LiveTestComposer.compose(
            config = config,
            scope = LiveTestScope.TIU_ONLY,
            eligibleQuestions = questions,
            statsById = emptyMap(),
            nowEpochMs = 2_000_000L,
            attemptId = "lt-var-block",
            useVisualImpairmentDuration = false,
            allowMiniProportional = false,
            rng = rngProvider.create(777L),
            resolve = { q, seed -> resolver.resolve(q, seed, ResolveContext(isLiveTest = true)) },
        ) as LiveTestCompositionResult.Ready

        val genItem = first.items.first { it.resolved.kind == QuestionKind.GENERATOR }
        val blockedFp = genItem.resolved.variationFingerprint()

        val second = LiveTestComposer.compose(
            config = config,
            scope = LiveTestScope.TIU_ONLY,
            eligibleQuestions = questions,
            statsById = emptyMap(),
            nowEpochMs = 2_000_000L,
            attemptId = "lt-var-block",
            useVisualImpairmentDuration = false,
            allowMiniProportional = false,
            rng = rngProvider.create(777L),
            blockedVariationFingerprints = setOf(blockedFp),
            resolve = { q, seed -> resolver.resolve(q, seed, ResolveContext(isLiveTest = true)) },
        ) as LiveTestCompositionResult.Ready

        assertEquals(35, second.items.size)
        // Blocked variation fingerprint must not appear
        assertTrue(second.items.none { it.resolved.variationFingerprint() == blockedFp })
        // Generator question ID itself stays active and produced a different valid variation!
        val replacement = second.items.firstOrNull { it.questionId == genItem.questionId }
        assertTrue("Expected generator ${genItem.questionId} to remain active", replacement != null)
        assertTrue(replacement!!.resolved.variationFingerprint() != blockedFp)
    }
}
