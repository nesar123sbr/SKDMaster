package id.projectLatihan.skdmaster.domain.pack

import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.InputStream

data class ExistingQuestionMeta(
    val id: String,
    val contentHash: String,
    val active: Boolean,
    val reportedWrong: Boolean,
)

data class PreparedQuestionWrite(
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
)

interface PackStorageTarget {
    suspend fun getExistingMeta(ids: List<String>): Map<String, ExistingQuestionMeta>
    suspend fun upsertQuestionBatch(batch: List<PreparedQuestionWrite>)
    suspend fun upsertPackMeta(
        packId: String,
        title: String,
        version: Int,
        source: String,
        questionCount: Int,
        importedAt: Long,
    )
    suspend fun saveImportReport(report: ImportReportSummary)
}

/**
 * Pure-Kotlin pack import pipeline:
 * streams JSON questions, validates, lints, deduplicates, flushes transactions per 500,
 * upserts only when contentHash changes, and preserves reportedWrong + QuestionStat.
 */
class PackImportProcessor(
    private val json: Json,
    private val clock: AppClock,
    private val batchSize: Int = DEFAULT_BATCH_SIZE,
    private val maxBytes: Long = StreamingPackReader.DEFAULT_MAX_BYTES,
) {
    suspend fun importFromStream(
        inputStream: InputStream,
        source: String,
        isExternalImport: Boolean,
        storage: PackStorageTarget,
        onProgress: ((readCount: Int) -> Unit)? = null,
    ): ImportReportSummary {
        val reader = StreamingPackReader(json = json, maxBytes = maxBytes)
        val linter = QuestionLinter()
        val seenIds = HashSet<String>()
        val issues = mutableListOf<ImportIssue>()
        val batchBuffer = mutableListOf<RawQuestionJson>()

        var knownPackId: String? = null
        var totalRead = 0
        var validTotal = 0
        var insertedCount = 0
        var updatedCount = 0
        var unchangedCount = 0
        var skippedCount = 0
        var warningCount = 0

        suspend fun flushBuffer(targetPackId: String) {
            if (batchBuffer.isEmpty()) return
            val existingById = storage.getExistingMeta(batchBuffer.map { it.id })
            val toWrite = mutableListOf<PreparedQuestionWrite>()
            for (q in batchBuffer) {
                val payload = json.encodeToString(RawQuestionJson.serializer(), q)
                val contentHash = StableSeed.fnv1a64(payload).toULong().toString(16)
                val prev = existingById[q.id]
                if (prev != null && prev.contentHash == contentHash) {
                    unchangedCount++
                    continue
                }
                if (prev == null) insertedCount++ else updatedCount++
                toWrite.add(
                    PreparedQuestionWrite(
                        id = q.id,
                        packId = targetPackId,
                        kind = q.kind.trim().uppercase(),
                        category = q.category.trim().uppercase(),
                        subCategory = q.subCategory.trim().uppercase(),
                        tagsJson = json.encodeToString(ListSerializer(String.serializer()), q.tags),
                        difficulty = q.difficulty.coerceIn(1, 3),
                        payloadJson = payload,
                        contentHash = contentHash,
                        reviewed = q.reviewed,
                        active = prev?.active ?: true,
                        reportedWrong = prev?.reportedWrong ?: false,
                    ),
                )
            }
            if (toWrite.isNotEmpty()) {
                storage.upsertQuestionBatch(toWrite)
            }
            batchBuffer.clear()
        }

        val header = reader.readStream(
            inputStream = inputStream,
            onHeaderField = { pid -> if (pid.isNotBlank()) knownPackId = pid },
        ) { event ->
            totalRead++
            when (event) {
                is StreamedQuestionEvent.Malformed -> {
                    skippedCount++
                    if (issues.size < MAX_STORED_ISSUES) {
                        issues.add(
                            ImportIssue(
                                questionId = "#${event.index}",
                                severity = ImportIssueSeverity.ERROR,
                                code = "MALFORMED_JSON",
                                message = event.reason,
                            ),
                        )
                    }
                }
                is StreamedQuestionEvent.Decoded -> {
                    val q = event.question
                    val errors = QuestionValidator.validate(q, seenIds, isExternalImport)
                    if (errors.isNotEmpty()) {
                        skippedCount++
                        for (err in errors) {
                            if (issues.size < MAX_STORED_ISSUES) issues.add(err)
                        }
                    } else {
                        seenIds.add(q.id)
                        validTotal++
                        val warnings = linter.lintQuestion(q)
                        warningCount += warnings.size
                        for (w in warnings) {
                            if (issues.size < MAX_STORED_ISSUES) issues.add(w)
                        }
                        batchBuffer.add(q)
                        val pid = knownPackId
                        if (pid != null && batchBuffer.size >= batchSize) {
                            flushBuffer(pid)
                        }
                    }
                }
            }
            if (totalRead % 100 == 0) {
                onProgress?.invoke(totalRead)
            }
        }

        while (batchBuffer.isNotEmpty()) {
            val slice = batchBuffer.take(batchSize)
            val remaining = batchBuffer.drop(batchSize)
            batchBuffer.clear()
            batchBuffer.addAll(slice)
            flushBuffer(header.packId)
            batchBuffer.addAll(remaining)
        }

        val packWarnings = linter.finishPackLint(header.packId)
        warningCount += packWarnings.size
        for (w in packWarnings) {
            if (issues.size < MAX_STORED_ISSUES) issues.add(w)
        }

        val now = clock.nowEpochMs()
        storage.upsertPackMeta(
            packId = header.packId,
            title = header.title,
            version = header.version,
            source = source,
            questionCount = validTotal,
            importedAt = now,
        )

        val reportId = "imp-$now-${StableSeed.fnv1a64("${header.packId}|$now|$source").toULong().toString(16)}"
        val report = ImportReportSummary(
            id = reportId,
            packId = header.packId,
            packTitle = header.title,
            source = source,
            importedAt = now,
            totalRead = totalRead,
            insertedCount = insertedCount,
            updatedCount = updatedCount,
            unchangedCount = unchangedCount,
            skippedCount = skippedCount,
            warningCount = warningCount,
            issues = issues,
        )
        storage.saveImportReport(report)
        return report
    }

    companion object {
        const val DEFAULT_BATCH_SIZE = 500
        const val MAX_STORED_ISSUES = 300
    }
}
