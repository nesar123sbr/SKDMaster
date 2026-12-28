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
    val packId: String = "",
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
    val familyId: String = "",
    val conceptId: String = "",
    val sealedForTryOut: Boolean = false,
    val verificationLevel: String = "UNVERIFIED",
)

interface PackStorageTarget {
    suspend fun getExistingMeta(ids: List<String>): Map<String, ExistingQuestionMeta>
    suspend fun getOtherPackStaticFingerprints(excludePackId: String): Set<String> = emptySet()
    suspend fun deactivateMissingPackQuestions(packId: String, retainedIds: Set<String>) = Unit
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
 * streams JSON questions, validates, lints, deduplicates (incl. cross-pack C10),
 * refuses ID overwrites across packs, deactivates removed pack items,
 * flushes transactions per 500, and preserves reportedWrong + QuestionStat.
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
        val intraPackFingerprints = HashSet<String>()
        val issues = mutableListOf<ImportIssue>()
        val batchBuffer = mutableListOf<RawQuestionJson>()

        var knownPackId: String? = null
        var otherPackFingerprints: Set<String>? = null
        var totalRead = 0
        var validTotal = 0
        var insertedCount = 0
        var updatedCount = 0
        var unchangedCount = 0
        var skippedCount = 0
        var malformedCount = 0
        var warningCount = 0

        suspend fun loadOtherFingerprints(packId: String): Set<String> {
            return otherPackFingerprints ?: storage.getOtherPackStaticFingerprints(packId).also {
                otherPackFingerprints = it
            }
        }

        suspend fun flushBuffer(targetPackId: String) {
            if (batchBuffer.isEmpty()) return
            val existingById = storage.getExistingMeta(batchBuffer.map { it.id })
            val foreignFingerprints = loadOtherFingerprints(targetPackId)
            val toWrite = mutableListOf<PreparedQuestionWrite>()
            for (q in batchBuffer) {
                val payload = json.encodeToString(RawQuestionJson.serializer(), q)
                val contentHash = StableSeed.fnv1a64(payload).toULong().toString(16)
                val prev = existingById[q.id]
                // C10: Never silently overwrite a question belonging to a different pack!
                if (prev != null && prev.packId.isNotBlank() && prev.packId != targetPackId) {
                    skippedCount++
                    validTotal = (validTotal - 1).coerceAtLeast(0)
                    seenIds.remove(q.id)
                    if (issues.size < MAX_STORED_ISSUES) {
                        issues.add(
                            ImportIssue(
                                questionId = q.id,
                                severity = ImportIssueSeverity.ERROR,
                                code = "ID_COLLISION_OTHER_PACK",
                                message = "ID '${q.id}' sudah dipakai paket '${prev.packId}'; ditolak agar tidak menimpa diam-diam.",
                            ),
                        )
                    }
                    continue
                }
                // C10: Detect intra-pack & cross-pack static duplicates by canonical stem + passage + best options
                if (q.kind.equals("STATIC", ignoreCase = true)) {
                    val fp = staticCanonicalFingerprint(q)
                    if (prev == null && fp in foreignFingerprints) {
                        skippedCount++
                        validTotal = (validTotal - 1).coerceAtLeast(0)
                        seenIds.remove(q.id)
                        if (issues.size < MAX_STORED_ISSUES) {
                            issues.add(
                                ImportIssue(
                                    questionId = q.id,
                                    severity = ImportIssueSeverity.ERROR,
                                    code = "DUPLICATE_CROSS_PACK",
                                    message = "Soal '${q.id}' kembar dengan soal aktif di paket lain.",
                                ),
                            )
                        }
                        continue
                    }
                    if (!intraPackFingerprints.add(fp)) {
                        skippedCount++
                        validTotal = (validTotal - 1).coerceAtLeast(0)
                        seenIds.remove(q.id)
                        if (issues.size < MAX_STORED_ISSUES) {
                            issues.add(
                                ImportIssue(
                                    questionId = q.id,
                                    severity = ImportIssueSeverity.ERROR,
                                    code = "DUPLICATE_INTRA_PACK",
                                    message = "Soal '${q.id}' kembar dengan soal lain dalam paket yang sama.",
                                ),
                            )
                        }
                        continue
                    }
                }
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
                        familyId = q.familyId.ifBlank { q.id },
                        conceptId = q.conceptId.ifBlank { q.subCategory.trim().uppercase() },
                        sealedForTryOut = q.sealedForTryOut,
                        verificationLevel = q.verificationLevel.ifBlank { "UNVERIFIED" },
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
                    malformedCount++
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

        // C10: Deactivate questions of this pack that were removed from the updated pack file
        if (header.packId.isNotBlank() && totalRead > 0 && malformedCount == 0) {
            storage.deactivateMissingPackQuestions(header.packId, seenIds)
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
        private val PUNCT_REGEX = Regex("""[^\p{L}\p{N}\s]+""")
        private val WS_REGEX = Regex("""\s+""")

        fun staticCanonicalFingerprint(q: RawQuestionJson): String {
            fun norm(s: String?): String =
                WS_REGEX.replace(PUNCT_REGEX.replace(s.orEmpty().lowercase(), " "), " ").trim()
            val maxScore = q.options.maxOfOrNull { it.score } ?: 0
            val bestOpts = q.options
                .filter { it.score == maxScore }
                .map { norm(it.text) }
                .sorted()
                .joinToString("||")
            val rawKey = "${norm(q.stem)}|${norm(q.passage)}|$bestOpts"
            return StableSeed.fnv1a64(rawKey).toULong().toString(16).padStart(16, '0')
        }
    }
}
