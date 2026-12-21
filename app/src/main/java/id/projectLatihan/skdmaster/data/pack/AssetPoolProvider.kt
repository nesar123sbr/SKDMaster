package id.projectLatihan.skdmaster.data.pack

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.domain.engine.PoolProvider
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssetPoolProvider @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val json: Json,
) : PoolProvider {

    private val pools: Map<String, List<String>> by lazy {
        runCatching {
            val raw = context.assets.open(POOLS_PATH).bufferedReader().use { it.readText() }
            json.decodeFromString(
                MapSerializer(String.serializer(), ListSerializer(String.serializer())),
                raw,
            )
        }.getOrDefault(emptyMap())
    }

    override fun getPool(name: String): List<String> = pools[name].orEmpty()

    companion object {
        const val POOLS_PATH = "pools/pools.json"
    }
}
