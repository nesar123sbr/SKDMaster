package id.projectLatihan.skdmaster.domain.pack

import id.projectLatihan.skdmaster.domain.model.PackFileJson
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

data class AiSanitizedPackResult(
    val packId: String,
    val packTitle: String,
    val totalRead: Int,
    val validQuestions: List<RawQuestionJson>,
    val skippedCount: Int,
    val issues: List<ImportIssue>,
) {
    val warningCount: Int
        get() = issues.count { it.severity == ImportIssueSeverity.WARNING }
}

/**
 * Pure-Kotlin offline processor for the "Buat Soal dengan AI" workflow (V2 Tahap 5 + TAMBAHAN):
 * - Builds structured prompt text from the bundled template + existing subcategory snippets.
 * - Strips markdown code fences (```json ... ```) and surrounding chatter cleanly.
 * - Rejects non-STATIC and figural/image items.
 * - Always generates app-owned packId (prefix "ai-") and question IDs (prefix "ai-"), ignoring AI IDs.
 * - Always forces reviewed = false so AI questions NEVER enter Live Test until user clicks "Sudah kucek".
 */
object AiQuestionProcessor {

    const val AI_PACK_PREFIX = "ai-"

    fun buildPrompt(
        template: String,
        subCategory: SubCategory,
        count: Int,
        existingStemSnippets: List<String>,
    ): String {
        val cat = subCategory.category
        val scoringRule = when {
            cat == TestCategory.TKP ->
                "Tepat 5 opsi dengan skor 1, 2, 3, 4, dan 5 masing-masing tepat satu kali. Semua opsi harus masuk akal."
            subCategory == SubCategory.PERBANDINGAN_KUANTITATIF ->
                "Tepat 4 opsi tetap (P > Q, P < Q, P = Q, Hubungan P dan Q tidak dapat ditentukan): tepat satu opsi score 5 dan tiga lainnya score 0."
            else ->
                "Tepat 5 opsi: tepat satu opsi benar dengan score 5 dan empat opsi lainnya score 0."
        }
        val (s2, s3, s4, s5) = if (cat == TestCategory.TKP) {
            listOf("4", "3", "2", "1")
        } else {
            listOf("0", "0", "0", "0")
        }
        val existingBlock = if (existingStemSnippets.isEmpty()) {
            "- (Belum ada daftar soal ringkas)"
        } else {
            existingStemSnippets.take(25).joinToString("\n") { snippet ->
                val clean = snippet.replace('\n', ' ').trim()
                val short = if (clean.length > 90) clean.take(90) + "…" else clean
                "- $short"
            }
        }
        return template
            .replace("{COUNT}", count.coerceIn(1, 30).toString())
            .replace("{CATEGORY}", cat.name)
            .replace("{SUBCATEGORY_CODE}", subCategory.name)
            .replace("{SUBCATEGORY_TITLE}", subCategory.displayTitle)
            .replace("{SCORING_RULE}", scoringRule)
            .replace("{SECOND_SCORE}", s2)
            .replace("{THIRD_SCORE}", s3)
            .replace("{FOURTH_SCORE}", s4)
            .replace("{FIFTH_SCORE}", s5)
            .replace("{EXISTING_SUMMARY}", existingBlock)
    }

    /**
     * Removes markdown code fences (```json ... ```) and any prose outside the outermost JSON object/array.
     */
    fun stripMarkdownCodeFences(rawText: String): String {
        var text = rawText.trim()
        // If fenced code block exists anywhere inside response, extract its inner content
        val fenceRegex = Regex("""```[a-zA-Z0-9_-]*\s*\r?\n([\s\S]*?)```""")
        val match = fenceRegex.find(text)
        if (match != null) {
            text = match.groupValues[1].trim()
        } else {
            text = text
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        }

        // Trim leading/trailing non-JSON chatter cleanly
        val firstObj = text.indexOf('{')
        val firstArr = text.indexOf('[')
        val start = when {
            firstObj >= 0 && firstArr >= 0 -> minOf(firstObj, firstArr)
            firstObj >= 0 -> firstObj
            firstArr >= 0 -> firstArr
            else -> return text
        }
        val openChar = text[start]
        val closeChar = if (openChar == '{') '}' else ']'
        val end = text.lastIndexOf(closeChar)
        return if (end > start) text.substring(start, end + 1).trim() else text
    }

