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
            reviewed = false,
            familyId = target.id,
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
            reviewed = false,
            familyId = target.id,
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
            reviewed = false,
            familyId = "not-$groupLabel".lowercase().replace(' ', '-'),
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
        // Fixes C2 word-position bias: mix single-word baku recognition AND reversed/balanced 3-word groups!
        val mode = rng.nextInt(3)
        if (mode == 0) {
            // Single-word baku recognition from 5 completely different pairs -> ZERO comma-position cue!
            val picked = pairs.shuffled(rng).take(5)
            if (picked.size < 5) return null
            val target = picked[0]
            val distractors = picked.drop(1)
            val options = (listOf(ResolvedOption("ans", target.baku, 5)) +
                distractors.mapIndexed { i, p -> ResolvedOption("d$i", p.tidakBaku, 0) }).shuffled(rng)
            if (options.map { it.text.lowercase() }.toSet().size != 5) return null
            val explanation = "Bentuk baku sesuai KBBI adalah \"${target.baku}\" (bukan \"${target.tidakBaku}\"). " +
                "Keempat opsi lain tidak baku: " + distractors.joinToString("; ") { "${it.tidakBaku} → ${it.baku}" } + "."
            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TWK,
                subCategory = SubCategory.BAHASA_INDONESIA,
                difficulty = raw.difficulty.coerceIn(1, 3),
                stem = "Manakah penulisan kata baku yang sesuai dengan kaidah KBBI?",
                options = options,
                explanation = explanation,
                sourceNote = "KBBI",
                reviewed = false,
            )
        }

        val chosen = pairs.shuffled(rng).take(3)
        if (chosen.size < 3) return null
        // Mode 1: all baku; Mode 2: all TIDAK baku (prevents fixed position/majority gaming!)
        val askAllBaku = mode == 1
        val correctText = if (askAllBaku) {
            chosen.joinToString(", ") { it.baku }
        } else {
            chosen.joinToString(", ") { it.tidakBaku }
        }
        val allMasks = (0..7).map { mask ->
            listOf(
                if ((mask and 1) != 0) chosen[0].baku else chosen[0].tidakBaku,
                if ((mask and 2) != 0) chosen[1].baku else chosen[1].tidakBaku,
                if ((mask and 4) != 0) chosen[2].baku else chosen[2].tidakBaku,
            ).joinToString(", ")
        }.filter { it != correctText }.distinct().shuffled(rng)
        val distractors = allMasks.take(4)
        if (distractors.size < 4) return null

        val options = (listOf(ResolvedOption("ans", correctText, 5)) +
            distractors.mapIndexed { i, t -> ResolvedOption("d$i", t, 0) }).shuffled(rng)
        val stem = if (askAllBaku) {
            "Kelompok kata berikut yang seluruhnya merupakan kata baku sesuai KBBI adalah..."
        } else {
            "Kelompok kata berikut yang seluruhnya merupakan kata TIDAK baku adalah..."
        }
        val explanation = "Bentuk baku sesuai KBBI adalah: " +
            chosen.joinToString("; ") { "${it.baku} (bukan ${it.tidakBaku})" } + "."

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.GENERATOR,
            category = TestCategory.TWK,
            subCategory = SubCategory.BAHASA_INDONESIA,
            difficulty = raw.difficulty.coerceIn(1, 3),
            stem = stem,
            options = options,
            explanation = explanation,
            sourceNote = "KBBI",
            reviewed = false,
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
            reviewed = false,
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
            reviewed = false,
        )
    }
}
