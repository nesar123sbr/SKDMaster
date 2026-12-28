package id.projectLatihan.skdmaster.domain.model

import id.projectLatihan.skdmaster.core.StableSeed
import kotlinx.serialization.Serializable

@Serializable
enum class QuestionKind {
    STATIC,
    TEMPLATE,
    GENERATOR,
}

@Serializable
enum class AttemptMode {
    PRACTICE_TOPIC,
    PRACTICE_PACK,
    LIVE_TEST,
    MINI_QUIZ,
}

@Serializable
enum class AttemptStatus {
    IN_PROGRESS,
    COMPLETED,
    ABANDONED,
}

@Serializable
data class PackFileJson(
    val schemaVersion: Int = 1,
    val syllabus: String = "2026",
    val packId: String,
    val title: String,
    val version: Int = 1,
    val questions: List<RawQuestionJson> = emptyList(),
)

@Serializable
data class RawQuestionJson(
    val id: String,
    val kind: String = "STATIC",
    val category: String,
    val subCategory: String,
    val tags: List<String> = emptyList(),
    val difficulty: Int = 2,
    val passage: String? = null,
    val stem: String? = null,
    val stemVariants: List<String> = emptyList(),
    val stemImage: String? = null,
    val slots: Map<String, List<String>> = emptyMap(),
    val options: List<RawOptionJson> = emptyList(),
    val shuffleOptions: Boolean = true,
    val explanation: String = "",
    val sourceNote: String? = null,
    val reviewed: Boolean = false,
    // Template fields (used in Phase 4+)
    val params: Map<String, kotlinx.serialization.json.JsonObject> = emptyMap(),
    val derived: Map<String, String> = emptyMap(),
    val constraints: List<String> = emptyList(),
    val answer: kotlinx.serialization.json.JsonObject? = null,
    val distractors: List<kotlinx.serialization.json.JsonObject> = emptyList(),
    // Generator fields (used in Phase 4-6)
    val generator: String? = null,
    val config: kotlinx.serialization.json.JsonObject? = null,
    // V4 metadata (anti-repeat, sealed Try Out, honest verification labels)
    val familyId: String = "",
    val conceptId: String = "",
    val sealedForTryOut: Boolean = false,
    val verificationLevel: String = "UNVERIFIED",
    val sourceFile: String? = null,
    val sourceRef: String? = null,
    val sourceQuote: String? = null,
)

@Serializable
data class RawOptionJson(
    val id: String,
    val text: String,
    val score: Int,
    val image: String? = null,
    val pinned: Boolean = false,
)

@Serializable
data class ResolvedOption(
    val id: String,
    val text: String,
    val score: Int,
    val imageBase64: String? = null,
    val figureJson: String? = null,
)

@Serializable
data class ResolvedQuestion(
    val questionId: String,
    val kind: QuestionKind,
    val category: TestCategory,
    val subCategory: SubCategory,
    val difficulty: Int,
    val passage: String? = null,
    val stem: String,
    val stemImageBase64: String? = null,
    val figurePromptJson: String? = null,
    val options: List<ResolvedOption>,
    val explanation: String,
    val sourceNote: String? = null,
    val reviewed: Boolean = false,
    val legacySubCategoryLabel: String? = null,
    val verificationLevel: String = "UNVERIFIED",
    val familyId: String = "",
    val sourceRef: String? = null,
) {
    val displaySubCategoryTitle: String
        get() = legacySubCategoryLabel ?: subCategory.displayTitle

    val maxOptionScore: Int
        get() = options.maxOfOrNull { it.score } ?: 0

    fun scoreForOption(optionId: String?): Int {
        if (optionId == null) return 0
        return options.firstOrNull { it.id == optionId }?.score ?: 0
    }

    fun renderedDedupKey(): String = buildString {
        append(stem.trim().lowercase())
        append('|')
        append(passage.orEmpty().trim().lowercase())
        append('|')
        append(figurePromptJson.orEmpty())
        append('|')
        append(options.map { "${it.text.trim().lowercase()}:${it.figureJson.orEmpty()}" }.sorted().joinToString("||"))
    }

    /**
     * Stable FNV-1a 64-bit fingerprint of a resolved variation based on stem, passage,
     * figure prompt, and optimal answer(s), ignoring option ordering, punctuation, and
     * common substituted pool names ("ganti nama = sama" per TUGAS V4 Section 7).
     */
    fun variationFingerprint(): String {
        val maxScore = maxOptionScore
        val bestCanonical = options
            .filter { it.score == maxScore }
            .map { "${normalizeForFingerprint(it.text)}:${it.figureJson.orEmpty()}" }
            .sorted()
            .joinToString("||")
        val raw = buildString {
            append(normalizeForFingerprint(stem))
            append('|')
            append(normalizeForFingerprint(passage.orEmpty()))
            append('|')
            append(figurePromptJson.orEmpty())
            append('|')
            append(bestCanonical)
        }
        return StableSeed.fnv1a64(raw).toULong().toString(16).padStart(16, '0')
    }

    companion object {
        private val FP_PUNCT_RE = Regex("""[^\p{L}\p{N}\s]+""")
        private val FP_WS_RE = Regex("""\s+""")
        private val FP_NAME_RE = Regex(
            """\b(?:adi|agus|andi|ayu|bagas|bayu|bima|budi|cika|citra|dewi|dina|dini|eka|eko|fajar|farah|galih|gina|hadi|hana|hendra|indah|intan|joko|lestari|maya|nadia|nisa|putra|putri|raka|rani|reza|rina|rudi|sari|sinta|tari|teguh|tono|wati|yudi|yuni)\b""",
        )

        fun normalizeForFingerprint(text: String): String {
            val lowered = text.lowercase()
            val stripped = FP_PUNCT_RE.replace(lowered, " ")
            val namesNormalized = FP_NAME_RE.replace(stripped, "<nama>")
            return FP_WS_RE.replace(namesNormalized, " ").trim()
        }
    }
}