    fun parseAndSanitize(
        rawPastedText: String,
        selectedSubCategory: SubCategory,
        nowEpochMs: Long,
        json: Json,
    ): AiSanitizedPackResult {
        val cleaned = stripMarkdownCodeFences(rawPastedText)
        val slug = selectedSubCategory.name.lowercase().replace('_', '-')
        val generatedPackId = "$AI_PACK_PREFIX$slug-$nowEpochMs"
        val defaultTitle = "Soal AI — ${selectedSubCategory.displayTitle}"

        if (cleaned.length > 5_000_000) {
            return AiSanitizedPackResult(
                packId = generatedPackId,
                packTitle = defaultTitle,
                totalRead = 0,
                validQuestions = emptyList(),
                skippedCount = 0,
                issues = listOf(
                    ImportIssue(
                        questionId = "PACK",
                        severity = ImportIssueSeverity.ERROR,
                        code = "AI_INPUT_TOO_LARGE",
                        message = "Teks JSON terlalu besar (>5 MB). Bagi impor dalam beberapa gelombang kecil.",
                    ),
                ),
            )
        }

        if (cleaned.isBlank()) {
            return AiSanitizedPackResult(
                packId = generatedPackId,
                packTitle = defaultTitle,
                totalRead = 0,
                validQuestions = emptyList(),
                skippedCount = 0,
                issues = listOf(
                    ImportIssue(
                        questionId = "PACK",
                        severity = ImportIssueSeverity.ERROR,
                        code = "EMPTY_INPUT",
                        message = "Teks JSON masih kosong. Tempel hasil JSON dari AI terlebih dahulu.",
                    ),
                ),
            )
        }

        val parsedPack: PackFileJson = runCatching {
            if (cleaned.startsWith("[")) {
                val list = json.decodeFromString(ListSerializer(RawQuestionJson.serializer()), cleaned)
                PackFileJson(
                    schemaVersion = 1,
                    syllabus = "2026",
                    packId = generatedPackId,
                    title = defaultTitle,
                    version = 1,
                    questions = list,
                )
            } else {
                json.decodeFromString(PackFileJson.serializer(), cleaned)
            }
        }.getOrElse { err ->
            return AiSanitizedPackResult(
                packId = generatedPackId,
                packTitle = defaultTitle,
                totalRead = 0,
                validQuestions = emptyList(),
                skippedCount = 0,
                issues = listOf(
                    ImportIssue(
                        questionId = "PACK",
                        severity = ImportIssueSeverity.ERROR,
                        code = "AI_JSON_PARSE_ERROR",
                        message = "Format JSON dari AI tidak dapat dibaca: ${err.message ?: "kesalahan sintaks"}",
                    ),
                ),
            )
        }

        val issues = mutableListOf<ImportIssue>()
        val valid = mutableListOf<RawQuestionJson>()
        val seenIds = mutableSetOf<String>()
        var skipped = 0
        var validSeq = 0

        for ((idx, rawItem) in parsedPack.questions.withIndex()) {
            val tempLabel = "soal-${idx + 1}"
            // 1. Only STATIC allowed
            if (!rawItem.kind.equals("STATIC", ignoreCase = true)) {
                skipped++
                issues.add(
                    ImportIssue(
                        questionId = tempLabel,
                        severity = ImportIssueSeverity.ERROR,
                        code = "AI_ONLY_STATIC",
                        message = "Impor AI hanya menerima soal STATIC non-figural (ditemukan kind '${rawItem.kind}').",
                    ),
                )
                continue
            }
            // 2. Reject figural subcategory or images
            val itemSub = SubCategory.fromCodeOrNull(rawItem.subCategory)
            if (itemSub != null && itemSub.isFigural) {
                skipped++
                issues.add(
                    ImportIssue(
                        questionId = tempLabel,
                        severity = ImportIssueSeverity.ERROR,
                        code = "AI_NON_FIGURAL_ONLY",
                        message = "Submateri figural (${itemSub.name}) tidak didukung untuk impor teks AI.",
                    ),
                )
                continue
            }
            if (!rawItem.stemImage.isNullOrBlank() || rawItem.options.any { !it.image.isNullOrBlank() }) {
                skipped++
                issues.add(
                    ImportIssue(
                        questionId = tempLabel,
                        severity = ImportIssueSeverity.ERROR,
                        code = "AI_NO_IMAGE",
                        message = "Soal impor AI hanya menerima soal teks tanpa gambar.",
                    ),
                )
                continue
            }

            // 3. App generates its own question ID (ignoring AI ID) and forces reviewed = false!
            validSeq++
            val generatedId = "$AI_PACK_PREFIX$slug-$nowEpochMs-${validSeq.toString().padStart(2, '0')}"
            val sanitized = rawItem.copy(
                id = generatedId,
                kind = "STATIC",
                reviewed = false,
            )

            val errors = QuestionValidator.validate(sanitized, seenIds, isExternalImport = true)
            if (errors.isNotEmpty()) {
                skipped++
                issues.addAll(errors)
                continue
            }

            seenIds.add(generatedId)
            valid.add(sanitized)
        }

        if (valid.isNotEmpty()) {
            val linter = QuestionLinter()
            for (q in valid) {
                issues.addAll(linter.lintQuestion(q))
            }
            issues.addAll(linter.finishPackLint(generatedPackId))
        }

        val packTitle = parsedPack.title.trim().takeIf { it.isNotBlank() }?.let { "AI: $it" } ?: defaultTitle
        return AiSanitizedPackResult(
            packId = generatedPackId,
            packTitle = packTitle,
            totalRead = parsedPack.questions.size,
            validQuestions = valid,
            skippedCount = skipped,
            issues = issues,
        )
    }

    fun isUnreviewedAiQuestion(packId: String, reviewed: Boolean): Boolean =
        packId.startsWith(AI_PACK_PREFIX) && !reviewed
}
