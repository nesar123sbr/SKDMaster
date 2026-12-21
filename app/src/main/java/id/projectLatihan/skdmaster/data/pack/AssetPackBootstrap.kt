package id.projectLatihan.skdmaster.data.pack

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.core.AppDispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssetPackBootstrap @Inject constructor(
    @param:ApplicationContext private val context: Context,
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
                for (fileName in files) {
                    packImporterService.importFromAsset("$PACKS_DIR/$fileName")
                }
            }
            initialized = true
        }
    }

    companion object {
        const val PACKS_DIR = "packs"
    }
}
