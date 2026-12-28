package id.projectLatihan.skdmaster.data.repo

import androidx.room.withTransaction
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.data.db.ImportReportEntity
import id.projectLatihan.skdmaster.data.db.PackEntity
import id.projectLatihan.skdmaster.data.db.QuestionEntity
import id.projectLatihan.skdmaster.data.db.QuestionMetaRow
import id.projectLatihan.skdmaster.data.db.ReportedVariationEntity
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.data.pack.AssetPackBootstrap
import id.projectLatihan.skdmaster.domain.model.PackSummary
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.QuestionMeta
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ReportedVariationRecord
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.pack.ImportIssue
import id.projectLatihan.skdmaster.domain.pack.ImportReportSummary
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuestionRepositoryImpl @Inject constructor(
    private val database: SkdDatabase,
    private val bootstrap: AssetPackBootstrap,
    private val clock: AppClock,
    private val json: Json,
    private val dispatchers: AppDispatchers,
) : QuestionRepository {

    override suspend fun ensureBundledPacksLoaded() {
        bootstrap.ensureLoaded()
    }

    override fun observeActiveQuestionCount(): Flow<Int> =
        database.questionDao().observeActiveCount()

    override fun observeCategoryCounts(): Flow<Map<TestCategory, Int>> =
        database.questionDao().observeCategoryCounts().map { rows ->
            val result = mutableMapOf<TestCategory, Int>()
            TestCategory.entries.forEach { result[it] = 0 }
            rows.forEach { row ->
                runCatching { TestCategory.valueOf(row.category) }.getOrNull()?.let { cat ->
                    result[cat] = row.count
                }
            }
            result
        }

    override fun observePacks(): Flow<List<PackSummary>> =
        database.packDao().observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeImportReports(): Flow<List<ImportReportSummary>> =
        database.importReportDao().observeRecent().map { list -> list.map { it.toDomain(json) } }

    override suspend fun getEligibleQuestions(
        category: TestCategory?,
        subCategories: Set<SubCategory>,
        packId: String?,
        onlyReviewed: Boolean,
    ): List<StoredQuestion> = withContext(dispatchers.io) {
        val raw = when {
            packId != null -> database.questionDao().getActiveByPack(packId)
            category != null -> database.questionDao().getActiveByCategory(category.name)
            else -> database.questionDao().getAllActiveEligible()
        }
        raw.mapNotNull { it.toDomain(json) }
            .filter { q ->
                (category == null || q.category == category) &&
                    (subCategories.isEmpty() || q.subCategory in subCategories) &&
                    (!onlyReviewed || q.reviewed)
            }
    }

    override suspend fun getEligibleQuestionMetas(
        category: TestCategory?,
        subCategories: Set<SubCategory>,
        packId: String?,
        onlyReviewed: Boolean,
    ): List<QuestionMeta> = withContext(dispatchers.io) {
        val raw = when {
            packId != null -> database.questionDao().getActiveMetaByPack(packId)
            category != null -> database.questionDao().getActiveMetaByCategory(category.name)
            else -> database.questionDao().getAllActiveEligibleMeta()
        }
        raw.mapNotNull { it.toDomainMeta(json) }
            .filter { q ->
                (category == null || q.category == category) &&
                    (subCategories.isEmpty() || q.subCategory in subCategories) &&
                    (!onlyReviewed || q.reviewed)
            }
    }

    override suspend fun getQuestionsByIds(ids: List<String>): List<StoredQuestion> = withContext(dispatchers.io) {
        if (ids.isEmpty()) return@withContext emptyList()
        ids.distinct().chunked(500).flatMap { chunk ->
            database.questionDao().getByIds(chunk).mapNotNull { it.toDomain(json) }
        }
    }

    override suspend fun setPackActive(packId: String, active: Boolean) {
        withContext(dispatchers.io) {
            database.withTransaction {
                database.packDao().setActive(packId, active)
                database.questionDao().setPackQuestionsActive(packId, active)
            }
        }
    }

    override suspend fun deletePack(packId: String) {
        withContext(dispatchers.io) {
            database.withTransaction {
                database.questionDao().deleteByPack(packId)
                database.packDao().delete(packId)
            }
        }
    }

    override suspend fun markQuestionReportedWrong(questionId: String) {
        withContext(dispatchers.io) {
            database.questionDao().markReportedWrong(questionId)
        }
    }

    override suspend fun clearQuestionReportedWrong(questionId: String) {
        withContext(dispatchers.io) {
            database.questionDao().clearReportedWrong(questionId)
        }
    }

    override suspend fun getReportedWrongIds(): List<String> = withContext(dispatchers.io) {
        database.questionDao().getReportedWrongIds()
    }

    override suspend fun reportVariationWrong(resolved: ResolvedQuestion, snapshotJson: String, reason: String) {
        withContext(dispatchers.io) {
            val fingerprint = resolved.variationFingerprint()
            database.reportedVariationDao().upsert(
                ReportedVariationEntity(
                    fingerprint = fingerprint,
                    questionId = resolved.questionId,
                    kind = resolved.kind.name,
                    subCategory = resolved.subCategory.name,
                    snapshotJson = snapshotJson,
                    reportedAt = clock.nowEpochMs(),
                    reason = reason.trim(),
                ),
            )
        }
    }

    override suspend fun getReportedVariationFingerprints(): Set<String> = withContext(dispatchers.io) {
        database.reportedVariationDao().getAllFingerprints().toSet()
    }

    override suspend fun getReportedVariations(): List<ReportedVariationRecord> = withContext(dispatchers.io) {
        database.reportedVariationDao().getAll().mapNotNull { row ->
            val kind = runCatching { QuestionKind.valueOf(row.kind) }.getOrNull() ?: return@mapNotNull null
            val sub = SubCategory.fromCodeOrNull(row.subCategory) ?: return@mapNotNull null
            ReportedVariationRecord(
                fingerprint = row.fingerprint,
                questionId = row.questionId,
                kind = kind,
                subCategory = sub,
                snapshotJson = row.snapshotJson,
                reportedAt = row.reportedAt,
                reason = row.reason,
            )
        }
    }

    override suspend fun clearReportedVariation(fingerprint: String) {
        withContext(dispatchers.io) {
            database.reportedVariationDao().deleteByFingerprint(fingerprint)
        }
    }

    override fun observeUnreviewedAiQuestions(): Flow<List<StoredQuestion>> =
        database.questionDao().observeUnreviewedAiQuestions().map { rows ->
            rows.mapNotNull { it.toDomain(json) }
        }

    override suspend fun markQuestionReviewed(questionId: String) {
        withContext(dispatchers.io) {
            database.questionDao().markReviewed(questionId)
        }
    }

    override suspend fun getExistingStemSnippets(subCategory: SubCategory, limit: Int): List<String> =
        withContext(dispatchers.io) {
            database.questionDao()
                .getActiveBySubCategory(subCategory.name)
                .take(limit)
                .mapNotNull { entity ->
                    runCatching {
                        json.decodeFromString(RawQuestionJson.serializer(), entity.payloadJson).stem
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                }
        }
}

private fun PackEntity.toDomain(): PackSummary = PackSummary(
    packId = packId,
    title = title,
    version = version,
    source = source,
    questionCount = questionCount,
    importedAt = importedAt,
    active = active,
)

private fun ImportReportEntity.toDomain(json: Json): ImportReportSummary {
    val parsedIssues = runCatching {
        json.decodeFromString(ListSerializer(ImportIssue.serializer()), issuesJson)
    }.getOrDefault(emptyList())
    return ImportReportSummary(
        id = id,
        packId = packId,
        packTitle = packTitle,
        source = source,
        importedAt = importedAt,
        totalRead = totalRead,
        insertedCount = insertedCount,
        updatedCount = updatedCount,
        unchangedCount = unchangedCount,
        skippedCount = skippedCount,
        warningCount = warningCount,
        issues = parsedIssues,
    )
}

private fun QuestionMetaRow.toDomainMeta(json: Json): QuestionMeta? {
    val kindEnum = runCatching { QuestionKind.valueOf(kind) }.getOrNull() ?: return null
    val catEnum = runCatching { TestCategory.valueOf(category) }.getOrNull() ?: return null
    val subEnum = SubCategory.fromCodeOrNull(subCategory) ?: return null
    val parsedTags = runCatching {
        json.decodeFromString(ListSerializer(String.serializer()), tagsJson)
    }.getOrDefault(emptyList())
    return QuestionMeta(
        id = id,
        packId = packId,
        kind = kindEnum,
        category = catEnum,
        subCategory = subEnum,
        tags = parsedTags,
        difficulty = difficulty,
        contentHash = contentHash,
        reviewed = reviewed,
        active = active,
        reportedWrong = reportedWrong,
        familyId = familyId.ifBlank { id },
        conceptId = conceptId.ifBlank { subEnum.name },
        sealedForTryOut = sealedForTryOut,
        verificationLevel = verificationLevel,
    )
}

private fun QuestionEntity.toDomain(json: Json): StoredQuestion? {
    val kindEnum = runCatching { QuestionKind.valueOf(kind) }.getOrNull() ?: return null
    val catEnum = runCatching { TestCategory.valueOf(category) }.getOrNull() ?: return null
    val subEnum = SubCategory.fromCodeOrNull(subCategory) ?: return null
    val parsedTags = runCatching {
        json.decodeFromString(ListSerializer(String.serializer()), tagsJson)
    }.getOrDefault(emptyList())
    return StoredQuestion(
        id = id,
        packId = packId,
        kind = kindEnum,
        category = catEnum,
        subCategory = subEnum,
        tags = parsedTags,
        difficulty = difficulty,
        payloadJson = payloadJson,
        contentHash = contentHash,
        reviewed = reviewed,
        active = active,
        reportedWrong = reportedWrong,
        familyId = familyId.ifBlank { id },
        conceptId = conceptId.ifBlank { subEnum.name },
        sealedForTryOut = sealedForTryOut,
        verificationLevel = verificationLevel,
    )
}
