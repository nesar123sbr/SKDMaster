package id.projectLatihan.skdmaster.domain.quality

import id.projectLatihan.skdmaster.domain.engine.figural.Figure
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlinx.serialization.json.Json
import kotlin.math.abs

enum class GuesserKind(val labelId: String) {
    LONGEST("Terpanjang"),
    SHORTEST("Terpendek"),
    MOST_CONNECTORS("Paling banyak konjungsi (dan/serta/sambil/lalu)"),
    AVOID_ABSOLUTES("Hindari kata mutlak"),
    AVOID_NEGATIVE_VERBS("Hindari kata kerja negatif"),
    MOST_SIMILAR_STEM("Paling mirip dengan stem"),
    MOST_FREQUENT_ATTRIBUTE("Atribut/nilai terbanyak (figural & teks)"),
    MIDDLE_VALUE("Nilai tengah (numerik)"),
    LETTER_POSITION("Posisi huruf tetap terbaik"),
    TKP_KEYWORDS("Kata kunci TKP (koordinasi/lapor/atasan/inisiatif/segera)"),
    ELIM_THEN_LONGEST("Eliminasi kata mutlak/negatif lalu terpanjang"),
    COMMA_WORD_POSITION("Posisi kata berformat koma"),
}

data class GuesserScore(
    val kind: GuesserKind,
    val questionCount: Int,
    val accuracyOrAvgScore: Double,
    val threshold: Double,
    val passed: Boolean,
    val detail: String = "",
)

data class BankGuessabilityReport(
    val label: String,
    val isTkp: Boolean,
    val optionCount: Int,
    val questionCount: Int,
    val scores: List<GuesserScore>,
) {
    val allPassed: Boolean get() = scores.all { it.passed }
    val failures: List<GuesserScore> get() = scores.filter { !it.passed }
}

/**
 * Pure-Kotlin "Tebak Curang" auditor (TUGAS V4 section 8).
 * Answers questions WITHOUT reading knowledge/reasoning — strictly from surface cues in options.
 * Thresholds:
 * - 5 options (TWK/TIU): each guesser <= 0.30 (30%)
 * - 4 options (Perbandingan Kuantitatif): each guesser <= 0.35 (35%)
 * - TKP (1..5 scale): average score <= 3.30 (random baseline = 3.00)
 */
object GuessabilityAuditor {

    private val json = Json { ignoreUnknownKeys = true }

    private val CONNECTORS = listOf("dan", "serta", "sambil", "lalu")
    private val ABSOLUTES = listOf(
        "selalu", "tidak pernah", "semua", "seluruh", "pasti", "hanya", "mutlak",
        "sama sekali", "tanpa kecuali", "tidak ada", "selamanya",
    )
    private val NEGATIVE_VERBS = listOf(
        "menolak", "mengabaikan", "membiarkan", "menunda", "menghindari", "membantah",
        "menyalahkan", "tidak mau", "melarang", "memarahi", "menyerahkan sepenuhnya",
        "memutuskan sendiri", "menyebarkan", "membocorkan", "menerima uang", "menerima hadiah",
        "tidak peduli", "menuntut", "memaksa",
    )
    private val TKP_KEYWORDS = listOf("koordinasi", "lapor", "atasan", "inisiatif", "segera")
    private val WORD_SPLIT = Regex("""[^a-z0-9]+""")

