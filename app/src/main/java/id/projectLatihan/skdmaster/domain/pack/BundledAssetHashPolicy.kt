package id.projectLatihan.skdmaster.domain.pack

import id.projectLatihan.skdmaster.core.StableSeed

/**
 * Pure-Kotlin helper determining whether a bundled asset pack can skip re-import on startup
 * when its raw content hash is unchanged and the pack record already exists in Room.
 */
object BundledAssetHashPolicy {

    fun computeContentHash(rawContent: String): String {
        val len = rawContent.length
        val h1 = StableSeed.fnv1a64(rawContent).toULong().toString(16).padStart(16, '0')
        val h2 = StableSeed.fnv1a64("$len|${rawContent.reversed()}").toULong().toString(16).padStart(16, '0')
        return "$h1$h2"
    }

    fun shouldSkipImport(
        currentHash: String,
        storedHash: String?,
        packExistsInDb: Boolean,
        forceReload: Boolean,
    ): Boolean {
        if (forceReload) return false
        if (!packExistsInDb) return false
        return storedHash != null && storedHash == currentHash
    }
}
