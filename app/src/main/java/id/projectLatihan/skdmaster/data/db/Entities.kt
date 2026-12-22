package id.projectLatihan.skdmaster.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "questions",
    indices = [
        Index(value = ["category", "subCategory", "active"]),
        Index(value = ["difficulty"]),
        Index(value = ["packId"]),
    ],
)
data class QuestionEntity(
    @PrimaryKey val id: String,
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
)

@Entity(tableName = "packs")
data class PackEntity(
    @PrimaryKey val packId: String,
    val title: String,
    val version: Int,
    val source: String,
    val questionCount: Int,
    val importedAt: Long,
    val active: Boolean,
)

@Entity(
    tableName = "lessons",
    indices = [Index(value = ["category", "subCategory"])],
)
data class LessonEntity(
    @PrimaryKey val lessonId: String,
    val category: String,
    val subCategory: String,
    val title: String,
    val summary: String,
    val orderIndex: Int,
    val blocksJson: String,
    val reviewed: Boolean,
)

@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val status: String,
    val scrollPos: Int,
    val completedAt: Long?,
)

@Entity(
    tableName = "attempts",
    indices = [Index(value = ["mode", "status"]), Index(value = ["startedAt"])],
)
data class AttemptEntity(
    @PrimaryKey val id: String,
    val mode: String,
    val title: String,
    val startedAt: Long,
    val endsAtEpochMs: Long?,
    val finishedAt: Long?,
    val status: String,
    val profile: String,
    val thresholdsJson: String,
    val scoreTwk: Int,
    val scoreTiu: Int,
    val scoreTkp: Int,
    val total: Int,
    val passed: Boolean,
    val currentPosition: Int,
    val packId: String? = null,
)

@Entity(
    tableName = "attempt_items",
    foreignKeys = [
        ForeignKey(
            entity = AttemptEntity::class,
            parentColumns = ["id"],
            childColumns = ["attemptId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["attemptId", "position"], unique = true),
        Index(value = ["questionId"]),
        Index(value = ["category", "subCategory"]),
    ],
)
data class AttemptItemEntity(
    @PrimaryKey val id: String,
    val attemptId: String,
    val position: Int,
    val questionId: String,
    val seed: Long,
    val resolvedJson: String,
    val selectedOptionId: String?,
    val scoreEarned: Int,
    val flagged: Boolean,
    val timeSpentMs: Long,
    val answeredAt: Long?,
    @ColumnInfo(defaultValue = "") val category: String = "",
    @ColumnInfo(defaultValue = "") val subCategory: String = "",
    @ColumnInfo(defaultValue = "5") val maxScore: Int = 5,
)

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["targetType", "targetId"], unique = true)],
)
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val targetType: String,
    val targetId: String,
    val createdAt: Long,
)

@Entity(tableName = "question_stats")
data class QuestionStatEntity(
    @PrimaryKey val questionId: String,
    val timesSeen: Int,
    val timesBest: Int,
    val lastSeenAt: Long,
    val lastWasWrong: Boolean,
    @ColumnInfo(defaultValue = "-1") val reviewStage: Int = -1,
)

@Entity(
    tableName = "import_reports",
    indices = [Index(value = ["importedAt"])],
)
data class ImportReportEntity(
    @PrimaryKey val id: String,
    val packId: String,
    val packTitle: String,
    val source: String,
    val importedAt: Long,
    val totalRead: Int,
    val insertedCount: Int,
    val updatedCount: Int,
    val unchangedCount: Int,
    val skippedCount: Int,
    val warningCount: Int,
    val issuesJson: String,
)

@Entity(
    tableName = "reported_variations",
    indices = [
        Index(value = ["questionId"]),
        Index(value = ["reportedAt"]),
    ],
)
data class ReportedVariationEntity(
    @PrimaryKey val fingerprint: String,
    val questionId: String,
    val kind: String,
    val subCategory: String,
    val snapshotJson: String,
    val reportedAt: Long,
)

@Entity(
    tableName = "question_deck_seen",
    primaryKeys = ["subCategory", "questionId"],
    indices = [Index(value = ["subCategory"])],
)
data class QuestionDeckSeenEntity(
    val subCategory: String,
    val questionId: String,
    val seenAt: Long,
)

@Entity(
    tableName = "seen_variations",
    indices = [
        Index(value = ["subCategory"]),
        Index(value = ["lastSessionSeq"]),
    ],
)
data class SeenVariationEntity(
    @PrimaryKey val fingerprint: String,
    val questionId: String,
    val subCategory: String,
    val lastSessionSeq: Int,
    val lastSeenAt: Long,
)
