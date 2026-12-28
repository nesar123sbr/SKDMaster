package id.projectLatihan.skdmaster.domain.engine

import id.projectLatihan.skdmaster.core.SeededRandomProvider
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.engine.generator.ArithmeticGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.GeneratorRegistry
import id.projectLatihan.skdmaster.domain.engine.generator.NumberSeriesGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.QuantCompareGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.WordProblemGenerator
import id.projectLatihan.skdmaster.domain.engine.template.TemplateEngine
import id.projectLatihan.skdmaster.domain.engine.verify.NumberSeriesVerifier
import id.projectLatihan.skdmaster.domain.engine.verify.QuantCompareVerifier
import id.projectLatihan.skdmaster.domain.engine.verify.QuantDomain
import id.projectLatihan.skdmaster.domain.engine.verify.QuantRelation
import id.projectLatihan.skdmaster.domain.model.PackFileJson
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NumericFuzzTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val randomProvider = SeededRandomProvider()

    private fun loadPools(): PoolProvider {
        val candidates = listOf(
            File("src/main/assets/pools/pools.json"),
            File("app/src/main/assets/pools/pools.json"),
        )
        val file = candidates.first { it.exists() }
        val map = json.decodeFromString(
            MapSerializer(String.serializer(), ListSerializer(String.serializer())),
            file.readText(),
        )
        return MapPoolProvider(map)
    }

    private fun loadNumericPack(): PackFileJson {
        val candidates = listOf(
            File("src/main/assets/packs/pack_dinamis_numerik_2026.json"),
            File("app/src/main/assets/packs/pack_dinamis_numerik_2026.json"),
        )
        val file = candidates.first { it.exists() }
        return json.decodeFromString(PackFileJson.serializer(), file.readText())
    }

    @Test
    fun fuzz1000SeedsEveryNumericTemplateAndGenerator() {
        val pools = loadPools()
        val templateEngine = TemplateEngine(randomProvider, pools)
        val registry = GeneratorRegistry(
            listOf(
                ArithmeticGenerator(randomProvider),
                NumberSeriesGenerator(randomProvider),
                QuantCompareGenerator(randomProvider),
                WordProblemGenerator(randomProvider, pools),
            ),
        )
        val pack = loadNumericPack()

        val templates = pack.questions.filter { it.kind == "TEMPLATE" }
        assertTrue("Expected numeric templates", templates.isNotEmpty())
        for (tpl in templates) {
            val stemsSeen = HashSet<String>()
            for (i in 0 until 1_000) {
                val seed = StableSeed.questionSeed(tpl.id, "fuzz-tpl", i)
                val resolved = templateEngine.resolve(tpl, seed)
                assertNotNull("Template ${tpl.id} failed at seed #$i", resolved)
                val q = resolved!!
                assertEquals(5, q.options.size)
                assertEquals(5, q.options.map { it.text }.toSet().size)
                assertEquals(1, q.options.count { it.score == 5 })
                assertEquals(4, q.options.count { it.score == 0 })
                assertTrue("Unreplaced placeholder in ${tpl.id}", !q.stem.contains('{') && !q.explanation.contains('{'))
                stemsSeen.add(q.stem)
            }
            assertTrue("Template ${tpl.id} should produce varied stems", stemsSeen.size > 10)
            // Determinism check
            val detSeed = StableSeed.questionSeed(tpl.id, "det", 42)
            assertEquals(templateEngine.resolve(tpl, detSeed), templateEngine.resolve(tpl, detSeed))
        }

        val generatorSpecs = listOf(
            "numeric.arithmetic" to RawQuestionJson("gen-hit", "GENERATOR", "TIU", "BERHITUNG", generator = "numeric.arithmetic"),
            "numeric.series" to RawQuestionJson("gen-der", "GENERATOR", "TIU", "DERET_ANGKA", generator = "numeric.series"),
            "numeric.quant_compare" to RawQuestionJson("gen-pk", "GENERATOR", "TIU", "PERBANDINGAN_KUANTITATIF", generator = "numeric.quant_compare"),
            "numeric.word_problem" to RawQuestionJson("gen-cer", "GENERATOR", "TIU", "SOAL_CERITA", generator = "numeric.word_problem"),
        )

        for ((name, raw) in generatorSpecs) {
            val gen = registry.get(name)!!
            val stemsSeen = HashSet<String>()
            val expectedOptCount = if (name == "numeric.quant_compare") 4 else 5
            for (i in 0 until 1_000) {
                val seed = StableSeed.questionSeed(raw.id, "fuzz-gen", i)
                val resolved = gen.generate(raw, seed)
                assertNotNull("Generator $name failed at seed #$i", resolved)
                val q = resolved!!
                assertEquals(expectedOptCount, q.options.size)
                assertEquals(expectedOptCount, q.options.map { it.text }.toSet().size)
                assertEquals(1, q.options.count { it.score == 5 })
                assertEquals(expectedOptCount - 1, q.options.count { it.score == 0 })
                stemsSeen.add(q.stem)
            }
            assertTrue("Generator $name should produce varied stems", stemsSeen.size > 20)
            // Determinism check
            val detSeed = StableSeed.questionSeed(raw.id, "det", 77)
            assertEquals(gen.generate(raw, detSeed), gen.generate(raw, detSeed))
        }
    }

    @Test
    fun manualSpotChecksVerifySeriesAndQuantVerifiers() {
        // Manual series check: 2, 4, 8, 16, 32 -> 64
        val okOptions = listOf(
            ResolvedOption("a", "64", 5),
            ResolvedOption("b", "48", 0),
            ResolvedOption("c", "56", 0),
            ResolvedOption("d", "72", 0),
            ResolvedOption("e", "80", 0),
        )
        assertTrue(NumberSeriesVerifier.verify(listOf(2, 4, 8, 16, 32), okOptions))

        // Verify the 5 newly enabled DERET_ANGKA extra rules pass NumberSeriesVerifier!
        // Shifted cubes: 1^3+2=3, 2^3+2=10, 3^3+2=29, 4^3+2=66, 5^3+2=127 -> 6^3+2=218
        assertTrue(NumberSeriesVerifier.verify(listOf(3, 10, 29, 66, 127), listOf(
            ResolvedOption("a", "218", 5), ResolvedOption("b", "210", 0), ResolvedOption("c", "220", 0),
            ResolvedOption("d", "215", 0), ResolvedOption("e", "225", 0),
        )))
        // Doubling step diffs: +2, +4, +8, +16, +32 -> 5+2=7, 11, 19, 35, 67
        assertTrue(NumberSeriesVerifier.verify(listOf(5, 7, 11, 19, 35), listOf(
            ResolvedOption("a", "67", 5), ResolvedOption("b", "63", 0), ResolvedOption("c", "65", 0),
            ResolvedOption("d", "69", 0), ResolvedOption("e", "71", 0),
        )))
        // Recurrence 2x + 3: 2, 7, 17, 37, 77 -> 157
        assertTrue(NumberSeriesVerifier.verify(listOf(2, 7, 17, 37, 77), listOf(
            ResolvedOption("a", "157", 5), ResolvedOption("b", "151", 0), ResolvedOption("c", "153", 0),
            ResolvedOption("d", "155", 0), ResolvedOption("e", "159", 0),
        )))
        // Interleaved arithmetic (+4) + geometric (x2): 3, 2, 7, 4, 11, 8 -> 15
        assertTrue(NumberSeriesVerifier.verify(listOf(3, 2, 7, 4, 11, 8), listOf(
            ResolvedOption("a", "15", 5), ResolvedOption("b", "13", 0), ResolvedOption("c", "14", 0),
            ResolvedOption("d", "16", 0), ResolvedOption("e", "17", 0),
        )))
        // Prime-offset cumulative: +2, +3, +5, +7, +11 -> 1, 3, 6, 11, 18, 29
        assertTrue(NumberSeriesVerifier.verify(listOf(1, 3, 6, 11, 18), listOf(
            ResolvedOption("a", "29", 5), ResolvedOption("b", "27", 0), ResolvedOption("c", "28", 0),
            ResolvedOption("d", "30", 0), ResolvedOption("e", "31", 0),
        )))

        // Ambiguous short series (< 5 terms) must be rejected
        assertTrue(!NumberSeriesVerifier.verify(listOf(2, 4, 8, 16), okOptions))

        // Manual QuantCompare checks
        assertEquals(QuantRelation.LESS, QuantCompareVerifier.proveRelation("2*x + 1", "2*x + 5", QuantDomain.X_GT_ZERO))
        assertEquals(QuantRelation.GREATER, QuantCompareVerifier.proveRelation("2*x", "3*x", QuantDomain.X_LT_ZERO))
        assertEquals(QuantRelation.INDETERMINATE, QuantCompareVerifier.proveRelation("x^2", "2*x", QuantDomain.X_POS_INT))
    }
}
