package id.projectLatihan.skdmaster.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class AnswerConfidence(val labelId: String) {
    YAKIN("Yakin"),
    RAGU("Ragu"),
    TEBAK("Tebak");

    companion object {
        fun fromNameOrNull(raw: String?): AnswerConfidence? =
            raw?.takeIf { it.isNotBlank() }?.let { code -> entries.firstOrNull { it.name == code } }
    }
}

@Serializable
enum class MistakeCause(val labelId: String) {
    BELUM_PAHAM("Belum paham"),
    SALAH_HITUNG("Salah hitung"),
    TERJEBAK("Terjebak"),
    KEHABISAN_WAKTU("Kehabisan waktu");

    companion object {
        fun fromNameOrNull(raw: String?): MistakeCause? =
            raw?.takeIf { it.isNotBlank() }?.let { code -> entries.firstOrNull { it.name == code } }
    }
}

data class MistakeEntryRecord(
    val attemptItemId: String,
    val questionId: String,
    val subCategory: SubCategory,
    val conceptId: String,
    val cause: MistakeCause?,
    val createdAt: Long,
    val resolved: Boolean,
    val stemPreview: String = "",
    val explanation: String = "",
    val scoreEarned: Int = 0,
    val maxScore: Int = 5,
    val lessonId: String? = null,
)