@Serializable
data class ReportedVariationRecord(
    val fingerprint: String,
    val questionId: String,
    val kind: QuestionKind,
    val subCategory: SubCategory,
    val snapshotJson: String,
    val reportedAt: Long,
    val reason: String = "",
)

@Serializable
data class ReportedVariationExportItem(
    val fingerprint: String,
    val questionId: String,
    val kind: String,
    val subCategory: String,
    val reportedAt: Long,
    val reason: String = "",
    val snapshot: ResolvedQuestion? = null,
)

@Serializable
data class ReportedWrongExportPayload(
    val reportedWrongQuestionIds: List<String>,
    val reportedWrongVariations: List<ReportedVariationExportItem> = emptyList(),
)

interface SelectableQuestion {
    val id: String
    val packId: String
    val kind: QuestionKind
    val category: TestCategory
    val subCategory: SubCategory
    val difficulty: Int
    val reviewed: Boolean
    val active: Boolean
    val reportedWrong: Boolean
    val familyId: String get() = id
    val conceptId: String get() = subCategory.name
    val sealedForTryOut: Boolean get() = false
    val verificationLevel: String get() = "UNVERIFIED"
}

data class QuestionMeta(
    override val id: String,
    override val packId: String,
    override val kind: QuestionKind,
    override val category: TestCategory,
    override val subCategory: SubCategory,
    val tags: List<String>,
    override val difficulty: Int,
    val contentHash: String,
    override val reviewed: Boolean,
    override val active: Boolean,
    override val reportedWrong: Boolean,
    override val familyId: String = id,
    override val conceptId: String = subCategory.name,
    override val sealedForTryOut: Boolean = false,
    override val verificationLevel: String = "UNVERIFIED",
) : SelectableQuestion

data class StoredQuestion(
    override val id: String,
    override val packId: String,
    override val kind: QuestionKind,
    override val category: TestCategory,
    override val subCategory: SubCategory,
    val tags: List<String>,
    override val difficulty: Int,
    val payloadJson: String,
    val contentHash: String,
    override val reviewed: Boolean,
    override val active: Boolean,
    override val reportedWrong: Boolean,
    override val familyId: String = id,
    override val conceptId: String = subCategory.name,
    override val sealedForTryOut: Boolean = false,
    override val verificationLevel: String = "UNVERIFIED",
) : SelectableQuestion

data class PackSummary(
    val packId: String,
    val title: String,
    val version: Int,
    val source: String,
    val questionCount: Int,
    val importedAt: Long,
    val active: Boolean,
)

data class AttemptRecord(
    val id: String,
    val mode: AttemptMode,
    val title: String,
    val startedAt: Long,
    val endsAtEpochMs: Long?,
    val finishedAt: Long?,
    val status: AttemptStatus,
    val profile: ThresholdProfile,
    val thresholdsJson: String,
    val scoreTwk: Int,
    val scoreTiu: Int,
    val scoreTkp: Int,
    val total: Int,
    val passed: Boolean,
    val currentPosition: Int,
    val isFullSkd: Boolean = false,
)

data class AttemptItemRecord(
    val id: String,
    val attemptId: String,
    val position: Int,
    val questionId: String,
    val seed: Long,
    val resolved: ResolvedQuestion,
    val selectedOptionId: String?,
    val scoreEarned: Int,
    val flagged: Boolean,
    val timeSpentMs: Long,
    val answeredAt: Long?,
    val confidence: String = "",
    val answerOrderIndex: Int = -1,
)
