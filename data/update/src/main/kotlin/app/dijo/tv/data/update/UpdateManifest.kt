package app.dijo.tv.data.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * `update.json` on the latest GitHub release (ARCHITECTURE.md 10.2). CI writes it (M6); the app only
 * reads it. [sha256] is lower-case hex.
 */
data class UpdateManifest(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val notes: String = "",
) {
    companion object {
        /** The manifest, or null when the file is not one the app can trust. */
        fun parse(body: String): UpdateManifest? {
            val wire = try {
                json.decodeFromString<Wire>(body)
            } catch (e: SerializationException) {
                return null
            } catch (e: IllegalArgumentException) {
                return null
            }
            val sha = wire.sha256.lowercase()
            return when {
                wire.versionCode <= 0 -> null
                wire.versionName.isBlank() -> null
                !wire.apkUrl.startsWith("https://") -> null
                !SHA256_HEX.matches(sha) -> null
                else -> UpdateManifest(wire.versionCode, wire.versionName, wire.apkUrl, sha, wire.notes)
            }
        }

        private val SHA256_HEX = Regex("[0-9a-f]{64}")
        private val json = Json { ignoreUnknownKeys = true }
    }

    @Serializable
    private data class Wire(
        val versionCode: Long,
        val versionName: String,
        val apkUrl: String,
        val sha256: String,
        val notes: String = "",
    )
}
