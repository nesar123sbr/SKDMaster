package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.domain.engine.FactDataProvider
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlinx.serialization.json.jsonPrimitive

/**
 * Generates multiple question forms (direct, reverse, "yang BUKAN") from assets/facts/twk_facts.json.
 * Strictly enforces Spec 6.5: facts with verified=false are NEVER used in Live Test.
 */
class TwkFactGenerator(
    private val randomProvider: RandomProvider,
    private val factDataProvider: FactDataProvider,
) : QuestionGenerator {
    override val name: String = "twk.fact_table"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val data = factDataProvider.getTwkFacts()
        val targetSub = SubCategory.fromCodeOrNull(raw.subCategory) ?: return null
        if (targetSub.category != TestCategory.TWK) return null

        val allowedFacts = data.facts.filter { row ->
            row.subCategory.equals(targetSub.name, ignoreCase = true) &&
                (!context.isLiveTest || row.verified)
        }
        if (allowedFacts.size < 5) return null

        val rng = randomProvider.create(seed)
        val groupFilter = raw.config?.get("groupId")?.jsonPrimitive?.content
        val groups = allowedFacts
            .groupBy { it.groupId }
            .filter { (gid, rows) -> rows.size >= 5 && (groupFilter == null || gid == groupFilter) }
        if (groups.isEmpty()) return null

        val groupKeys = groups.keys.sorted()
        val chosenGroupId = groupKeys[rng.nextInt(groupKeys.size)]
        val groupRows = groups[chosenGroupId] ?: return null
        val target = groupRows[rng.nextInt(groupRows.size)]

        val notBelongingPool = data.notBelongingDistractors[chosenGroupId].orEmpty()
        val formChoices = buildList {
            add(0) // direct
            add(1) // reverse
            if (notBelongingPool.isNotEmpty()) add(2) // yang BUKAN
        }
        val form = formChoices[rng.nextInt(formChoices.size)]

        return when (form) {
            0 -> buildDirect(raw, targetSub, target, groupRows, rng)
            1 -> buildReverse(raw, targetSub, target, groupRows, rng)
            else -> buildNotBelonging(raw, targetSub, groupRows, notBelongingPool, rng)
        }
    }

    private fun buildDirect(
        raw: RawQuestionJson,
        sub: SubCategory,
        target: id.projectLatihan.skdmaster.domain.engine.TwkFactRow,
        peers: List<id.projectLatihan.skdmaster.domain.engine.TwkFactRow>,
        rng: kotlin.random.Random,
    ): ResolvedQuestion? {
        val distractors = peers.filter { it.id != target.id && it.value != target.value }
            .map { it.value }
            .distinct()
            .shuffled(rng)
            .take(4)
        if (distractors.size < 4) return null
        val options = (listOf(ResolvedOption("ans", target.value, 5)) +
            distractors.mapIndexed { i, v -> ResolvedOption("d$i", v, 0) }).shuffled(rng)
        if (options.map { it.text }.toSet().size != 5) return null

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TWK,
            subCategory = sub,
            difficulty = raw.difficulty.coerceIn(1, 3),
            stem = "Dalam kelompok ${target.groupLabel}, apakah ${target.attribute} dari ${target.subject}?",
            options = options,
            explanation = "${target.subject} memiliki ${target.attribute}: ${target.value}. (${target.sourceNote})",
            sourceNote = target.sourceNote,
            reviewed = target.verified,
        )
    }

    private fun buildReverse(
        raw: RawQuestionJson,
        sub: SubCategory,
        target: id.projectLatihan.skdmaster.domain.engine.TwkFactRow,
        peers: List<id.projectLatihan.skdmaster.domain.engine.TwkFactRow>,
        rng: kotlin.random.Random,
    ): ResolvedQuestion? {
        val distractors = peers.filter { it.id != target.id && it.subject != target.subject }
            .map { it.subject }
            .distinct()
            .shuffled(rng)
            .take(4)
        if (distractors.size < 4) return null
        val options = (listOf(ResolvedOption("ans", target.subject, 5)) +
            distractors.mapIndexed { i, v -> ResolvedOption("d$i", v, 0) }).shuffled(rng)
        if (options.map { it.text }.toSet().size != 5) return null

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TWK,
            subCategory = sub,
            difficulty = raw.difficulty.coerceIn(1, 3),
            stem = "Pada ${target.groupLabel}, manakah yang sesuai dengan ${target.attribute} \"${target.value}\"?",
            options = options,
            explanation = "\"${target.value}\" merupakan ${target.attribute} dari ${target.subject}. (${target.sourceNote})",
            sourceNote = target.sourceNote,
            reviewed = target.verified,
        )
    }

    private fun buildNotBelonging(
        raw: RawQuestionJson,
        sub: SubCategory,
        peers: List<id.projectLatihan.skdmaster.domain.engine.TwkFactRow>,
        outsiders: List<String>,
        rng: kotlin.random.Random,
    ): ResolvedQuestion? {
        val wrongItem = outsiders[rng.nextInt(outsiders.size)]
        val validFour = peers.map { it.value }.distinct().filter { it != wrongItem }.shuffled(rng).take(4)
        if (validFour.size < 4) return null
        val groupLabel = peers.first().groupLabel
        val options = (listOf(ResolvedOption("ans", wrongItem, 5)) +
            validFour.mapIndexed { i, v -> ResolvedOption("d$i", v, 0) }).shuffled(rng)
        if (options.map { it.text }.toSet().size != 5) return null

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TWK,
            subCategory = sub,
            difficulty = raw.difficulty.coerceIn(1, 3),
            stem = "Berikut ini yang BUKAN termasuk dalam $groupLabel adalah...",
            options = options,
            explanation = "\"$wrongItem\" bukan bagian dari $groupLabel, sedangkan keempat pernyataan lainnya merupakan bagian sah dari $groupLabel.",
            sourceNote = peers.first().sourceNote,
            reviewed = peers.all { it.verified },
        )
    }
}

