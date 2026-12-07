package app.dijo.tv.data.config

import java.io.File

/** The last good config fetched from GitHub, and its ETag. */
data class CachedConfig(val text: String, val etag: String?)

interface ConfigCache {
    fun read(): CachedConfig?
    fun write(config: CachedConfig)
}

/**
 * Two small files in the app's private storage. Writes go to a temporary file first and are then
 * renamed, so a power cut mid-write leaves the previous config intact.
 */
class FileConfigCache(private val dir: File) : ConfigCache {
    private val configFile get() = File(dir, "config.json")
    private val etagFile get() = File(dir, "config.etag")

    override fun read(): CachedConfig? {
        if (!configFile.exists()) return null
        return CachedConfig(configFile.readText(), etagFile.takeIf { it.exists() }?.readText()?.ifBlank { null })
    }

    override fun write(config: CachedConfig) {
        dir.mkdirs()
        // The ETag goes first: a crash between the two writes leaves an older body with a newer ETag,
        // which at worst means one extra full download, never a config the server did not send.
        if (config.etag != null) etagFile.writeAtomically(config.etag) else etagFile.delete()
        configFile.writeAtomically(config.text)
    }

    private fun File.writeAtomically(text: String) {
        val tmp = File(parentFile, "$name.tmp")
        tmp.writeText(text)
        check(tmp.renameTo(this)) { "Could not replace $name" }
    }
}
