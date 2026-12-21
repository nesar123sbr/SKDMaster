package id.projectLatihan.skdmaster.data.pack

import id.projectLatihan.skdmaster.core.SeededRandomProvider
import id.projectLatihan.skdmaster.core.StableSeed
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
import id.projectLatihan.skdmaster.domain.engine.generator.SyllogismGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.TwkFactGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.WordProblemGenerator
import id.projectLatihan.skdmaster.domain.engine.template.TemplateEngine
import id.projectLatihan.skdmaster.domain.model.LessonBlock
import id.projectLatihan.skdmaster.domain.model.LessonFileJson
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LessonValidationTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun assetFile(relPath: String): File {
        val candidates = listOf(
            File("src/main/assets/$relPath"),
            File("app/src/main/assets/$relPath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun lessonsCoverAll21OfficialSubCategoriesAndResolveAllDynamicExamples() {
        val lessonsFile = json.decodeFromString(
            LessonFileJson.serializer(),
            assetFile("lessons/lessons_skd_2026.json").readText(),
        )
        assertEquals("2026", lessonsFile.syllabus)
        assertEquals(21, lessonsFile.lessons.size)

        // Load all questions from asset packs to verify every example.templateId exists & resolves
        val packsDir = assetFile("packs")
        val allRawById = mutableMapOf<String, RawQuestionJson>()
        for (f in packsDir.listFiles { it.extension == "json" }.orEmpty()) {
            val pack = json.decodeFromString(PackFileJson.serializer(), f.readText())
            for (q in pack.questions) {
                allRawById[q.id] = q
            }
        }

        val rng = SeededRandomProvider()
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
        val resolutionService = DefaultQuestionResolutionService(
            json = json,
            staticResolver = StaticQuestionResolver(rng),
            templateEngine = TemplateEngine(rng, pools),
            generatorRegistry = GeneratorRegistry(
                listOf(
                    ArithmeticGenerator(rng),
                    NumberSeriesGenerator(rng),
                    QuantCompareGenerator(rng),
                    WordProblemGenerator(rng, pools),
                    SyllogismGenerator(rng, facts),
                    AnalyticalGenerator(rng, pools, facts),
                    InductiveGenerator(rng, facts),
                    TwkFactGenerator(rng, facts),
                    BahasaIndonesiaGenerator(rng, facts),
                    FiguralSerialGenerator(rng, json),
                    FiguralAnalogyGenerator(rng, json),
                    FiguralMatrixGenerator(rng, json),
                ),
            ),
        )

        val coveredSubs = mutableSetOf<SubCategory>()
        val blockTypesSeen = mutableSetOf<String>()

        for (lesson in lessonsFile.lessons) {
            val sub = SubCategory.fromCodeOrNull(lesson.subCategory)
            assertNotNull("Unknown subCategory in lesson ${lesson.lessonId}", sub)
            assertEquals(TestCategory.valueOf(lesson.category), sub!!.category)
            assertFalse("Phase 7 lessons should start reviewed=false: ${lesson.lessonId}", lesson.reviewed)
            assertTrue("Empty blocks on ${lesson.lessonId}", lesson.blocks.isNotEmpty())
            coveredSubs.add(sub)

            for (block in lesson.blocks) {
                blockTypesSeen.add(block::class.simpleName.orEmpty())
                if (block is LessonBlock.Example) {
                    val raw = allRawById[block.templateId]
                    assertNotNull("Missing example templateId '${block.templateId}' in ${lesson.lessonId}", raw)
                    val stored = StoredQuestion(
                        id = raw!!.id,
                        packId = "test",
                        kind = QuestionKind.valueOf(raw.kind),
                        category = TestCategory.valueOf(raw.category),
                        subCategory = SubCategory.fromCodeOrNull(raw.subCategory)!!,
                        tags = raw.tags,
                        difficulty = raw.difficulty,
                        payloadJson = json.encodeToString(RawQuestionJson.serializer(), raw),
                        contentHash = "h",
                        reviewed = raw.reviewed,
                        active = true,
                        reportedWrong = false,
                    )
                    val ex1 = resolutionService.resolve(stored, StableSeed.questionSeed(stored.id, "lesson-example", 0))
                    val ex2 = resolutionService.resolve(stored, StableSeed.questionSeed(stored.id, "lesson-example", 1))
                    assertNotNull("Example ${block.templateId} failed to resolve (v0)", ex1)
                    assertNotNull("Example ${block.templateId} failed to resolve (v1)", ex2)
                }
            }
        }

        assertEquals(SubCategory.entries.toSet(), coveredSubs)
        val expectedBlockClasses = setOf("Heading", "Paragraph", "Bullets", "Table", "FigureBlock", "Callout", "Example", "Quiz")
        assertEquals(expectedBlockClasses, blockTypesSeen)
    }
}
