package id.projectLatihan.skdmaster.data.repo

import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.data.db.BookmarkEntity
import id.projectLatihan.skdmaster.data.db.LessonEntity
import id.projectLatihan.skdmaster.data.db.LessonProgressEntity
import id.projectLatihan.skdmaster.data.db.QuestionEntity
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.data.pack.AssetLessonBootstrap
import id.projectLatihan.skdmaster.data.pack.AssetPackBootstrap
import id.projectLatihan.skdmaster.domain.engine.QuestionResolutionService
import id.projectLatihan.skdmaster.domain.model.LessonBlock
import id.projectLatihan.skdmaster.domain.model.LessonRecord
import id.projectLatihan.skdmaster.domain.model.LessonStatus
import id.projectLatihan.skdmaster.domain.model.LessonWithProgress
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.repo.BookmarkRepository
import id.projectLatihan.skdmaster.domain.repo.LessonRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BookmarkRepositoryImpl @Inject constructor(
    private val database: SkdDatabase,
    private val clock: AppClock,
    private val dispatchers: AppDispatchers,
) : BookmarkRepository {

    override fun observeBookmarkedIds(targetType: String): Flow<Set<String>> =
        database.bookmarkDao().observeTargetIds(targetType).map { it.toSet() }

    override suspend fun toggleBookmark(targetType: String, targetId: String) {
        withContext(dispatchers.io) {
            val dao = database.bookmarkDao()
            if (dao.exists(targetType, targetId)) {
                dao.delete(targetType, targetId)
            } else {
                dao.upsert(
                    BookmarkEntity(
                        id = "$targetType:$targetId",
                        targetType = targetType,
                        targetId = targetId,
                        createdAt = clock.nowEpochMs(),
                    ),
                )
            }
        }
    }
}

