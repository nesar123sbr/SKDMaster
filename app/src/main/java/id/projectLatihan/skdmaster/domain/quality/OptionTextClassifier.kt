package id.projectLatihan.skdmaster.domain.quality

import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlin.math.ln

data class ClassifierReport(
    val label: String,
    val isTkp: Boolean,
    val folds: Int,
    val questionCount: Int,
    val accuracyOrAvgScore: Double,
    val threshold: Double,
    val passed: Boolean,
)

/**
 * Pure-Kotlin k-fold cross-validated Naive Bayes option-text classifier.
 * Trains STRICTLY on option text tokens (never stem or passage) to detect subtle lexical cues.
 */
object OptionTextClassifier {

    private val SPLIT = Regex("""[^a-z0-9]+""")

    fun evaluateCrossValidated(
        label: String,
        questions: List<ResolvedQuestion>,
        folds: Int = 5,
    ): ClassifierReport {
        val textQs = questions.filter { q -> q.options.all { it.figureJson == null } }
        val isTkp = textQs.isNotEmpty() && textQs.all { it.category == TestCategory.TKP }
        val limit = when {
            isTkp -> 3.60 // subagent/classifier options-only limit
            textQs.isNotEmpty() && textQs.first().options.size <= 4 -> 0.35
            else -> 0.35
        }
        if (textQs.size < folds * 2) {
            return ClassifierReport(label, isTkp, folds, textQs.size, 0.0, limit, true)
        }

        val effectiveFolds = folds.coerceAtLeast(2)
        var scoreSum = 0.0
        var totalEvaluated = 0

        for (fold in 0 until effectiveFolds) {
            val train = mutableListOf<ResolvedQuestion>()
            val test = mutableListOf<ResolvedQuestion>()
            for ((i, q) in textQs.withIndex()) {
                if (i % effectiveFolds == fold) test += q else train += q
            }
            val model = trainModel(train, isTkp)
            for (q in test) {
                val pred = q.options.maxByOrNull { model.score(it.text) } ?: continue
                totalEvaluated++
                scoreSum += if (isTkp) {
                    pred.score.toDouble()
                } else {
                    if (pred.score >= q.maxOptionScore && pred.score > 0) 1.0 else 0.0
                }
            }
        }

        val value = if (totalEvaluated == 0) 0.0 else scoreSum / totalEvaluated.toDouble()
        return ClassifierReport(
            label = label,
            isTkp = isTkp,
            folds = effectiveFolds,
            questionCount = totalEvaluated,
            accuracyOrAvgScore = value,
            threshold = limit,
            passed = value <= limit + 1e-9,
        )
    }

    private fun trainModel(train: List<ResolvedQuestion>, isTkp: Boolean): NbModel {
        val posCounts = HashMap<String, Int>()
        val negCounts = HashMap<String, Int>()
        var posTotal = 0
        var negTotal = 0
        val vocab = HashSet<String>()

        for (q in train) {
            for (opt in q.options) {
                val toks = extractFeatures(opt.text)
                val isPositive = if (isTkp) opt.score >= 4 else opt.score >= q.maxOptionScore && opt.score > 0
                val weight = if (isTkp) {
                    when (opt.score) {
                        5 -> 2
                        4 -> 1
                        1 -> 2
                        2 -> 1
                        else -> 0
                    }
                } else {
                    1
                }
                if (weight == 0) continue
                for (tok in toks) {
                    vocab += tok
                    if (isPositive) {
                        posCounts[tok] = (posCounts[tok] ?: 0) + weight
                        posTotal += weight
                    } else {
                        negCounts[tok] = (negCounts[tok] ?: 0) + weight
                        negTotal += weight
                    }
                }
            }
        }
        return NbModel(posCounts, negCounts, posTotal, negTotal, vocab.size.coerceAtLeast(1))
    }

    private fun extractFeatures(text: String): List<String> {
        val norm = SPLIT.replace(text.lowercase(), " ").trim()
        val words = norm.split(' ').filter { it.length >= 2 }
        val out = ArrayList<String>(words.size * 2)
        out.addAll(words)
        // Length bucket feature
        out.add("__len_${text.trim().length / 15}")
        // Word bigrams for short cue phrases
        for (i in 0 until words.size - 1) {
            out.add("${words[i]}_${words[i + 1]}")
        }
        return out
    }

    private class NbModel(
        private val posCounts: Map<String, Int>,
        private val negCounts: Map<String, Int>,
        private val posTotal: Int,
        private val negTotal: Int,
        private val vocabSize: Int,
    ) {
        fun score(text: String): Double {
            var logOdds = 0.0
            val pDen = (posTotal + vocabSize).toDouble()
            val nDen = (negTotal + vocabSize).toDouble()
            for (tok in extractFeatures(text)) {
                val p = ((posCounts[tok] ?: 0) + 1.0) / pDen
                val n = ((negCounts[tok] ?: 0) + 1.0) / nDen
                logOdds += ln(p / n)
            }
            return logOdds
        }
    }
}