class BahasaIndonesiaGenerator(
    private val randomProvider: RandomProvider,
    private val factDataProvider: FactDataProvider,
) : QuestionGenerator {
    override val name: String = "twk.bahasa_indonesia"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val data = factDataProvider.getBahasaIndonesia()
        val rng = randomProvider.create(seed)
        val availableModes = buildList {
            if (data.bakuPairs.size >= 5) add(0)
            if (data.affixItems.isNotEmpty()) add(1)
            if (data.effectiveSentences.isNotEmpty()) add(2)
        }
        if (availableModes.isEmpty()) return null

        return when (availableModes[rng.nextInt(availableModes.size)]) {
            0 -> buildBakuQuestion(raw, data.bakuPairs, rng)
            1 -> buildAffixQuestion(raw, data.affixItems, rng)
            else -> buildEffectiveSentenceQuestion(raw, data.effectiveSentences, rng)
        }
    }

    private fun buildBakuQuestion(
        raw: RawQuestionJson,
        pairs: List<id.projectLatihan.skdmaster.domain.engine.BakuPair>,
        rng: kotlin.random.Random,
    ): ResolvedQuestion? {
        val chosen = pairs.shuffled(rng).take(3)
        if (chosen.size < 3) return null
        val correctText = chosen.joinToString(", ") { it.baku }
        val distractors = linkedSetOf(
            chosen.joinToString(", ") { it.tidakBaku },
            "${chosen[0].baku}, ${chosen[1].tidakBaku}, ${chosen[2].tidakBaku}",
            "${chosen[0].tidakBaku}, ${chosen[1].baku}, ${chosen[2].tidakBaku}",
            "${chosen[0].baku}, ${chosen[1].baku}, ${chosen[2].tidakBaku}",
            "${chosen[0].tidakBaku}, ${chosen[1].baku}, ${chosen[2].baku}",
        ).filter { it != correctText }.take(4)
        if (distractors.size < 4) return null

        val options = (listOf(ResolvedOption("ans", correctText, 5)) +
            distractors.mapIndexed { i, t -> ResolvedOption("d$i", t, 0) }).shuffled(rng)
        val explanation = "Bentuk baku sesuai KBBI adalah: " +
            chosen.joinToString("; ") { "${it.baku} (bukan ${it.tidakBaku})" } + "."

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TWK,
            subCategory = SubCategory.BAHASA_INDONESIA,
            difficulty = raw.difficulty.coerceIn(1, 3),
            stem = "Kelompok kata berikut yang seluruhnya merupakan kata baku sesuai KBBI adalah...",
            options = options,
            explanation = explanation,
            sourceNote = "KBBI",
            reviewed = true,
        )
    }

    private fun buildAffixQuestion(
        raw: RawQuestionJson,
        items: List<id.projectLatihan.skdmaster.domain.engine.AffixItem>,
        rng: kotlin.random.Random,
    ): ResolvedQuestion? {
        val item = items[rng.nextInt(items.size)]
        val distractors = item.wrong.distinct().filter { it != item.correct }.take(4)
        if (distractors.size < 4) return null
        val options = (listOf(ResolvedOption("ans", item.correct, 5)) +
            distractors.mapIndexed { i, t -> ResolvedOption("d$i", t, 0) }).shuffled(rng)

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TWK,
            subCategory = SubCategory.BAHASA_INDONESIA,
            difficulty = raw.difficulty.coerceIn(1, 3),
            stem = "Bentuk kata berimbuhan yang baku dari kata dasar \"${item.base}\" dengan imbuhan ${item.prefix} adalah...",
            options = options,
            explanation = item.reason,
            sourceNote = "EYD / KBBI",
            reviewed = true,
        )
    }

    private fun buildEffectiveSentenceQuestion(
        raw: RawQuestionJson,
        items: List<id.projectLatihan.skdmaster.domain.engine.EffectiveSentenceItem>,
        rng: kotlin.random.Random,
    ): ResolvedQuestion? {
        val item = items[rng.nextInt(items.size)]
        val distractors = item.ineffective.distinct().filter { it != item.effective }.take(4)
        if (distractors.size < 4) return null
        val options = (listOf(ResolvedOption("ans", item.effective, 5)) +
            distractors.mapIndexed { i, t -> ResolvedOption("d$i", t, 0) }).shuffled(rng)

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TWK,
            subCategory = SubCategory.BAHASA_INDONESIA,
            difficulty = raw.difficulty.coerceIn(1, 3),
            stem = "Manakah kalimat berikut yang disusun secara efektif dan bebas pemborosan kata?",
            options = options,
            explanation = item.reason,
            sourceNote = "EYD / Tata Bahasa Baku",
            reviewed = true,
        )
    }
}