    fun evaluate(label: String, questions: List<ResolvedQuestion>): BankGuessabilityReport {
        if (questions.isEmpty()) {
            return BankGuessabilityReport(label, isTkp = false, optionCount = 5, questionCount = 0, scores = emptyList())
        }
        val isTkp = questions.all { it.category == TestCategory.TKP }
        val optionCount = questions.first().options.size
        val limit = when {
            isTkp -> 3.30
            optionCount <= 4 -> 0.35
            else -> 0.30
        }

        val scores = mutableListOf<GuesserScore>()

        fun scoreMetric(kind: GuesserKind, scorer: (ResolvedQuestion, ResolvedOption) -> Double): GuesserScore {
            var sum = 0.0
            var count = 0
            for (q in questions) {
                if (q.options.isEmpty()) continue
                val vals = q.options.map { it to scorer(q, it) }
                val maxV = vals.maxOf { it.second }
                val tied = vals.filter { abs(it.second - maxV) < 1e-9 }.map { it.first }
                if (tied.isEmpty()) continue
                count++
                sum += if (isTkp) {
                    tied.sumOf { it.score.toDouble() } / tied.size.toDouble()
                } else {
                    tied.count { it.score >= q.maxOptionScore && it.score > 0 }.toDouble() / tied.size.toDouble()
                }
            }
            val value = if (count == 0) 0.0 else sum / count.toDouble()
            val ok = count == 0 || value <= limit + 1e-9
            return GuesserScore(kind, count, value, limit, ok)
        }

        val hasTextOptions = questions.any { q -> q.options.all { it.figureJson == null } }
        val hasFiguralOptions = questions.any { q -> q.options.any { it.figureJson != null } }

        if (hasTextOptions) {
            scores += scoreMetric(GuesserKind.LONGEST) { _, o -> o.text.trim().length.toDouble() }
            scores += scoreMetric(GuesserKind.SHORTEST) { _, o -> -o.text.trim().length.toDouble() }
            scores += scoreMetric(GuesserKind.MOST_CONNECTORS) { _, o -> countHits(o.text, CONNECTORS).toDouble() }
            scores += scoreMetric(GuesserKind.AVOID_ABSOLUTES) { _, o -> -countPhraseHits(o.text, ABSOLUTES).toDouble() }
            scores += scoreMetric(GuesserKind.AVOID_NEGATIVE_VERBS) { _, o -> -countPhraseHits(o.text, NEGATIVE_VERBS).toDouble() }
            scores += scoreMetric(GuesserKind.MOST_SIMILAR_STEM) { q, o ->
                val stemTri = trigrams(normalize(q.stem))
                jaccard(stemTri, trigrams(normalize(o.text)))
            }
            scores += scoreMetric(GuesserKind.ELIM_THEN_LONGEST) { q, o ->
                val bad = countPhraseHits(o.text, ABSOLUTES) > 0 || countPhraseHits(o.text, NEGATIVE_VERBS) > 0
                val nonBadExists = q.options.any {
                    countPhraseHits(it.text, ABSOLUTES) == 0 && countPhraseHits(it.text, NEGATIVE_VERBS) == 0
                }
                val bonus = if (!bad && nonBadExists) 10_000.0 else 0.0
                bonus + o.text.trim().length.toDouble()
            }
            if (isTkp) {
                scores += scoreMetric(GuesserKind.TKP_KEYWORDS) { _, o -> countPhraseHits(o.text, TKP_KEYWORDS).toDouble() }
            }
            // Numeric middle, smallest, and largest value detectors
            val numericQs = questions.filter { q -> parseAllOptionNumbers(q.options) != null }
            if (numericQs.size >= 20) {
                var midHits = 0.0
                var minHits = 0.0
                var maxHits = 0.0
                for (q in numericQs) {
                    val parsed = parseAllOptionNumbers(q.options) ?: continue
                    val sorted = parsed.map { it.second }.sorted()
                    val median = if (sorted.size % 2 == 1) sorted[sorted.size / 2]
                    else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
                    val minDist = parsed.minOf { abs(it.second - median) }
                    val tiedMid = parsed.filter { abs(abs(it.second - median) - minDist) < 1e-9 }.map { it.first }
                    midHits += tiedMid.count { it.score >= q.maxOptionScore && it.score > 0 }.toDouble() / tiedMid.size.toDouble()

                    val minVal = sorted.first()
                    val tiedMin = parsed.filter { abs(it.second - minVal) < 1e-9 }.map { it.first }
                    minHits += tiedMin.count { it.score >= q.maxOptionScore && it.score > 0 }.toDouble() / tiedMin.size.toDouble()

                    val maxVal = sorted.last()
                    val tiedMax = parsed.filter { abs(it.second - maxVal) < 1e-9 }.map { it.first }
                    maxHits += tiedMax.count { it.score >= q.maxOptionScore && it.score > 0 }.toDouble() / tiedMax.size.toDouble()
                }
                val midAcc = midHits / numericQs.size.toDouble()
                val minAcc = minHits / numericQs.size.toDouble()
                val maxAcc = maxHits / numericQs.size.toDouble()
                val worstAcc = maxOf(midAcc, minAcc, maxAcc)
                val detail = when (worstAcc) {
                    minAcc -> "ekstrem=terkecil(${"%.3f".format(minAcc)})"
                    maxAcc -> "ekstrem=terbesar(${"%.3f".format(maxAcc)})"
                    else -> "median=${"%.3f".format(midAcc)}"
                }
                scores += GuesserScore(GuesserKind.MIDDLE_VALUE, numericQs.size, worstAcc, limit, worstAcc <= limit + 1e-9, detail)
            }
            // Comma-separated word position detector (catches C2 buildBakuQuestion!)
            val commaQs = questions.filter { q ->
                q.options.all { it.text.split(',').size == 3 }
            }
            if (commaQs.size >= 20) {
                var bestPosAcc = 0.0
                var bestPosDetail = ""
                for (pos in 0 until 3) {
                    var hit = 0.0
                    for (q in commaQs) {
                        val partsByOpt = q.options.map { it to it.text.split(',').map(String::trim) }
                        val freq = partsByOpt.groupingBy { it.second[pos].lowercase() }.eachCount()
                        // Pick option whose token at pos matches the majority OR minority depending on pattern
                        val maxToken = freq.maxByOrNull { it.value }?.key
                        val minToken = freq.minByOrNull { it.value }?.key
                        val chosenMin = partsByOpt.firstOrNull { it.second[pos].lowercase() == minToken }?.first
                        val chosenMax = partsByOpt.firstOrNull { it.second[pos].lowercase() == maxToken }?.first
                        if (chosenMin != null && chosenMin.score >= q.maxOptionScore && freq[minToken] == 1) {
                            hit += 1.0
                        } else if (chosenMax != null && chosenMax.score >= q.maxOptionScore && freq.size == 2 && freq[maxToken] != q.options.size) {
                            hit += 1.0
                        }
                    }
                    val acc = hit / commaQs.size.toDouble()
                    if (acc > bestPosAcc) {
                        bestPosAcc = acc
                        bestPosDetail = "pos=$pos acc=${"%.3f".format(acc)}"
                    }
                }
                scores += GuesserScore(
                    GuesserKind.COMMA_WORD_POSITION,
                    commaQs.size,
                    bestPosAcc,
                    limit,
                    bestPosAcc <= limit + 1e-9,
                    bestPosDetail,
                )
            }
        }

        if (hasFiguralOptions) {
            scores += scoreMetric(GuesserKind.MOST_FREQUENT_ATTRIBUTE) { q, o ->
                figuralAttributeFrequencyScore(q.options, o)
            }
            // Also check minority-shape bias (catches C1 Latin square where distractors pile on shapes[2]!)
            var minShapeHit = 0.0
            var minShapeCount = 0
            for (q in questions) {
                val figs = q.options.mapNotNull { o ->
                    o.figureJson?.let { fj ->
                        o to runCatching { json.decodeFromString(Figure.serializer(), fj) }.getOrNull()
                    }
                }.mapNotNull { (o, f) -> if (f != null) o to f else null }
                if (figs.size != q.options.size) continue
                val shapeCounts = figs.groupingBy { (_, f) ->
                    f.elements.firstOrNull()?.shape?.name ?: ""
                }.eachCount()
                if (shapeCounts.size <= 1) continue
                val rarest = shapeCounts.minByOrNull { it.value } ?: continue
                val rarestOpts = figs.filter { (_, f) ->
                    (f.elements.firstOrNull()?.shape?.name ?: "") == rarest.key
                }.map { it.first }
                minShapeCount++
                val expectedHit = rarestOpts.count { it.score >= q.maxOptionScore }.toDouble() / rarestOpts.size.toDouble()
                minShapeHit += expectedHit
            }
            if (minShapeCount >= 20) {
                val acc = minShapeHit / minShapeCount.toDouble()
                // Combine with existing MOST_FREQUENT_ATTRIBUTE if minority beats limit even worse
                val prev = scores.indexOfLast { it.kind == GuesserKind.MOST_FREQUENT_ATTRIBUTE }
                if (prev >= 0 && acc > scores[prev].accuracyOrAvgScore) {
                    scores[prev] = GuesserScore(
                        GuesserKind.MOST_FREQUENT_ATTRIBUTE,
                        minShapeCount,
                        acc,
                        limit,
                        acc <= limit + 1e-9,
                        "bias_bentuk_langka=${"%.3f".format(acc)}",
                    )
                }
            }
        }

        // Letter position bias across all questions
        val posStats = DoubleArray(optionCount) { 0.0 }
        val posCounts = IntArray(optionCount) { 0 }
        for (q in questions) {
            for (i in q.options.indices) {
                if (i >= optionCount) continue
                val opt = q.options[i]
                posCounts[i]++
                posStats[i] += if (isTkp) opt.score.toDouble()
                else if (opt.score >= q.maxOptionScore && opt.score > 0) 1.0 else 0.0
            }
        }
        var bestIdx = 0
        var bestVal = 0.0
        for (i in 0 until optionCount) {
            val v = if (posCounts[i] == 0) 0.0 else posStats[i] / posCounts[i].toDouble()
            if (v > bestVal) {
                bestVal = v
                bestIdx = i
            }
        }
        val letter = ('A' + bestIdx)
        scores += GuesserScore(
            GuesserKind.LETTER_POSITION,
            questions.size,
            bestVal,
            limit,
            bestVal <= limit + 1e-9,
            "terbaik=$letter",
        )

        return BankGuessabilityReport(label, isTkp, optionCount, questions.size, scores)
    }

