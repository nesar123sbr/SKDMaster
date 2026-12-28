package id.projectLatihan.skdmaster.data.pack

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
import id.projectLatihan.skdmaster.domain.model.LessonFileJson
import id.projectLatihan.skdmaster.domain.model.PackFileJson
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.pack.BundledAssetHashPolicy
import id.projectLatihan.skdmaster.domain.selector.LiveTestComposer
import id.projectLatihan.skdmaster.domain.selector.LiveTestCompositionResult
import id.projectLatihan.skdmaster.domain.selector.LiveTestScope
import id.projectLatihan.skdmaster.domain.selector.SeenVariationInfo
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Tahap4BankAndLiveTestDiversityTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val rngProvider = SeededRandomProvider()

    private fun assetFile(rel: String): File {
        val candidates = listOf(File("src/main/assets/$rel"), File("app/src/main/assets/$rel"))
        return candidates.first { it.exists() }
    }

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
                        familyId = q.familyId,
                        conceptId = q.conceptId,
                        sealedForTryOut = q.sealedForTryOut,
                        verificationLevel = q.verificationLevel,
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
    fun bankMeetsTahap4MinimumCountsForTkpTwkBahasaAndDeepLessons() {
        val dir = assetFile("packs")
        val allRaw = dir.listFiles { it.extension == "json" }.orEmpty().flatMap { f ->
            json.decodeFromString(PackFileJson.serializer(), f.readText()).questions
        }
        val twkFacts = json.decodeFromString(TwkFactTableData.serializer(), assetFile("facts/twk_facts.json").readText())
        val bahasa = json.decodeFromString(BahasaIndonesiaData.serializer(), assetFile("facts/bahasa_indonesia.json").readText())

        // 1. TKP: >= 24 genuinely distinct scenarios per subcategory (>= 144 total)
        val tkpSubs = SubCategory.byCategory(TestCategory.TKP)
        for (sub in tkpSubs) {
            val count = allRaw.count { it.subCategory == sub.name && it.kind == "STATIC" }
            assertTrue("TKP ${sub.name} must have >= 24 scenarios, got $count", count >= 24)
        }

        // 2. TWK: >= 30 distinct items per subcategory (handwritten static + fact rows / bahasa entries)
        for (sub in SubCategory.byCategory(TestCategory.TWK)) {
            val staticCount = allRaw.count { it.subCategory == sub.name && it.kind == "STATIC" }
            val dynamicDataCount = if (sub == SubCategory.BAHASA_INDONESIA) {
                bahasa.bakuPairs.size + bahasa.affixItems.size + bahasa.effectiveSentences.size
            } else {
                twkFacts.facts.count { it.subCategory == sub.name }
            }
            val totalDistinct = staticCount + dynamicDataCount
            assertTrue("TWK ${sub.name} must have >= 30 distinct items, got $totalDistinct (static=$staticCount, data=$dynamicDataCount)", totalDistinct >= 30)
        }

        // 3. Bahasa Indonesia: >= 80 baku pairs, >= 30 effective sentences, >= 15 passage questions
        assertTrue("Expected >= 80 bakuPairs, got ${bahasa.bakuPairs.size}", bahasa.bakuPairs.size >= 80)
        assertTrue("Expected >= 30 effectiveSentences, got ${bahasa.effectiveSentences.size}", bahasa.effectiveSentences.size >= 30)
        val passageCount = allRaw.count { it.subCategory == "BAHASA_INDONESIA" && !it.passage.isNullOrBlank() }
        assertTrue("Expected >= 15 Bahasa Indonesia passage questions, got $passageCount", passageCount >= 15)

        // 4. All 21 lessons deepened with JEBAKAN callout & step-by-step worked example
        val lessons = json.decodeFromString(LessonFileJson.serializer(), assetFile("lessons/lessons_skd_2026.json").readText()).lessons
        assertEquals(21, lessons.size)
        for (lesson in lessons) {
            val hasJebakan = lesson.blocks.any { it is id.projectLatihan.skdmaster.domain.model.LessonBlock.Callout && it.kind == id.projectLatihan.skdmaster.domain.model.CalloutKind.JEBAKAN }
            assertTrue("Lesson ${lesson.lessonId} missing JEBAKAN callout", hasJebakan)
            assertTrue("Lesson ${lesson.lessonId} expected rich deepened blocks (>= 6), got ${lesson.blocks.size}", lesson.blocks.size >= 6)
        }
    }

    @Test
    fun threeConsecutiveFullLiveTestsShareAtMost20PercentQuestions() {
        val config = json.decodeFromString(SkdConfig.serializer(), assetFile("config/skd_config.json").readText())
        val eligible = loadAllBundledQuestions()
        val resolver = buildResolutionService()

        val deckSeenStaticIds = mutableSetOf<String>()
        val permanentlyExposed = mutableSetOf<String>()
        val permanentlyExposedFamilies = mutableSetOf<String>()
        val seenVariations = mutableMapOf<String, SeenVariationInfo>()
        val testIdentitySets = mutableListOf<Set<String>>()
        val staticIdSets = mutableListOf<Set<String>>()

        for (runIdx in 1..3) {
            val result = LiveTestComposer.compose(
                config = config,
                scope = LiveTestScope.FULL_SKD,
                eligibleQuestions = eligible,
                statsById = emptyMap(),
                nowEpochMs = 1_000_000L * runIdx,
                attemptId = "lt-consecutive-$runIdx",
                useVisualImpairmentDuration = false,
                allowMiniProportional = false,
                rng = rngProvider.create(1000L + runIdx),
                deckSeenStaticIds = deckSeenStaticIds.toSet(),
                seenVariations = seenVariations.toMap(),
                currentSessionSeq = runIdx,
                permanentlyExposedKeys = permanentlyExposed.toSet(),
                permanentlyExposedFamilyIds = permanentlyExposedFamilies.toSet(),
                resolve = { q, seed -> resolver.resolve(q, seed, ResolveContext(isLiveTest = true)) },
            )
            assertTrue("Run #$runIdx expected full Live Test Ready, got $result", result is LiveTestCompositionResult.Ready)
            val ready = result as LiveTestCompositionResult.Ready
            assertEquals(110, ready.items.size)
            assertEquals(30, ready.items.count { it.resolved.category == TestCategory.TWK })
            assertEquals(35, ready.items.count { it.resolved.category == TestCategory.TIU })
            assertEquals(45, ready.items.count { it.resolved.category == TestCategory.TKP })

            // Record memory exactly like AttemptRepositoryImpl
            val ids = mutableSetOf<String>()
            val statics = mutableSetOf<String>()
            for (item in ready.items) {
                if (item.resolved.kind == QuestionKind.STATIC) {
                    ids.add("STATIC:${item.questionId}")
                    statics.add(item.questionId)
                    deckSeenStaticIds.add(item.questionId)
                    permanentlyExposed.add("STATIC:${item.questionId}")
                    if (item.resolved.familyId.isNotBlank()) {
                        permanentlyExposedFamilies.add(item.resolved.familyId)
                    }
                } else {
                    val fp = item.resolved.variationFingerprint()
                    ids.add("VAR:$fp")
                    permanentlyExposed.add("VAR:$fp")
                    seenVariations[fp] = SeenVariationInfo(fp, lastSessionSeq = runIdx, lastSeenAt = 1_000_000L * runIdx)
                }
            }
            testIdentitySets.add(ids)
            staticIdSets.add(statics)
        }

        // V4 Section 7: tighten overlap from old 20% allowance to STRICTLY 0% across consecutive fresh Live Tests!
        // Note: current starter static bank has 24-25 TWK/TKP statics per subCategory (3 full fresh Try Outs before M1 expansion).
        val pairs = listOf(0 to 1, 0 to 2, 1 to 2)
        for ((i, j) in pairs) {
            val sharedKeys = testIdentitySets[i].intersect(testIdentitySets[j])
            assertEquals(
                "Tests #${i + 1} and #${j + 1} MUST share 0 questions/variations (got ${sharedKeys.size}: $sharedKeys)",
                0,
                sharedKeys.size,
            )
            val sharedStatic = staticIdSets[i].intersect(staticIdSets[j])
            assertEquals(
                "Tests #${i + 1} and #${j + 1} MUST share 0 static questions (got ${sharedStatic.size}: $sharedStatic)",
                0,
                sharedStatic.size,
            )
        }
    }

    @Test
    fun bundledAssetHashPolicySkipsUnchangedPacksAndReloadsWhenChangedOrMissing() {
        val h1 = BundledAssetHashPolicy.computeContentHash("""{"packId":"p1","questions":[]}""")
        val h2 = BundledAssetHashPolicy.computeContentHash("""{"packId":"p1","questions":[{"id":"q1"}]}""")
        assertTrue(h1 != h2)
        assertTrue(BundledAssetHashPolicy.shouldSkipImport(h1, h1, packExistsInDb = true, forceReload = false))
        assertFalse(BundledAssetHashPolicy.shouldSkipImport(h2, h1, packExistsInDb = true, forceReload = false))
        assertFalse(BundledAssetHashPolicy.shouldSkipImport(h1, h1, packExistsInDb = false, forceReload = false))
        assertFalse(BundledAssetHashPolicy.shouldSkipImport(h1, h1, packExistsInDb = true, forceReload = true))
        assertFalse(BundledAssetHashPolicy.shouldSkipImport(h1, null, packExistsInDb = true, forceReload = false))
    }
}
