package id.projectLatihan.skdmaster.domain.engine

import id.projectLatihan.skdmaster.core.SeededRandomProvider
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.engine.generator.AnalyticalGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.BahasaIndonesiaGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.InductiveGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.ResolveContext
import id.projectLatihan.skdmaster.domain.engine.generator.SyllogismGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.TwkFactGenerator
import id.projectLatihan.skdmaster.domain.engine.verify.AnalyticalConstraint
import id.projectLatihan.skdmaster.domain.engine.verify.AnalyticalVerifier
import id.projectLatihan.skdmaster.domain.engine.verify.CategoricalStmt
import id.projectLatihan.skdmaster.domain.engine.verify.Quantifier
import id.projectLatihan.skdmaster.domain.engine.verify.SyllogismVerifier
import id.projectLatihan.skdmaster.domain.model.PackFileJson
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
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

class LogicAndTextFuzzTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val randomProvider = SeededRandomProvider()

    private fun assetFile(relPath: String): File {
        val candidates = listOf(
            File("src/main/assets/$relPath"),
            File("app/src/main/assets/$relPath"),
        )
        return candidates.first { it.exists() }
    }

    private fun loadPools(): PoolProvider {
        val map = json.decodeFromString(
            MapSerializer(String.serializer(), ListSerializer(String.serializer())),
            assetFile("pools/pools.json").readText(),
        )
        return MapPoolProvider(map)
    }

    private fun loadFacts(): FactDataProvider {
        val logic = json.decodeFromString(LogicPoolsData.serializer(), assetFile("facts/logic_pools.json").readText())
        val twk = json.decodeFromString(TwkFactTableData.serializer(), assetFile("facts/twk_facts.json").readText())
        val bi = json.decodeFromString(BahasaIndonesiaData.serializer(), assetFile("facts/bahasa_indonesia.json").readText())
        return InMemoryFactDataProvider(logic, twk, bi)
    }

    @Test
    fun syllogismVerifierRejectsExistentialImportFallacy() {
        // Barbara premises: ALL(A,B) & ALL(B,C)
        val premises = listOf(
            CategoricalStmt(Quantifier.ALL, 0, 1),
            CategoricalStmt(Quantifier.ALL, 1, 2),
        )
        // Valid without existential import: ALL(A,C)
        val validConc = CategoricalStmt(Quantifier.ALL, 0, 2)
        assertTrue(SyllogismVerifier.entailsWithoutExistentialImport(premises, validConc))
        assertFalse(SyllogismVerifier.dependsOnNonEmptySetAssumption(premises, validConc))

        // Invalid without existential import: SOME(A,C) fails when A is empty!
        val existentialConc = CategoricalStmt(Quantifier.SOME, 0, 2)
        assertFalse(SyllogismVerifier.entailsWithoutExistentialImport(premises, existentialConc))
        assertTrue(SyllogismVerifier.dependsOnNonEmptySetAssumption(premises, existentialConc))
    }

    @Test
    fun analyticalVerifierRejectsAmbiguousPuzzle() {
        // Only one constraint: entity 0 is at pos 0 -> pos 2 can be 1, 2, 3, or 4 (ambiguous!)
        val constraints = listOf(AnalyticalConstraint.AtPosition(0, 0))
        assertFalse(
            AnalyticalVerifier.verifyPositionQuestion(
                entityCount = 4,
                constraints = constraints,
                targetPosition = 2,
                candidateEntities = listOf(0, 1, 2, 3),
                expectedEntity = 2,
            ),
        )
    }

    @Test
    fun fuzz1000SeedsAllLogicAndTextGenerators() {
        val pools = loadPools()
        val facts = loadFacts()
        val sylGen = SyllogismGenerator(randomProvider, facts)
        val anaGen = AnalyticalGenerator(randomProvider, pools, facts)
        val indGen = InductiveGenerator(randomProvider, facts)
        val twkGen = TwkFactGenerator(randomProvider, facts)
        val biGen = BahasaIndonesiaGenerator(randomProvider, facts)

        val specs = listOf(
            sylGen to RawQuestionJson("fuzz-sil", "GENERATOR", "TIU", "SILOGISME", generator = "logic.syllogism"),
            anaGen to RawQuestionJson("fuzz-ana", "GENERATOR", "TIU", "ANALITIS", generator = "logic.analytical"),
            indGen to RawQuestionJson("fuzz-ind", "GENERATOR", "TIU", "INDUKTIF", generator = "logic.inductive"),
            twkGen to RawQuestionJson("fuzz-twk-nas", "GENERATOR", "TWK", "NASIONALISME", generator = "twk.fact_table"),
            twkGen to RawQuestionJson("fuzz-twk-int", "GENERATOR", "TWK", "INTEGRITAS", generator = "twk.fact_table"),
            twkGen to RawQuestionJson("fuzz-twk-bn", "GENERATOR", "TWK", "BELA_NEGARA", generator = "twk.fact_table"),
            twkGen to RawQuestionJson("fuzz-twk-ek", "GENERATOR", "TWK", "EMPAT_KONSENSUS", generator = "twk.fact_table"),
            biGen to RawQuestionJson("fuzz-twk-bi", "GENERATOR", "TWK", "BAHASA_INDONESIA", generator = "twk.bahasa_indonesia"),
        )

        for ((gen, raw) in specs) {
            val stems = HashSet<String>()
            for (i in 0 until 1_000) {
                val seed = StableSeed.questionSeed(raw.id, "fuzz-5", i)
                val q = gen.generate(raw, seed, ResolveContext(isLiveTest = true))
                assertNotNull("Generator ${gen.name} (${raw.subCategory}) failed at seed #$i", q)
                val resolved = q!!
                assertEquals(5, resolved.options.size)
                assertEquals(5, resolved.options.map { it.text }.toSet().size)
                assertEquals(1, resolved.options.count { it.score == 5 })
                assertEquals(4, resolved.options.count { it.score == 0 })
                assertTrue(resolved.explanation.isNotBlank())
                stems.add(resolved.stem)
            }
            assertTrue("Expected variety for ${gen.name}/${raw.subCategory}", stems.size >= 5)
            // Determinism check
            val detSeed = StableSeed.questionSeed(raw.id, "det-5", 19)
            assertEquals(gen.generate(raw, detSeed), gen.generate(raw, detSeed))
        }
    }

    @Test
    fun twkFactGeneratorExcludesUnverifiedFactsInLiveTest() {
        val facts = loadFacts()
        val twkGen = TwkFactGenerator(randomProvider, facts)
        val raw = RawQuestionJson("live-int", "GENERATOR", "TWK", "INTEGRITAS", generator = "twk.fact_table")

        var sawUnverifiedInPractice = false
        for (i in 0 until 500) {
            val seed = StableSeed.questionSeed(raw.id, "verify-flag", i)
            val liveQ = twkGen.generate(raw, seed, ResolveContext(isLiveTest = true))!!
            assertFalse(
                "Unverified fact 'Kesederhanaan' leaked into Live Test!",
                liveQ.stem.contains("Kesederhanaan") || liveQ.options.any { it.text.contains("Kesederhanaan") },
            )
            val practiceQ = twkGen.generate(raw, seed, ResolveContext(isLiveTest = false))!!
            if (practiceQ.stem.contains("Kesederhanaan") || practiceQ.options.any { it.text.contains("Kesederhanaan") }) {
                sawUnverifiedInPractice = true
            }
        }
        assertTrue("Expected unverified fact to appear occasionally outside Live Test", sawUnverifiedInPractice)
    }

    @Test
    fun tkpSlotsAndStemVariantsPreserveScoreDistributionAndVaryStem() {
        val pack = json.decodeFromString(
            PackFileJson.serializer(),
            assetFile("packs/pack_dinamis_logika_teks_2026.json").readText(),
        )
        val resolver = StaticQuestionResolver(randomProvider)
        val tkpItems = pack.questions.filter { it.category == "TKP" && it.kind == "STATIC" }
        assertTrue(tkpItems.size >= 6)

        for (raw in tkpItems) {
            val stems = HashSet<String>()
            for (i in 0 until 100) {
                val resolved = resolver.resolve(raw, StableSeed.questionSeed(raw.id, "tkp-var", i))
                assertEquals(listOf(1, 2, 3, 4, 5), resolved.options.map { it.score }.sorted())
                assertFalse(resolved.stem.contains('{'))
                stems.add(resolved.stem)
            }
            assertTrue("Expected varied stems via slots/stemVariants on ${raw.id}", stems.size >= 3)
        }
    }
}
