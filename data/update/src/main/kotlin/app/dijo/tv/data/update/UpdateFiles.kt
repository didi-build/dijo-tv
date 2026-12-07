package app.dijo.tv.data.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.time.Instant

/** What survives a restart: when the last check succeeded, and a verified APK waiting to be installed. */
data class UpdateRecord(val lastChecked: Instant?, val ready: ReadyApk?)

/** A downloaded APK whose SHA-256 matched its manifest. */
data class ReadyApk(val versionCode: Long, val versionName: String, val sha256: String)

/**
 * The update folder in the app's private storage: `state.json`, `dijo-tv.apk` (verified) and
 * `dijo-tv.apk.part` (downloading). The APK only takes its final name after its checksum matched.
 */
class UpdateFiles(private val dir: File) {
    companion object {
        /** The folder the app and the install receivers share. */
        fun forApp(context: android.content.Context) = UpdateFiles(context.filesDir.resolve("updates"))

        /** Longer than any install takes, including a confirmation dialog left open for a while. */
        val INSTALL_WINDOW: java.time.Duration = java.time.Duration.ofMinutes(15)
    }

    val apk: File get() = File(dir, "dijo-tv.apk")
    val partial: File get() = File(dir, "dijo-tv.apk.part")
    private val state get() = File(dir, "state.json")
    private val installing get() = File(dir, "installing")

    fun read(): UpdateRecord {
        if (!state.exists()) return UpdateRecord(null, null)
        return try {
            json.decodeFromString<Stored>(state.readText()).toRecord()
        } catch (e: SerializationException) {
            UpdateRecord(null, null) // From another app version: check again from scratch.
        } catch (e: IllegalArgumentException) {
            UpdateRecord(null, null)
        }
    }

    fun write(record: UpdateRecord) {
        dir.mkdirs()
        val tmp = File(dir, "state.json.tmp")
        tmp.writeText(json.encodeToString(Stored.serializer(), Stored.from(record)))
        check(tmp.renameTo(state)) { "Could not replace state.json" }
    }

    /** Moves a verified download into place. */
    fun promotePartial() {
        apk.delete()
        check(partial.renameTo(apk)) { "Could not move the downloaded APK into place" }
    }

    /** Set just before Install hands the APK to Android, so the new version knows to reopen itself. */
    fun markInstalling(now: Instant) {
        dir.mkdirs()
        installing.writeText(now.toEpochMilli().toString())
    }

    /**
     * In the new version, right after an update: true when this app started it in the last
     * [INSTALL_WINDOW] (not, say, a developer's install days after a cancelled one). Clears the mark.
     */
    fun takeInstalling(now: Instant): Boolean {
        val started = installing.takeIf { it.exists() }?.readText()?.trim()?.toLongOrNull()
        installing.delete()
        return started != null && now.toEpochMilli() - started in 0..INSTALL_WINDOW.toMillis()
    }

    fun deleteApks() {
        partial.delete()
        apk.delete()
    }

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Stored(
        val lastCheckedEpochMs: Long? = null,
        val readyVersionCode: Long? = null,
        val readyVersionName: String? = null,
        val readySha256: String? = null,
    ) {
        fun toRecord() = UpdateRecord(
            lastChecked = lastCheckedEpochMs?.let(Instant::ofEpochMilli),
            ready = if (readyVersionCode != null && readyVersionName != null && readySha256 != null) {
                ReadyApk(readyVersionCode, readyVersionName, readySha256)
            } else {
                null
            },
        )

        companion object {
            fun from(r: UpdateRecord) = Stored(
                r.lastChecked?.toEpochMilli(), r.ready?.versionCode, r.ready?.versionName, r.ready?.sha256,
            )
        }
    }
}

/** Lower-case hex SHA-256 of the file's bytes. */
fun File.sha256Hex(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
}
