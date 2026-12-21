package id.projectLatihan.skdmaster.data.pack

import android.content.Context
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.core.AppClock
import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.data.db.PackEntity
import id.projectLatihan.skdmaster.data.db.QuestionEntity
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.domain.model.PackFileJson
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssetPackBootstrap @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: SkdDatabase,
    private val json: Json,
    private val clock: AppClock,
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
                val files = context.assets.list(PACKS_DIR)?.filter { it.endsWith(".json") }.orEmpty().sorted()
                for (fileName in files) {
                    val rawText = runCatching {
                        context.assets.open("$PACKS_DIR/$fileName").bufferedReader().use { it.readText() }
                    }.getOrNull() ?: continue
                    importPackJson(rawText, source = "ASSET:$fileName")
                }
            }
            initialized = true
        }
    }

    private suspend fun importPackJson(rawText: String, source: String) {
        val pack = runCatching {
            json.decodeFromString(PackFileJson.serializer(), rawText)
        }.getOrNull() ?: return

        val existingPack = database.packDao().getById(pack.packId)
        val validQuestions = pack.questions.filter { isBasicValid(it) }
        if (existingPack != null && existingPack.version == pack.version && existingPack.questionCount == validQuestions.size) {
            return
        }

        val now = clock.nowEpochMs()
        val questionDao = database.questionDao()
        val packDao = database.packDao()
        val chunks = validQuestions.chunked(BATCH_SIZE)

        for (chunk in chunks) {
            val ids = chunk.map { it.id }
            val existingById = questionDao.getByIds(ids).associateBy { it.id }
            val entities = chunk.map { q ->
                val payload = json.encodeToString(RawQuestionJson.serializer(), q)
                val hash = StableSeed.fnv1a64(payload).toULong().toString(16)
                val prev = existingById[q.id]
                QuestionEntity(
                    id = q.id,
                    packId = pack.packId,
                    kind = q.kind.uppercase(),
                    category = q.category.uppercase(),
                    subCategory = q.subCategory.uppercase(),
                    tagsJson = json.encodeToString(ListSerializer(String.serializer()), q.tags),
                    difficulty = q.difficulty.coerceIn(1, 3),
                    payloadJson = payload,
                    contentHash = hash,
                    reviewed = q.reviewed,
                    active = prev?.active ?: true,
                    reportedWrong = prev?.reportedWrong ?: false,
                )
            }
            database.withTransaction {
                questionDao.upsertAll(entities)
            }
        }

        packDao.upsert(
            PackEntity(
                packId = pack.packId,
                title = pack.title,
                version = pack.version,
                source = source,
                questionCount = validQuestions.size,
                importedAt = now,
                active = existingPack?.active ?: true,
            ),
        )
    }

    private fun isBasicValid(q: RawQuestionJson): Boolean {
        val cat = runCatching { TestCategory.valueOf(q.category.trim().uppercase()) }.getOrNull() ?: return false
        val sub = SubCategory.fromCodeOrNull(q.subCategory) ?: return false
        if (sub.category != cat) return false
        if (q.id.isBlank() || q.explanation.isBlank()) return false
        if (q.kind.equals("STATIC", ignoreCase = true)) {
            if (q.stem.isNullOrBlank() && q.stemVariants.isEmpty()) return false
            val validSize = q.options.size == 5 || (sub == SubCategory.PERBANDINGAN_KUANTITATIF && q.options.size == 4)
            if (!validSize) return false
            val texts = q.options.map { it.text.trim() }
            if (texts.any { it.isEmpty() } || texts.toSet().size != texts.size) return false
            if (cat == TestCategory.TKP) {
                if (q.options.map { it.score }.sorted() != listOf(1, 2, 3, 4, 5)) return false
            } else {
                val fives = q.options.count { it.score == 5 }
                val zeros = q.options.count { it.score == 0 }
                if (fives != 1 || zeros != q.options.size - 1) return false
            }
        }
        return true
    }

    companion object {
        const val PACKS_DIR = "packs"
        const val BATCH_SIZE = 500
    }
}
