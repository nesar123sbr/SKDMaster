package id.projectLatihan.skdmaster.data.pack

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.data.db.LessonEntity
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.domain.model.LessonBlock
import id.projectLatihan.skdmaster.domain.model.LessonFileJson
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssetLessonBootstrap @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: SkdDatabase,
    private val json: Json,
    private val dispatchers: AppDispatchers,
) {
    private val mutex = Mutex()

    @Volatile
    private var initialized = false

    suspend fun ensureLoaded() {
        if (initialized) return
        mutex.withLock {
            if (initialized) return
            withContext(dispatchers.io) {
                val files = context.assets.list(LESSONS_DIR)
                    ?.filter { it.endsWith(".json") }
                    .orEmpty()
                    .sorted()
                val entities = mutableListOf<LessonEntity>()
                for (fileName in files) {
                    val raw = runCatching {
                        context.assets.open("$LESSONS_DIR/$fileName").bufferedReader().use { it.readText() }
                    }.getOrNull() ?: continue
                    val parsed = runCatching {
                        json.decodeFromString(LessonFileJson.serializer(), raw)
                    }.getOrNull() ?: continue
                    for (lesson in parsed.lessons) {
                        val cat = runCatching { TestCategory.valueOf(lesson.category.uppercase()) }.getOrNull()
                            ?: continue
                        val sub = SubCategory.fromCodeOrNull(lesson.subCategory) ?: continue
                        if (sub.category != cat) continue
                        entities.add(
                            LessonEntity(
                                lessonId = lesson.lessonId,
                                category = cat.name,
                                subCategory = sub.name,
                                title = lesson.title,
                                summary = lesson.summary,
                                orderIndex = lesson.orderIndex,
                                blocksJson = json.encodeToString(
                                    ListSerializer(LessonBlock.serializer()),
                                    lesson.blocks,
                                ),
                                reviewed = lesson.reviewed,
                            ),
                        )
                    }
                }
                if (entities.isNotEmpty()) {
                    database.lessonDao().upsertLessons(entities)
                    // Clean up obsolete 2024 subcategory lessons if present from an older install
                    database.openHelper.writableDatabase.execSQL(
                        "DELETE FROM lessons WHERE subCategory IN ('ANALOGI_KATA', 'KETIDAKSAMAAN_GAMBAR')",
                    )
                }
            }
            initialized = true
        }
    }

    companion object {
        const val LESSONS_DIR = "lessons"
    }
}
