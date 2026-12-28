package id.projectLatihan.skdmaster.data.repo

import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.data.db.MistakeEntryEntity
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.domain.model.AnswerConfidence
import id.projectLatihan.skdmaster.domain.model.MistakeCause
import id.projectLatihan.skdmaster.domain.model.MistakeEntryRecord
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.repo.MistakeRepository
import id.projectLatihan.skdmaster.domain.scoring.FirstSeenAnswerSample
import id.projectLatihan.skdmaster.domain.scoring.MasteryCalculator
import id.projectLatihan.skdmaster.domain.scoring.MasteryMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MistakeRepositoryImpl @Inject constructor(
    private val database: SkdDatabase,
    private val json: Json,
    private val dispatchers: AppDispatchers,
) : MistakeRepository {

    override fun observeMistakes(): Flow<List<MistakeEntryRecord>> =
        combine(
            database.mistakeEntryDao().observeAll(),
            database.lessonDao().observeAllLessons(),
        ) { entries, lessons ->
            val lessonBySub = lessons.associate { it.subCategory to it.lessonId }
            val itemIds = entries.map { it.attemptItemId }.distinct()
            val itemsById = if (itemIds.isEmpty()) {
                emptyMap()
            } else {
                itemIds.chunked(500).flatMap { database.attemptDao().getItemsByIds(it) }.associateBy { it.id }
            }
            entries.mapNotNull { entity ->
                val sub = SubCategory.fromCodeOrNull(entity.subCategory) ?: return@mapNotNull null
                val item = itemsById[entity.attemptItemId]
                val resolved = item?.let {
                    runCatching { json.decodeFromString(ResolvedQuestion.serializer(), it.resolvedJson) }.getOrNull()
                }
                MistakeEntryRecord(
                    attemptItemId = entity.attemptItemId,
                    questionId = entity.questionId,
                    subCategory = sub,
                    conceptId = entity.conceptId,
                    cause = MistakeCause.fromNameOrNull(entity.cause),
                    createdAt = entity.createdAt,
                    resolved = entity.resolved,
                    stemPreview = resolved?.stem.orEmpty(),
                    explanation = resolved?.explanation.orEmpty(),
                    scoreEarned = item?.scoreEarned ?: 0,
                    maxScore = item?.maxScore ?: 5,
                    lessonId = lessonBySub[sub.name],
                )
            }
        }.flowOn(dispatchers.io)

    override suspend fun updateCause(attemptItemId: String, cause: MistakeCause) =
        withContext(dispatchers.io) {
            database.mistakeEntryDao().updateCause(attemptItemId, cause.name)
        }

    override suspend fun setResolved(attemptItemId: String, resolved: Boolean) =
        withContext(dispatchers.io) {
            database.mistakeEntryDao().setResolved(attemptItemId, resolved)
        }

    override suspend fun upsertMistake(
        attemptItemId: String,
        questionId: String,
        subCategory: SubCategory,
        conceptId: String,
        cause: MistakeCause?,
        createdAt: Long,
    ) = withContext(dispatchers.io) {
        database.mistakeEntryDao().upsert(
            MistakeEntryEntity(
                attemptItemId = attemptItemId,
                questionId = questionId,
                subCategory = subCategory.name,
                conceptId = conceptId,
                cause = cause?.name.orEmpty(),
                createdAt = createdAt,
                resolved = false,
            ),
        )
    }

    override fun observeMasteryMap(): Flow<MasteryMap> =
        database.attemptDao().observeAllAnsweredItems().map { rows ->
            val samples = rows.mapNotNull { row ->
                val cat = runCatching { TestCategory.valueOf(row.category) }.getOrNull() ?: return@mapNotNull null
                val sub = SubCategory.fromCodeOrNull(row.subCategory) ?: return@mapNotNull null
                val key = if (row.kind == "STATIC") {
                    "STATIC:${row.questionId}"
                } else {
                    val resolved = runCatching {
                        json.decodeFromString(ResolvedQuestion.serializer(), row.resolvedJson)
                    }.getOrNull()
                    resolved?.let { "VAR:${it.variationFingerprint()}" } ?: "VAR:${row.questionId}#${row.id}"
                }
                FirstSeenAnswerSample(
                    exposureKey = key,
                    category = cat,
                    subCategory = sub,
                    scoreEarned = row.scoreEarned,
                    maxScore = row.maxScore,
                    confidence = AnswerConfidence.fromNameOrNull(row.confidence),
                    answeredAtEpochMs = row.answeredAt ?: 0L,
                )
            }
            MasteryCalculator.calculate(samples)
        }.flowOn(dispatchers.io)
}
