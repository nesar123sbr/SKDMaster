package id.projectLatihan.skdmaster.bank

import id.projectLatihan.skdmaster.core.SeededRandomProvider
import id.projectLatihan.skdmaster.domain.engine.BahasaIndonesiaData
import id.projectLatihan.skdmaster.domain.engine.FactDataProvider
import id.projectLatihan.skdmaster.domain.engine.LogicPoolsData
import id.projectLatihan.skdmaster.domain.engine.PoolProvider
import id.projectLatihan.skdmaster.domain.engine.DefaultQuestionResolutionService
import id.projectLatihan.skdmaster.domain.engine.QuestionResolutionService
import id.projectLatihan.skdmaster.domain.engine.StaticQuestionResolver
import id.projectLatihan.skdmaster.domain.engine.TwkFactTableData
import id.projectLatihan.skdmaster.domain.engine.generator.GeneratorRegistry
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralAnalogyGenerator
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralMatrixGenerator
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralSerialGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.AnalyticalGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.ArithmeticGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.BahasaIndonesiaGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.InductiveGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.NumberSeriesGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.QuantCompareGenerator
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
import java.io.File

internal object TestAssetSupport {
    val json = Json { ignoreUnknownKeys = true }
    val rng = SeededRandomProvider()

    fun assetsDir(): File {
        val candidates = listOf(File("src/main/assets"), File("app/src/main/assets"))
        return candidates.firstOrNull { it.exists() && it.isDirectory }
            ?: error("src/main/assets not found from ${File(".").absolutePath}")
    }

    fun loadPoolProvider(): PoolProvider {
        val raw = File(assetsDir(), "pools/pools.json").readText()
        val map = json.decodeFromString(
            MapSerializer(String.serializer(), ListSerializer(String.serializer())),
            raw,
        )
        return object : PoolProvider {
            override fun getPool(name: String): List<String> = map[name].orEmpty()
        }
    }

    fun loadFactProvider(): FactDataProvider {
        val base = File(assetsDir(), "facts")
        val logic = json.decodeFromString(LogicPoolsData.serializer(), File(base, "logic_pools.json").readText())
        val twk = json.decodeFromString(TwkFactTableData.serializer(), File(base, "twk_facts.json").readText())
        val bi = json.decodeFromString(BahasaIndonesiaData.serializer(), File(base, "bahasa_indonesia.json").readText())
        return object : FactDataProvider {
            override fun getLogicPools(): LogicPoolsData = logic
            override fun getTwkFacts(): TwkFactTableData = twk
            override fun getBahasaIndonesia(): BahasaIndonesiaData = bi
        }
    }

    fun buildResolutionService(): QuestionResolutionService {
        val pool = loadPoolProvider()
        val facts = loadFactProvider()
        val staticResolver = StaticQuestionResolver(rng)
        val templateEngine = TemplateEngine(rng, pool)
        val gens = listOf(
            ArithmeticGenerator(rng),
            NumberSeriesGenerator(rng),
            QuantCompareGenerator(rng),
            WordProblemGenerator(rng, pool),
            SyllogismGenerator(rng, facts),
            AnalyticalGenerator(rng, pool, facts),
            InductiveGenerator(rng, facts),
            TwkFactGenerator(rng, facts),
            BahasaIndonesiaGenerator(rng, facts),
            FiguralSerialGenerator(rng, json),
            FiguralAnalogyGenerator(rng, json),
            FiguralMatrixGenerator(rng, json),
        )
        return DefaultQuestionResolutionService(json, staticResolver, templateEngine, GeneratorRegistry(gens))
    }

    fun loadAllPackQuestions(): List<Pair<String, RawQuestionJson>> {
        val dir = File(assetsDir(), "packs")
        val files = dir.listFiles { f -> f.extension == "json" }?.sortedBy { it.name }.orEmpty()
        val out = mutableListOf<Pair<String, RawQuestionJson>>()
        for (f in files) {
            val pack = json.decodeFromString(PackFileJson.serializer(), f.readText())
            for (q in pack.questions) out += pack.packId to q
        }
        return out
    }

    fun toStoredQuestion(packId: String, raw: RawQuestionJson): StoredQuestion {
        val kind = QuestionKind.valueOf(raw.kind.trim().uppercase())
        val cat = TestCategory.valueOf(raw.category.trim().uppercase())
        val sub = SubCategory.fromCodeOrNull(raw.subCategory)
            ?: error("Unknown subCategory ${raw.subCategory} on ${raw.id}")
        return StoredQuestion(
            id = raw.id,
            packId = packId,
            kind = kind,
            category = cat,
            subCategory = sub,
            tags = raw.tags,
            difficulty = raw.difficulty,
            payloadJson = json.encodeToString(RawQuestionJson.serializer(), raw),
            contentHash = "h-${raw.id}",
            reviewed = raw.reviewed,
            active = true,
            reportedWrong = false,
            familyId = raw.familyId,
            conceptId = raw.conceptId,
            sealedForTryOut = raw.sealedForTryOut,
            verificationLevel = raw.verificationLevel,
        )
    }
}