    /**
     * Picks the option whose attributes appear most often across ALL options in the question.
     * Ties are broken by uniform expected value (averaged across tied options, simulating random tie-break!).
     */
    private fun figuralAttributeFrequencyScore(options: List<ResolvedOption>, target: ResolvedOption): Double {
        val decoded = options.map { o ->
            o to o.figureJson?.let { fj -> runCatching { json.decodeFromString(Figure.serializer(), fj) }.getOrNull() }
        }
        if (decoded.any { it.second == null }) return 0.0
        val figs = decoded.map { it.first to it.second!! }
        val targetFig = figs.firstOrNull { it.first.id == target.id }?.second ?: return 0.0

        val shapeFreq = figs.groupingBy { (_, f) -> f.elements.joinToString(",") { it.shape.name } }.eachCount()
        val fillFreq = figs.groupingBy { (_, f) -> f.elements.joinToString(",") { it.fill.name } }.eachCount()
        val rotFreq = figs.groupingBy { (_, f) -> f.elements.joinToString(",") { it.rotationDeg.toString() } }.eachCount()
        val slotFreq = figs.groupingBy { (_, f) -> f.elements.joinToString(",") { it.slot.name } }.eachCount()
        val countFreq = figs.groupingBy { (_, f) -> f.elements.joinToString(",") { it.count.toString() } }.eachCount()

        val sKey = targetFig.elements.joinToString(",") { it.shape.name }
        val fKey = targetFig.elements.joinToString(",") { it.fill.name }
        val rKey = targetFig.elements.joinToString(",") { it.rotationDeg.toString() }
        val pKey = targetFig.elements.joinToString(",") { it.slot.name }
        val cKey = targetFig.elements.joinToString(",") { it.count.toString() }
        return ((shapeFreq[sKey] ?: 0) +
            (fillFreq[fKey] ?: 0) +
            (rotFreq[rKey] ?: 0) +
            (slotFreq[pKey] ?: 0) +
            (countFreq[cKey] ?: 0)).toDouble()
    }

