package id.projectLatihan.skdmaster.data.repo

import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.data.db.PackEntity
import id.projectLatihan.skdmaster.data.db.QuestionEntity
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.data.pack.AssetPackBootstrap
import id.projectLatihan.skdmaster.domain.model.PackSummary
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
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

    override suspend fun markQuestionReportedWrong(questionId: String) {
        withContext(dispatchers.io) {
            database.questionDao().markReportedWrong(questionId)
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
    )
}
