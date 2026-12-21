package id.projectLatihan.skdmaster.domain.pack

import id.projectLatihan.skdmaster.domain.model.RawQuestionJson

class QuestionLinter {

    private val optionLetterRegex = Regex(
        """\b(opsi|pilihan|jawaban|huruf)\s+[A-E]\b|\([A-E]\)""",
        RegexOption.IGNORE_CASE,
    )
    private val nonAlphaNumRegex = Regex("""[^a-z0-9\s]+""")
    private val multiSpaceRegex = Regex("""\s+""")

    private var staticCount = 0
    private var longestBestCount = 0
    private val indexedQuestions = mutableListOf<IndexedText>()
    private val trigramBuckets = HashMap<String, MutableList<Int>>()

    fun lintQuestion(question: RawQuestionJson): List<ImportIssue> {
        val warnings = mutableListOf<ImportIssue>()
        val qid = question.id

        if (!question.reviewed) {
            warnings.add(
                ImportIssue(
                    questionId = qid,
                    severity = ImportIssueSeverity.WARNING,
                    code = "UNREVIEWED",
                    message = "Soal belum ditandai sudah ditinjau (reviewed: false).",
                ),
            )
        }

        if (question.explanation.isNotBlank() && optionLetterRegex.containsMatchIn(question.explanation)) {
            warnings.add(
                ImportIssue(
                    questionId = qid,
                    severity = ImportIssueSeverity.WARNING,
                    code = "EXPLANATION_MENTIONS_LETTER",
                    message = "Pembahasan menyebut huruf opsi (A–E); urutan opsi diacak saat tampil.",
                ),
            )
        }

        if (question.kind.equals("STATIC", ignoreCase = true) && question.options.isNotEmpty()) {
            staticCount++
            val bestScore = question.options.maxOf { it.score }
            val bestOption = question.options.firstOrNull { it.score == bestScore }
            val maxLen = question.options.maxOf { it.text.trim().length }
            if (bestOption != null &&
                bestOption.text.trim().length == maxLen &&
                question.options.count { it.text.trim().length == maxLen } == 1
            ) {
                longestBestCount++
            }

            val stemText = buildString {
                question.passage?.let { append(it).append(' ') }
                append(question.stem ?: question.stemVariants.firstOrNull().orEmpty())
            }
            val normalized = normalizeText(stemText)
            if (normalized.length >= 20) {
                val trigrams = buildTrigrams(normalized)
                val duplicateOf = findNearDuplicate(trigrams)
                if (duplicateOf != null) {
                    warnings.add(
                        ImportIssue(
                            questionId = qid,
                            severity = ImportIssueSeverity.WARNING,
                            code = "NEAR_DUPLICATE",
                            message = "Teks soal sangat mirip (trigram ≥ 80%) dengan soal '$duplicateOf'.",
                        ),
                    )
                }
                val newIdx = indexedQuestions.size
                indexedQuestions.add(IndexedText(qid, trigrams))
                for (tg in trigrams) {
                    val bucket = trigramBuckets.getOrPut(tg) { mutableListOf() }
                    if (bucket.size < MAX_BUCKET_SIZE) {
                        bucket.add(newIdx)
                    }
                }
            }
        }

        return warnings
    }

    fun finishPackLint(packId: String): List<ImportIssue> {
        val warnings = mutableListOf<ImportIssue>()
        if (staticCount >= 5) {
            val ratio = longestBestCount.toDouble() / staticCount.toDouble()
            if (ratio > 0.40) {
                val pct = (ratio * 100).toInt()
                warnings.add(
                    ImportIssue(
                        questionId = "PACK:$packId",
                        severity = ImportIssueSeverity.WARNING,
                        code = "LONGEST_OPTION_BIAS",
                        message = "Opsi terbaik merupakan yang terpanjang pada $pct% soal (>40%).",
                    ),
                )
            }
        }
        return warnings
    }

    private fun findNearDuplicate(trigrams: Set<String>): String? {
        if (trigrams.isEmpty()) return null
        val candidateCounts = HashMap<Int, Int>()
        for (tg in trigrams) {
            val hits = trigramBuckets[tg] ?: continue
            for (idx in hits) {
                candidateCounts[idx] = (candidateCounts[idx] ?: 0) + 1
            }
        }
        for ((idx, intersection) in candidateCounts) {
            val other = indexedQuestions[idx]
            val union = trigrams.size + other.trigrams.size - intersection
            if (union > 0) {
                val jaccard = intersection.toDouble() / union.toDouble()
                if (jaccard >= NEAR_DUPLICATE_THRESHOLD) {
                    return other.questionId
                }
            }
        }
        return null
    }

    internal fun normalizeText(input: String): String =
        multiSpaceRegex.replace(nonAlphaNumRegex.replace(input.lowercase(), " "), " ").trim()

    internal fun buildTrigrams(normalized: String): Set<String> {
        if (normalized.length < 3) return emptySet()
        val set = HashSet<String>(normalized.length)
        for (i in 0..normalized.length - 3) {
            set.add(normalized.substring(i, i + 3))
        }
        return set
    }

    private data class IndexedText(
        val questionId: String,
        val trigrams: Set<String>,
    )

    companion object {
        const val NEAR_DUPLICATE_THRESHOLD = 0.80
        private const val MAX_BUCKET_SIZE = 200
    }
}
