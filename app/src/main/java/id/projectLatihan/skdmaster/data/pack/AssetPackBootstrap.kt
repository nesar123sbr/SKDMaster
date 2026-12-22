package id.projectLatihan.skdmaster.data.pack

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.core.AppDispatchers
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.data.prefs.skdPreferencesDataStore
import id.projectLatihan.skdmaster.domain.pack.BundledAssetHashPolicy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssetPackBootstrap @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: SkdDatabase,
    private val packImporterService: PackImporterService,
    private val dispatchers: AppDispatchers,
) {
    private val mutex = Mutex()

    @Volatile
    private var initialized = false

    suspend fun ensureLoaded(forceReload: Boolean = false) {
        if (initialized && !forceReload) return
        mutex.withLock {
            if (initialized && !forceReload) return
            withContext(dispatchers.io) {
                val files = context.assets.list(PACKS_DIR)
                    ?.filter { it.endsWith(".json") }
                    .orEmpty()
                    .sorted()
                val prefs = context.skdPreferencesDataStore.data.first()
                for (fileName in files) {
                    val assetPath = "$PACKS_DIR/$fileName"
                    val rawText = context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val currentHash = BundledAssetHashPolicy.computeContentHash(rawText)
                    val hashKey = stringPreferencesKey("bundled_hash_$fileName")
                    val packIdKey = stringPreferencesKey("bundled_packid_$fileName")
                    val storedHash = prefs[hashKey]
                    val storedPackId = prefs[packIdKey]
                    val existsInDb = storedPackId != null && database.packDao().getById(storedPackId) != null

                    if (BundledAssetHashPolicy.shouldSkipImport(currentHash, storedHash, existsInDb, forceReload)) {
                        continue
                    }

                    val report = packImporterService.importFromAsset(assetPath)
                    context.skdPreferencesDataStore.edit { editPrefs ->
                        editPrefs[hashKey] = currentHash
                        editPrefs[packIdKey] = report.packId
                    }
                }
            }
            initialized = true
        }
    }

    companion object {
        const val PACKS_DIR = "packs"
    }
}
