package id.projectLatihan.skdmaster.data.pack

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.domain.engine.BahasaIndonesiaData
import id.projectLatihan.skdmaster.domain.engine.FactDataProvider
import id.projectLatihan.skdmaster.domain.engine.LogicPoolsData
import id.projectLatihan.skdmaster.domain.engine.TwkFactTableData
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssetFactDataProvider @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val json: Json,
) : FactDataProvider {

    private val logicPoolsCache: LogicPoolsData by lazy {
        loadAsset(LOGIC_POOLS_PATH) { json.decodeFromString(LogicPoolsData.serializer(), it) }
            ?: LogicPoolsData()
    }

    private val twkFactsCache: TwkFactTableData by lazy {
        loadAsset(TWK_FACTS_PATH) { json.decodeFromString(TwkFactTableData.serializer(), it) }
            ?: TwkFactTableData()
    }

    private val bahasaCache: BahasaIndonesiaData by lazy {
        loadAsset(BAHASA_PATH) { json.decodeFromString(BahasaIndonesiaData.serializer(), it) }
            ?: BahasaIndonesiaData()
    }

    override fun getLogicPools(): LogicPoolsData = logicPoolsCache
    override fun getTwkFacts(): TwkFactTableData = twkFactsCache
    override fun getBahasaIndonesia(): BahasaIndonesiaData = bahasaCache

    private fun <T> loadAsset(path: String, decode: (String) -> T): T? = runCatching {
        val text = context.assets.open(path).bufferedReader().use { it.readText() }
        decode(text)
    }.getOrNull()

    companion object {
        const val LOGIC_POOLS_PATH = "facts/logic_pools.json"
        const val TWK_FACTS_PATH = "facts/twk_facts.json"
        const val BAHASA_PATH = "facts/bahasa_indonesia.json"
    }
}
