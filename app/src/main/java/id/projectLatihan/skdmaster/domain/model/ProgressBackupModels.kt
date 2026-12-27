package id.projectLatihan.skdmaster.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupAttemptRecord(
    val id: String,
    val mode: String,
    val title: String,
    val startedAt: Long,
    val endsAtEpochMs: Long? = null,
    val finishedAt: Long? = null,
    val status: String,
    val profile: String,
    val thresholdsJson: String,
    val scoreTwk: Int,
    val scoreTiu: Int,
    val scoreTkp: Int,
    val total: Int,
    val passed: Boolean,
    val currentPosition: Int = 0,
    val packId: String? = null,
)

@Serializable
data class BackupAttemptItemRecord(
    val id: String,
    val attemptId: String,
    val position: Int,
    val questionId: String,
    val seed: Long,
    val resolvedJson: String,
    val selectedOptionId: String? = null,
    val scoreEarned: Int,
    val flagged: Boolean,
    val timeSpentMs: Long,
    val answeredAt: Long? = null,
    val category: String = "",
    val subCategory: String = "",
    val maxScore: Int = 5,
    val confidence: String = "",
    val answerOrderIndex: Int = -1,
)

@Serializable
data class BackupLessonProgressRecord(
    val lessonId: String,
    val status: String,
    val scrollPos: Int,
    val completedAt: Long? = null,
)

@Serializable
data class BackupBookmarkRecord(
    val id: String,
    val targetType: String,
    val targetId: String,
    val createdAt: Long,
)

@Serializable
data class BackupQuestionStatRecord(
    val questionId: String,
    val timesSeen: Int,
    val timesBest: Int,
    val lastSeenAt: Long,
    val lastWasWrong: Boolean,
    val reviewStage: Int = -1,
)

@Serializable
data class BackupDeckSeenRecord(
    val subCategory: String,
    val questionId: String,
    val seenAt: Long,
)

@Serializable
data class BackupSeenVariationRecord(
    val fingerprint: String,
    val questionId: String,
    val subCategory: String,
    val lastSessionSeq: Int,
    val lastSeenAt: Long,
)

@Serializable
data class BackupReportedVariationRecord(
    val fingerprint: String,
    val questionId: String,
    val kind: String,
    val subCategory: String,
    val snapshotJson: String,
    val reportedAt: Long,
    val reason: String = "",
)

@Serializable
data class BackupExposureRecord(
    val exposureKey: String,
    val questionId: String,
    val familyId: String = "",
    val conceptId: String = "",
    val kind: String,
    val subCategory: String,
    val displayedAt: Long,
    val attemptId: String,
    val mode: String,
)

@Serializable
data class BackupMistakeRecord(
    val attemptItemId: String,
    val questionId: String,
    val subCategory: String,
    val conceptId: String,
    val cause: String,
    val createdAt: Long,
    val resolved: Boolean = false,
)

@Serializable
data class BackupPackRecord(
    val packId: String,
    val title: String,
    val version: Int,
    val source: String,
    val questionCount: Int,
    val importedAt: Long,
    val active: Boolean = true,
)

@Serializable
data class BackupQuestionRecord(
    val id: String,
    val packId: String,
    val kind: String,
    val category: String,
    val subCategory: String,
    val tagsJson: String,
    val difficulty: Int,
    val payloadJson: String,
    val contentHash: String,
    val reviewed: Boolean,
    val active: Boolean,
    val reportedWrong: Boolean,
    val familyId: String = "",
    val conceptId: String = "",
    val sealedForTryOut: Boolean = false,
    val verificationLevel: String = "UNVERIFIED",
)

@Serializable
data class ProgressBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appId: String = "id.projectLatihan.skdmaster",
    val exportedAtEpochMs: Long,
    val preferences: UserPreferences = UserPreferences(),
    val attempts: List<BackupAttemptRecord> = emptyList(),
    val attemptItems: List<BackupAttemptItemRecord> = emptyList(),
    val lessonProgress: List<BackupLessonProgressRecord> = emptyList(),
    val bookmarks: List<BackupBookmarkRecord> = emptyList(),
    val questionStats: List<BackupQuestionStatRecord> = emptyList(),
    val deckSeen: List<BackupDeckSeenRecord> = emptyList(),
    val seenVariations: List<BackupSeenVariationRecord> = emptyList(),
    val reportedVariations: List<BackupReportedVariationRecord> = emptyList(),
    val reportedWrongQuestionIds: List<String> = emptyList(),
    val packs: List<BackupPackRecord> = emptyList(),
    val importedQuestions: List<BackupQuestionRecord> = emptyList(),
    val exposureLedger: List<BackupExposureRecord> = emptyList(),
    val mistakeEntries: List<BackupMistakeRecord> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

data class RestoreProgressSummary(
    val attemptsRestored: Int,
    val itemsRestored: Int,
    val lessonsRestored: Int,
    val bookmarksRestored: Int,
    val statsRestored: Int,
    val importedPacksRestored: Int = 0,
    val importedQuestionsRestored: Int = 0,
)

object ProgressBackupSerializer {

    const val MAX_BACKUP_CHARS = 25_000_000

    fun encode(payload: ProgressBackupPayload, json: Json): String =
        json.encodeToString(ProgressBackupPayload.serializer(), payload)

    fun decodeAndValidate(rawJson: String, json: Json): ProgressBackupPayload {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Berkas cadangan kosong." }
        require(trimmed.length <= MAX_BACKUP_CHARS) {
            "Ukuran berkas cadangan terlalu besar (>25 MB)."
        }
        val decoded = runCatching {
            json.decodeFromString(ProgressBackupPayload.serializer(), trimmed)
        }.getOrElse { err ->
            throw IllegalArgumentException(
                "Format JSON cadangan tidak valid: ${err.message ?: "kesalahan sintaks"}",
                err,
            )
        }
        require(decoded.schemaVersion in 1..ProgressBackupPayload.CURRENT_SCHEMA_VERSION) {
            "Versi cadangan (${decoded.schemaVersion}) tidak didukung aplikasi ini."
        }
        val validAttemptIds = decoded.attempts.map { it.id }.toHashSet()
        val safeItems = decoded.attemptItems.filter { it.attemptId in validAttemptIds }
        val validItemIds = safeItems.map { it.id }.toHashSet()
        val safeMistakes = decoded.mistakeEntries.filter { it.attemptItemId in validItemIds }
        val validPackIds = decoded.packs.map { it.packId }.toHashSet()
        val safeImportedQuestions = decoded.importedQuestions.filter {
            it.packId in validPackIds || it.packId.startsWith("ai-")
        }
        return decoded.copy(
            preferences = decoded.preferences.sanitized(),
            attemptItems = safeItems,
            mistakeEntries = safeMistakes,
            importedQuestions = safeImportedQuestions,
            reportedWrongQuestionIds = decoded.reportedWrongQuestionIds
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct(),
        )
    }
}
