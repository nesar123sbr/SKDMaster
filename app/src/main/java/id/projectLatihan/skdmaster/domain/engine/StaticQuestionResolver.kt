package id.projectLatihan.skdmaster.domain.engine

import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawOptionJson
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlin.random.Random

class StaticQuestionResolver(
    private val randomProvider: RandomProvider,
) {
    fun resolve(raw: RawQuestionJson, seed: Long): ResolvedQuestion {
        val rng = randomProvider.create(seed)
        val chosenSlots = raw.slots.entries.sortedBy { it.key }.associate { (key, values) ->
            val picked = if (values.isEmpty()) "" else values[rng.nextInt(values.size)]
            key to picked
        }

        val rawStem = when {
            raw.stemVariants.isNotEmpty() -> {
                val allVariants = buildList {
                    if (!raw.stem.isNullOrBlank()) add(raw.stem)
                    addAll(raw.stemVariants.filter { it.isNotBlank() })
                }
                allVariants[rng.nextInt(allVariants.size)]
            }
            !raw.stem.isNullOrBlank() -> raw.stem
            else -> error("Question ${raw.id} has empty stem")
        }

        val stem = replaceSlots(rawStem, chosenSlots)
        val passage = raw.passage?.let { replaceSlots(it, chosenSlots) }
        val explanation = replaceSlots(raw.explanation, chosenSlots)

        val orderedOptions = orderOptions(raw.options, raw.shuffleOptions, rng).map { opt ->
            ResolvedOption(
                id = opt.id,
                text = replaceSlots(opt.text, chosenSlots),
                score = opt.score,
                imageBase64 = opt.image,
            )
        }

        val category = TestCategory.valueOf(raw.category.trim().uppercase())
        val subCategory = SubCategory.fromCodeOrNull(raw.subCategory)
            ?: error("Unknown subCategory: ${raw.subCategory}")

        return ResolvedQuestion(
            questionId = raw.id,
            kind = QuestionKind.STATIC,
            category = category,
            subCategory = subCategory,
            difficulty = raw.difficulty.coerceIn(1, 3),
            passage = passage,
            stem = stem,
            stemImageBase64 = raw.stemImage,
            options = orderedOptions,
            explanation = explanation,
            sourceNote = raw.sourceNote,
            reviewed = raw.reviewed,
        )
    }

    private fun orderOptions(
        options: List<RawOptionJson>,
        shuffle: Boolean,
        rng: Random,
    ): List<RawOptionJson> {
        if (!shuffle || options.size <= 1) return options
        val pinnedIndices = options.mapIndexedNotNull { idx, opt -> if (opt.pinned) idx else null }.toSet()
        val unpinned = options.filterIndexed { idx, _ -> idx !in pinnedIndices }.shuffled(rng)
        var uIdx = 0
        return options.mapIndexed { idx, opt ->
            if (idx in pinnedIndices) opt else unpinned[uIdx++]
        }
    }

    private fun replaceSlots(text: String, slots: Map<String, String>): String {
        if (slots.isEmpty()) return text
        return PLACEHOLDER_REGEX.replace(text) { match ->
            val key = match.groupValues[1]
            slots[key] ?: match.value
        }
    }

    companion object {
        private val PLACEHOLDER_REGEX = Regex("""\{([a-zA-Z0-9_]+)\}""")
    }
}
