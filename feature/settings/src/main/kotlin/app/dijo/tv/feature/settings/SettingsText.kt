package app.dijo.tv.feature.settings

import app.dijo.tv.system.media.ProbeStep
import app.dijo.tv.data.weather.LocationProblem
import app.dijo.tv.data.weather.WeatherLocationState
import app.dijo.tv.core.model.UpdateStatus
import app.dijo.tv.core.network.Connectivity
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The Network card's status dot. */
enum class StatusDot { ONLINE, LIMITED, IDLE }

data class NetworkCardText(val title: String, val detail: String, val dot: StatusDot)

/** Why the last press on the Spotify probe did nothing. */
enum class SpotifyProbeNote { NO_ACCESS_PAGE, NO_SPOTIFY, NO_SESSION }

/** Words for the Settings sheet (canvas board "Settings sheet"). Pure, so tested without a TV. */
object SettingsText {
    fun networkCard(connectivity: Connectivity, lastSynced: Instant?, now: Instant): NetworkCardText {
        val synced = lastSynced?.let { ago(it, now) }
        return when (connectivity) {
            Connectivity.ONLINE ->
                NetworkCardText("Online", "Connected · " + (synced?.let { "synced $it" } ?: "not synced yet"), StatusDot.ONLINE)
            Connectivity.LIMITED ->
                NetworkCardText("Limited", "Can't reach GitHub · " + (synced?.let { "last synced $it" } ?: "not synced yet"), StatusDot.LIMITED)
            Connectivity.OFFLINE ->
                NetworkCardText("Offline", "Not connected · " + (synced?.let { "last synced $it" } ?: "not synced yet"), StatusDot.IDLE)
        }
    }

    /** Under "Developer mode" in About: what it does, and whether it is doing it. */
    fun developerMode(on: Boolean) =
        if (on) "On \u00B7 speed and memory show on Home" else "Off \u00B7 shows speed and memory on Home"

    /**
     * Under "Spotify probe" in About (Developer mode): what OK does next, after [note] about the last
     * press when it did not work. Without access and without a settings page for it, the adb command.
     */
    fun spotifyProbe(step: ProbeStep, note: SpotifyProbeNote?, grantCommand: String): String {
        val next = when (step) {
            ProbeStep.ALLOW -> if (note == SpotifyProbeNote.NO_ACCESS_PAGE) "No access page on this TV \u00B7 $grantCommand" else "Not allowed yet \u00B7 OK opens notification access"
            ProbeStep.OPEN_PLAYLIST -> "Spotify isn't playing \u00B7 OK opens a test playlist"
            ProbeStep.PLAY -> "Spotify is paused \u00B7 OK plays"
            ProbeStep.PAUSE -> "Spotify is playing \u00B7 OK pauses"
        }
        return when (note) {
            SpotifyProbeNote.NO_SPOTIFY -> "Spotify didn't open \u00B7 $next"
            SpotifyProbeNote.NO_SESSION -> "Spotify stopped sharing \u00B7 $next"
            SpotifyProbeNote.NO_ACCESS_PAGE, null -> next
        }
    }

    /** The Lo-fi music's credit. CC0 asks for none; it is a courtesy (design/lofi/music/SOURCE.md). */
    const val MUSIC_CREDIT = "Music: Still Life by Holizna (CC0)"

    /** "dijo-tv 1.0.0" above the footer line. */
    fun version(version: String) = "dijo-tv $version"

    /**
     * "BRAVIA K-55XR8B · Android TV 14 · device 4F2A": what support needs to know. The device code is
     * the start of a hash of the TV's Android ID, enough to tell two TVs apart without showing the ID.
     */
    fun deviceLine(model: String, release: String, androidId: String?): String {
        val parts = listOfNotNull(
            model.trim().ifEmpty { null },
            "Android TV ${release.trim()}".takeIf { release.isNotBlank() },
            androidId?.takeIf { it.isNotBlank() }?.let { "device ${deviceCode(it)}" },
        )
        return parts.joinToString(" \u00B7 ")
    }

    private fun deviceCode(androidId: String): String =
        MessageDigest.getInstance("SHA-256").digest(androidId.toByteArray()).take(2)
            .joinToString("") { "%02X".format(Locale.ROOT, it) }

    /** The line under the version while up to date: "Up to date · checked today at 6:02". */
    fun upToDate(status: UpdateStatus.UpToDate, offline: Boolean, now: Instant, zone: ZoneId, use24Hour: Boolean): String {
        val checked = status.lastChecked?.let { at(it, now, zone, use24Hour) }
        return when {
            offline -> "Offline" + (checked?.let { " · last checked $it" } ?: "")
            else -> "Up to date" + (checked?.let { " · checked $it" } ?: "")
        }
    }

    const val CHECKING = "Looking for a newer version…"

    fun downloadingTitle(version: String) = "Getting dijo-tv $version ready"
    fun percent(progress: Float) = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%"
    fun readyTitle(version: String) = "$version is ready to install"

    /** "just now", "1 minute ago", "2 minutes ago", "3 hours ago", "2 days ago". */
    fun ago(then: Instant, now: Instant): String {
        val age = maxOf(Duration.ZERO, Duration.between(then, now))
        return when {
            age < Duration.ofMinutes(1) -> "just now"
            age < Duration.ofHours(1) -> plural(age.toMinutes(), "minute") + " ago"
            age < Duration.ofDays(1) -> plural(age.toHours(), "hour") + " ago"
            else -> plural(age.toDays(), "day") + " ago"
        }
    }

    /** "today at 6:02", "yesterday at 21:40", "Dec 5 at 6:02". */
    fun at(then: Instant, now: Instant, zone: ZoneId, use24Hour: Boolean, locale: Locale = Locale.getDefault()): String {
        val t = then.atZone(zone)
        val days = Duration.between(t.toLocalDate().atStartOfDay(zone), now.atZone(zone).toLocalDate().atStartOfDay(zone)).toDays()
        val time = t.format(DateTimeFormatter.ofPattern(if (use24Hour) "H:mm" else "h:mm", locale))
        val day = when (days) {
            0L -> "today"
            1L -> "yesterday"
            else -> t.format(DateTimeFormatter.ofPattern("MMM d", locale))
        }
        return "$day at $time"
    }

    private fun plural(n: Long, unit: String) = if (n == 1L) "1 $unit" else "$n ${unit}s"

    /** The location row's second line: what the weather uses now, or what is in the way and how to fix it. */
    fun locationDetail(location: WeatherLocationState, configPlace: String): String = when {
        !location.useDevice -> "Off · weather for $configPlace"
        location.locating && location.device == null -> "Finding this TV…"
        location.device != null && location.problem != LocationProblem.NO_PERMISSION &&
            location.problem != LocationProblem.LOCATION_OFF -> "On · ${devicePlace(location)}"
        location.problem == LocationProblem.NO_PERMISSION -> "Needs permission · weather for $configPlace"
        location.problem == LocationProblem.LOCATION_OFF -> "Location is off on this TV · weather for $configPlace"
        location.device == null -> "Couldn't find this TV · weather for $configPlace"
        else -> "On · ${devicePlace(location)}"
    }

    /** Exactly what the weather uses: the area's name, or the rounded coordinates when the TV cannot name it. */
    private fun devicePlace(location: WeatherLocationState): String {
        location.place?.let { return "$it (approximate)" }
        val at = location.device ?: return "approximate"
        return String.format(Locale.ROOT, "near %.2f, %.2f", at.latitude, at.longitude)
    }
}
