package id.projectLatihan.skdmaster.domain.engine

import kotlinx.serialization.Serializable

@Serializable
data class SyllogismTriple(
    val a: String,
    val b: String,
    val c: String,
)

@Serializable
data class AnalyticalScenario(
    val unitLabel: String,
    val slotNames: List<String>,
    val beforeVerb: String,
    val adjacentBeforeVerb: String,
    val atVerb: String,
    val notAtVerb: String,
)

@Serializable
data class InductiveScenario(
    val context: String,
    val xUnit: String,
    val yPrefix: String,
    val ySuffix: String,
    val scaleY: Long,
)

@Serializable
data class LogicPoolsData(
    val syllogismTriples: List<SyllogismTriple> = emptyList(),
    val analyticalScenarios: List<AnalyticalScenario> = emptyList(),
    val inductiveScenarios: List<InductiveScenario> = emptyList(),
)

@Serializable
data class TwkFactRow(
    val id: String,
    val subCategory: String,
    val groupId: String,
    val groupLabel: String,
    val subject: String,
    val attribute: String,
    val value: String,
    val sourceNote: String,
    val verified: Boolean = false,
)

@Serializable
data class TwkFactTableData(
    val facts: List<TwkFactRow> = emptyList(),
    val notBelongingDistractors: Map<String, List<String>> = emptyMap(),
)

@Serializable
data class BakuPair(
    val baku: String,
    val tidakBaku: String,
)

@Serializable
data class AffixItem(
    val base: String,
    val prefix: String,
    val correct: String,
    val wrong: List<String>,
    val reason: String,
)

@Serializable
data class EffectiveSentenceItem(
    val effective: String,
    val ineffective: List<String>,
    val reason: String,
)

@Serializable
data class BahasaIndonesiaData(
    val bakuPairs: List<BakuPair> = emptyList(),
    val affixItems: List<AffixItem> = emptyList(),
    val effectiveSentences: List<EffectiveSentenceItem> = emptyList(),
)

interface FactDataProvider {
    fun getLogicPools(): LogicPoolsData
    fun getTwkFacts(): TwkFactTableData
    fun getBahasaIndonesia(): BahasaIndonesiaData
}

class InMemoryFactDataProvider(
    private val logicPools: LogicPoolsData,
    private val twkFacts: TwkFactTableData,
    private val bahasaIndonesia: BahasaIndonesiaData,
) : FactDataProvider {
    override fun getLogicPools(): LogicPoolsData = logicPools
    override fun getTwkFacts(): TwkFactTableData = twkFacts
    override fun getBahasaIndonesia(): BahasaIndonesiaData = bahasaIndonesia
}
