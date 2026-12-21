package id.projectLatihan.skdmaster.data.config

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import id.projectLatihan.skdmaster.core.SkdConfig
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssetSkdConfigLoader @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val json: Json,
) {
    fun load(): SkdConfig {
        val raw = context.assets.open(CONFIG_PATH).bufferedReader().use { it.readText() }
        return json.decodeFromString(SkdConfig.serializer(), raw)
    }

    companion object {
        const val CONFIG_PATH = "config/skd_config.json"
    }
}
