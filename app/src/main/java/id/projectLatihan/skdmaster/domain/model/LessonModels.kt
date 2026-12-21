package id.projectLatihan.skdmaster.domain.model

import id.projectLatihan.skdmaster.domain.engine.figural.Figure
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class LessonStatus {
    NOT_STARTED,
    IN_PROGRESS,
    COMPLETED,
}

@Serializable
enum class CalloutKind {
    RUMUS,
    TIPS,
    JEBAKAN,
    INGAT,
}

@Serializable
sealed interface LessonBlock {
    @Serializable
    @SerialName("heading")
    data class Heading(
        val text: String,
        val level: Int = 2,
    ) : LessonBlock

    @Serializable
    @SerialName("paragraph")
    data class Paragraph(
        val text: String,
    ) : LessonBlock

    @Serializable
    @SerialName("bullets")
    data class Bullets(
        val items: List<String>,
    ) : LessonBlock

    @Serializable
    @SerialName("table")
    data class Table(
        val headers: List<String>,
        val rows: List<List<String>>,
    ) : LessonBlock

    @Serializable
    @SerialName("figure")
    data class FigureBlock(
        val caption: String,
        val figure: Figure,
    ) : LessonBlock

    @Serializable
    @SerialName("callout")
    data class Callout(
        val kind: CalloutKind,
        val title: String,
        val body: String,
    ) : LessonBlock

    @Serializable
    @SerialName("example")
    data class Example(
        val templateId: String,
        val title: String = "Contoh Dinamis",
    ) : LessonBlock

    @Serializable
    @SerialName("quiz")
    data class Quiz(
        val tags: List<String> = emptyList(),
        val subCategory: String? = null,
        val count: Int = 3,
        val title: String = "Mini-Kuis Pemahaman",
    ) : LessonBlock
}

@Serializable
data class LessonFileJson(
    val schemaVersion: Int = 1,
    val syllabus: String = "2026",
    val lessons: List<LessonJson> = emptyList(),
)

@Serializable
data class LessonJson(
    val lessonId: String,
    val category: String,
    val subCategory: String,
    val title: String,
    val summary: String,
    val orderIndex: Int,
    val reviewed: Boolean = false,
    val blocks: List<LessonBlock> = emptyList(),
)

data class LessonRecord(
    val lessonId: String,
    val category: TestCategory,
    val subCategory: SubCategory,
    val title: String,
    val summary: String,
    val orderIndex: Int,
    val blocks: List<LessonBlock>,
    val reviewed: Boolean,
)

data class LessonWithProgress(
    val lesson: LessonRecord,
    val status: LessonStatus,
    val scrollPos: Int,
    val completedAt: Long?,
    val isBookmarked: Boolean,
)
