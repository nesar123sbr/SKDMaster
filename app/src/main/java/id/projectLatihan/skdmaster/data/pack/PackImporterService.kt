package id.projectLatihan.skdmaster.data.pack

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.data.db.ImportReportEntity
import id.projectLatihan.skdmaster.data.db.PackEntity
import id.projectLatihan.skdmaster.data.db.QuestionEntity
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.pack.AiQuestionProcessor
import id.projectLatihan.skdmaster.domain.pack.ExistingQuestionMeta
import id.projectLatihan.skdmaster.domain.pack.ImportIssue
import id.projectLatihan.skdmaster.domain.pack.ImportIssueSeverity
import id.projectLatihan.skdmaster.domain.pack.ImportReportSummary
import id.projectLatihan.skdmaster.domain.pack.PackImportProcessor
import id.projectLatihan.skdmaster.domain.pack.PackStorageTarget
import id.projectLatihan.skdmaster.domain.pack.PreparedQuestionWrite
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PackImporterService @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: SkdDatabase,
    private val json: Json,
    private val clock: AppClock,
    private val dispatchers: AppDispatchers,
) {
    private val processor = PackImportProcessor(json = json, clock = clock)

    suspend fun importFromUri(
        uri: Uri,
        displayName: String,
        onProgress: ((Int) -> Unit)? = null,
    ): ImportReportSummary = withContext(dispatchers.io) {
        val stream = context.contentResolver.openInputStream(uri)
            ?: return@withContext saveFatalReport(
                source = "SAF:$displayName",
                message = "Tidak dapat membuka berkas dari penyimpanan.",
            )
        stream.use { input ->
            importStreamSafely(
                inputStream = input,
                source = "SAF:$displayName",
                isExternalImport = true,
                onProgress = onProgress,
            )
        }
    }

    suspend fun importFromAsset(
        assetPath: String,
        onProgress: ((Int) -> Unit)? = null,
    ): ImportReportSummary = withContext(dispatchers.io) {
        context.assets.open(assetPath).use { input ->
            importStreamSafely(
                inputStream = input,
                source = "ASSET:$assetPath",
                isExternalImport = false,
                onProgress = onProgress,
            )
        }
    }

    suspend fun loadAiPromptTemplate(): String = withContext(dispatchers.io) {
        context.assets.open("prompts/ai_question_prompt_template.txt")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
    }

    suspend fun importAiPastedJson(
        rawPastedText: String,
        selectedSubCategory: SubCategory,
    ): ImportReportSummary = withContext(dispatchers.io) {
        val now = clock.nowEpochMs()
        val parsed = AiQuestionProcessor.parseAndSanitize(
            rawPastedText = rawPastedText,
            selectedSubCategory = selectedSubCategory,
            nowEpochMs = now,
            json = json,
        )
        val storage = RoomPackStorageTarget()
        val insertedAi = mutableListOf<PreparedQuestionWrite>()
        val aiIssues = parsed.issues.toMutableList()
        var aiSkipped = parsed.skippedCount
        if (parsed.validQuestions.isNotEmpty()) {
            val existingById = storage.getExistingMeta(parsed.validQuestions.map { it.id })
            val foreignFingerprints = storage.getOtherPackStaticFingerprints(parsed.packId)
            for (q in parsed.validQuestions) {
                val prev = existingById[q.id]
                if (prev != null && prev.packId != parsed.packId) {
                    aiSkipped++
                    aiIssues.add(
                        ImportIssue(
                            questionId = q.id,
                            severity = ImportIssueSeverity.ERROR,
                            code = "ID_COLLISION_OTHER_PACK",
                            message = "ID '${q.id}' sudah dipakai paket '${prev.packId}'.",
                        ),
                    )
                    continue
                }
                if (PackImportProcessor.staticCanonicalFingerprint(q) in foreignFingerprints) {
                    aiSkipped++
                    aiIssues.add(
                        ImportIssue(
                            questionId = q.id,
                            severity = ImportIssueSeverity.ERROR,
                            code = "DUPLICATE_CROSS_PACK",
                            message = "Soal AI '${q.id}' kembar dengan soal aktif di paket lain.",
                        ),
                    )
                    continue
                }
                val payload = json.encodeToString(RawQuestionJson.serializer(), q)
                val hash = StableSeed.fnv1a64(payload).toULong().toString(16).padStart(16, '0')
                insertedAi.add(
                    PreparedQuestionWrite(
                        id = q.id,
                        packId = parsed.packId,
                        kind = q.kind,
                        category = q.category,
                        subCategory = q.subCategory,
                        tagsJson = json.encodeToString(ListSerializer(String.serializer()), q.tags),
                        difficulty = q.difficulty.coerceIn(1, 3),
                        payloadJson = payload,
                        contentHash = hash,
                        reviewed = false, // Always forced false until user taps "Sudah kucek"
                        active = true,
                        reportedWrong = false,
                        familyId = q.familyId.ifBlank { q.id },
                        conceptId = q.conceptId.ifBlank { q.subCategory },
                        sealedForTryOut = q.sealedForTryOut,
                        verificationLevel = "UNVERIFIED",
                    ),
                )
            }
            if (insertedAi.isNotEmpty()) {
                storage.upsertQuestionBatch(insertedAi)
                storage.upsertPackMeta(
                    packId = parsed.packId,
                    title = parsed.packTitle,
                    version = 1,
                    source = "AI_PASTE",
                    questionCount = insertedAi.size,
                    importedAt = now,
                )
            }
        }
        val report = ImportReportSummary(
            id = "imp-ai-$now",
            packId = parsed.packId,
            packTitle = parsed.packTitle,
            source = "AI_PASTE:${selectedSubCategory.name}",
            importedAt = now,
            totalRead = parsed.totalRead,
            insertedCount = insertedAi.size,
            updatedCount = 0,
            unchangedCount = 0,
            skippedCount = aiSkipped,
            warningCount = parsed.warningCount,
            issues = aiIssues.take(300),
        )
        storage.saveImportReport(report)
        report
    }

    private suspend fun importStreamSafely(
        inputStream: InputStream,
        source: String,
        isExternalImport: Boolean,
        onProgress: ((Int) -> Unit)?,
    ): ImportReportSummary {
        return runCatching {
            processor.importFromStream(
                inputStream = inputStream,
                source = source,
                isExternalImport = isExternalImport,
                storage = RoomPackStorageTarget(),
                onProgress = onProgress,
            )
        }.getOrElse { err ->
            saveFatalReport(
                source = source,
                message = err.message ?: "Format berkas pack JSON tidak dapat dibaca.",
            )
        }
    }

    private suspend fun saveFatalReport(source: String, message: String): ImportReportSummary {
        val now = clock.nowEpochMs()
        val report = ImportReportSummary(
            id = "imp-err-$now",
            packId = "gagal",
            packTitle = source,
            source = source,
            importedAt = now,
            totalRead = 0,
            insertedCount = 0,
            updatedCount = 0,
            unchangedCount = 0,
            skippedCount = 0,
            warningCount = 0,
            issues = listOf(
                ImportIssue(
                    questionId = "PACK",
                    severity = ImportIssueSeverity.ERROR,
                    code = "PACK_PARSE_ERROR",
                    message = message,
                ),
            ),
        )
        RoomPackStorageTarget().saveImportReport(report)
        return report
    }

    private inner class RoomPackStorageTarget : PackStorageTarget {
        override suspend fun getExistingMeta(ids: List<String>): Map<String, ExistingQuestionMeta> {
            return database.questionDao().getByIds(ids).associate { entity ->
                entity.id to ExistingQuestionMeta(
                    id = entity.id,
                    contentHash = entity.contentHash,
                    active = entity.active,
                    reportedWrong = entity.reportedWrong,
                    packId = entity.packId,
                )
            }
        }

        override suspend fun getOtherPackStaticFingerprints(excludePackId: String): Set<String> {
            val others = database.questionDao().getActiveStaticExcludingPack(excludePackId)
            val result = HashSet<String>(others.size)
            for (entity in others) {
                runCatching {
                    json.decodeFromString(RawQuestionJson.serializer(), entity.payloadJson)
                }.getOrNull()?.let { raw ->
                    result.add(PackImportProcessor.staticCanonicalFingerprint(raw))
                }
            }
            return result
        }

        override suspend fun deactivateMissingPackQuestions(packId: String, retainedIds: Set<String>) {
            val activeIds = database.questionDao().getActiveIdsByPack(packId)
            val missing = activeIds.filter { it !in retainedIds }
            missing.chunked(500).forEach { chunk ->
                database.questionDao().deactivateByIds(chunk)
            }
        }

        override suspend fun upsertQuestionBatch(batch: List<PreparedQuestionWrite>) {
            val entities = batch.map { item ->
                QuestionEntity(
                    id = item.id,
                    packId = item.packId,
                    kind = item.kind,
                    category = item.category,
                    subCategory = item.subCategory,
                    tagsJson = item.tagsJson,
                    difficulty = item.difficulty,
                    payloadJson = item.payloadJson,
                    contentHash = item.contentHash,
                    reviewed = item.reviewed,
                    active = item.active,
                    reportedWrong = item.reportedWrong,
                    familyId = item.familyId,
                    conceptId = item.conceptId,
                    sealedForTryOut = item.sealedForTryOut,
                    verificationLevel = item.verificationLevel,
                )
            }
            database.withTransaction {
                database.questionDao().upsertAll(entities)
            }
        }

        override suspend fun upsertPackMeta(
            packId: String,
            title: String,
            version: Int,
            source: String,
            questionCount: Int,
            importedAt: Long,
        ) {
            val existing = database.packDao().getById(packId)
            database.packDao().upsert(
                PackEntity(
                    packId = packId,
                    title = title,
                    version = version,
                    source = source,
                    questionCount = questionCount,
                    importedAt = importedAt,
                    active = existing?.active ?: true,
                ),
            )
        }

        override suspend fun saveImportReport(report: ImportReportSummary) {
            database.importReportDao().insert(
                ImportReportEntity(
                    id = report.id,
                    packId = report.packId,
                    packTitle = report.packTitle,
                    source = report.source,
                    importedAt = report.importedAt,
                    totalRead = report.totalRead,
                    insertedCount = report.insertedCount,
                    updatedCount = report.updatedCount,
                    unchangedCount = report.unchangedCount,
                    skippedCount = report.skippedCount,
                    warningCount = report.warningCount,
                    issuesJson = json.encodeToString(ListSerializer(ImportIssue.serializer()), report.issues),
                ),
            )
        }
    }
}
