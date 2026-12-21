package id.projectLatihan.skdmaster.domain.pack

import kotlinx.serialization.Serializable

@Serializable
enum class ImportIssueSeverity {
    ERROR,
    WARNING,
}

@Serializable
data class ImportIssue(
    val questionId: String,
    val severity: ImportIssueSeverity,
    val code: String,
    val message: String,
)

@Serializable
data class ImportReportSummary(
    val id: String,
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
    val issues: List<ImportIssue>,
)