@Singleton
class LessonRepositoryImpl @Inject constructor(
    private val database: SkdDatabase,
    private val lessonBootstrap: AssetLessonBootstrap,
    private val packBootstrap: AssetPackBootstrap,
    private val resolutionService: QuestionResolutionService,
    private val bookmarkRepository: BookmarkRepository,
    private val clock: AppClock,
    private val json: Json,
    private val dispatchers: AppDispatchers,
) : LessonRepository {

    override suspend fun ensureBundledLessonsLoaded() {
        lessonBootstrap.ensureLoaded()
    }

    override fun observeLessonsWithProgress(): Flow<List<LessonWithProgress>> =
        combine(
            database.lessonDao().observeAllLessons(),
            database.lessonDao().observeAllProgress(),
            bookmarkRepository.observeBookmarkedIds(BOOKMARK_TYPE_LESSON),
        ) { lessons, progressList, bookmarks ->
            val progressMap = progressList.associateBy { it.lessonId }
            lessons.mapNotNull { entity ->
                val record = entity.toDomain(json) ?: return@mapNotNull null
                val prog = progressMap[entity.lessonId]
                LessonWithProgress(
                    lesson = record,
                    status = prog?.status?.let { runCatching { LessonStatus.valueOf(it) }.getOrNull() }
                        ?: LessonStatus.NOT_STARTED,
                    scrollPos = prog?.scrollPos ?: 0,
                    completedAt = prog?.completedAt,
                    isBookmarked = entity.lessonId in bookmarks,
                )
            }
        }

    override fun observeLesson(lessonId: String): Flow<LessonWithProgress?> =
        combine(
            database.lessonDao().observeLesson(lessonId),
            database.lessonDao().observeProgress(lessonId),
            bookmarkRepository.observeBookmarkedIds(BOOKMARK_TYPE_LESSON),
        ) { entity, prog, bookmarks ->
            val record = entity?.toDomain(json) ?: return@combine null
            LessonWithProgress(
                lesson = record,
                status = prog?.status?.let { runCatching { LessonStatus.valueOf(it) }.getOrNull() }
                    ?: LessonStatus.NOT_STARTED,
                scrollPos = prog?.scrollPos ?: 0,
                completedAt = prog?.completedAt,
                isBookmarked = lessonId in bookmarks,
            )
        }

    override suspend fun updateProgress(lessonId: String, scrollPos: Int, completed: Boolean) {
        withContext(dispatchers.io) {
            val prev = database.lessonDao().getProgress(lessonId)
            val alreadyCompleted = prev?.status == LessonStatus.COMPLETED.name
            val nextStatus = if (completed || alreadyCompleted) {
                LessonStatus.COMPLETED.name
            } else {
                LessonStatus.IN_PROGRESS.name
            }
            val completedAt = when {
                prev?.completedAt != null -> prev.completedAt
                completed -> clock.nowEpochMs()
                else -> null
            }
            database.lessonDao().upsertProgress(
                LessonProgressEntity(
                    lessonId = lessonId,
                    status = nextStatus,
                    scrollPos = scrollPos.coerceAtLeast(prev?.scrollPos ?: 0),
                    completedAt = completedAt,
                ),
            )
        }
    }

    override suspend fun toggleLessonBookmark(lessonId: String) {
        bookmarkRepository.toggleBookmark(BOOKMARK_TYPE_LESSON, lessonId)
    }

    override suspend fun resolveDynamicExample(questionId: String, variantIndex: Int): ResolvedQuestion? =
        withContext(dispatchers.io) {
            packBootstrap.ensureLoaded()
            val anchor = database.questionDao().getById(questionId) ?: return@withContext null
            val exposedKeys = database.exposureLedgerDao().getAllKeys().toSet()
            val exposedFamilyIds = database.exposureLedgerDao().getAllFamilyIds().toSet()
            val siblings = database.questionDao()
                .getActiveBySubCategory(anchor.subCategory)
                .filter { !it.sealedForTryOut && it.active && !it.reportedWrong }
                .mapNotNull { it.toStored(json) }
            val anchorStored = anchor.toStored(json)?.takeIf {
                it.active && !it.reportedWrong && !it.sealedForTryOut
            }
            val ordered = buildList {
                if (anchorStored != null) add(anchorStored)
                siblings.filter { it.id != anchorStored?.id }.forEach { add(it) }
            }
            if (ordered.isEmpty()) return@withContext null
            val startIdx = ((variantIndex % ordered.size) + ordered.size) % ordered.size
            for (offset in ordered.indices) {
                val chosen = ordered[(startIdx + offset) % ordered.size]
                if (chosen.kind == QuestionKind.STATIC) {
                    if ("STATIC:${chosen.id}" in exposedKeys) continue
                    if (chosen.familyId.isNotBlank() && chosen.familyId in exposedFamilyIds) continue
                }
                val maxSeedTries = if (chosen.kind == QuestionKind.STATIC) 1 else 32
                for (retry in 0 until maxSeedTries) {
                    val seed = StableSeed.questionSeed(chosen.id, "lesson-example", variantIndex + offset + retry * 97)
                    val resolved = resolutionService.resolve(chosen, seed) ?: continue
                    val fp = resolved.variationFingerprint()
                    val resolvedFamily = if (chosen.kind == QuestionKind.STATIC) {
                        resolved.familyId.ifBlank { chosen.familyId.ifBlank { chosen.id } }
                    } else {
                        resolved.familyId
                    }
                    if (chosen.kind != QuestionKind.STATIC) {
                        if ("VAR:$fp" in exposedKeys) continue
                        if (resolvedFamily.isNotBlank() && resolvedFamily in exposedFamilyIds) continue
                    }
                    val key = if (chosen.kind == QuestionKind.STATIC) "STATIC:${chosen.id}" else "VAR:$fp"
                    database.exposureLedgerDao().insertIgnore(
                        id.projectLatihan.skdmaster.data.db.ExposureLedgerEntity(
                            exposureKey = key,
                            questionId = chosen.id,
                            familyId = resolvedFamily,
                            conceptId = chosen.conceptId.ifBlank { chosen.subCategory.name },
                            kind = chosen.kind.name,
                            subCategory = chosen.subCategory.name,
                            displayedAt = clock.nowEpochMs(),
                            attemptId = "lesson-example",
                            mode = "LESSON_EXAMPLE",
                        ),
                    )
                    return@withContext resolved
                }
            }
            null
        }

    companion object {
        const val BOOKMARK_TYPE_LESSON = "LESSON"
        const val BOOKMARK_TYPE_QUESTION = "QUESTION"
    }
}

private fun LessonEntity.toDomain(json: Json): LessonRecord? {
    val cat = runCatching { TestCategory.valueOf(category) }.getOrNull() ?: return null
    val sub = SubCategory.fromCodeOrNull(subCategory) ?: return null
    val blocks = runCatching {
        json.decodeFromString(ListSerializer(LessonBlock.serializer()), blocksJson)
    }.getOrDefault(emptyList())
    return LessonRecord(
        lessonId = lessonId,
        category = cat,
        subCategory = sub,
        title = title,
        summary = summary,
        orderIndex = orderIndex,
        blocks = blocks,
        reviewed = reviewed,
    )
}

private fun QuestionEntity.toStored(json: Json): StoredQuestion? {
    val kindEnum = runCatching { QuestionKind.valueOf(kind) }.getOrNull() ?: return null
    val catEnum = runCatching { TestCategory.valueOf(category) }.getOrNull() ?: return null
    val subEnum = SubCategory.fromCodeOrNull(subCategory) ?: return null
    val tags = runCatching {
        json.decodeFromString(ListSerializer(String.serializer()), tagsJson)
    }.getOrDefault(emptyList())
    return StoredQuestion(
        id = id,
        packId = packId,
        kind = kindEnum,
        category = catEnum,
        subCategory = subEnum,
        tags = tags,
        difficulty = difficulty,
        payloadJson = payloadJson,
        contentHash = contentHash,
        reviewed = reviewed,
        active = active,
        reportedWrong = reportedWrong,
        familyId = familyId,
        conceptId = conceptId,
        sealedForTryOut = sealedForTryOut,
        verificationLevel = verificationLevel,
    )
}