    private fun countHits(text: String, words: List<String>): Int {
        val tokens = normalize(text).split(' ').filter { it.isNotEmpty() }
        return tokens.count { it in words }
    }

    private fun countPhraseHits(text: String, phrases: List<String>): Int {
        val norm = " ${normalize(text)} "
        return phrases.count { p -> norm.contains(" $p ") || (p.contains(' ') && norm.contains(p)) }
    }

    private fun normalize(text: String): String =
        WORD_SPLIT.replace(text.lowercase(), " ").trim()

    private fun trigrams(norm: String): Set<String> {
        if (norm.length < 3) return emptySet()
        return HashSet<String>(norm.length).apply {
            for (i in 0..norm.length - 3) add(norm.substring(i, i + 3))
        }
    }

    private fun jaccard(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        var inter = 0
        for (x in a) if (x in b) inter++
        val union = a.size + b.size - inter
        return if (union <= 0) 0.0 else inter.toDouble() / union.toDouble()
    }

    private fun parseAllOptionNumbers(options: List<ResolvedOption>): List<Pair<ResolvedOption, Double>>? {
        val out = mutableListOf<Pair<ResolvedOption, Double>>()
        for (o in options) {
            val v = parseOptionNumber(o.text) ?: return null
            out += o to v
        }
        return out
    }

    internal fun parseOptionNumber(raw: String): Double? {
        var t = raw.trim()
        if (t.isEmpty()) return null
        // Clock HH.MM or HH:MM
        val clock = Regex("""^(\d{1,2})[:.](\d{2})$""").matchEntire(t)
        if (clock != null) {
            val h = clock.groupValues[1].toIntOrNull() ?: return null
            val m = clock.groupValues[2].toIntOrNull() ?: return null
            if (h in 0..23 && m in 0..59) return (h * 60 + m).toDouble()
        }
        // Fraction a/b
        val frac = Regex("""^(-?\d+)\s*/\s*(\d+)(?:\s+.*)?$""").matchEntire(t)
        if (frac != null) {
            val num = frac.groupValues[1].toDoubleOrNull() ?: return null
            val den = frac.groupValues[2].toDoubleOrNull() ?: return null
            if (den != 0.0) return num / den
        }
        // Strip leading Rp and trailing common units
        t = t.removePrefix("Rp").removePrefix("rp").trim()
        val unitStripped = Regex("""^(-?[\d.,]+)\s*(?:%|orang|tahun|jam|menit|detik|kg|km|cm|m|hari|buah|unit|liter|ml)?$""", RegexOption.IGNORE_CASE)
            .matchEntire(t)?.groupValues?.get(1) ?: return null
        // Indonesian thousands separator "." and decimal ","
        val normalized = if (unitStripped.contains(',') && unitStripped.contains('.')) {
            unitStripped.replace(".", "").replace(',', '.')
        } else if (unitStripped.matches(Regex("""^-?\d{1,3}(\.\d{3})+$"""))) {
            unitStripped.replace(".", "")
        } else {
            unitStripped.replace(',', '.')
        }
        return normalized.toDoubleOrNull()
    }
}
