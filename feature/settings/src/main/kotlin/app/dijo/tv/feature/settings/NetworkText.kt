package app.dijo.tv.feature.settings

import app.dijo.tv.core.model.UpdateStatus
import app.dijo.tv.core.network.Connectivity
import app.dijo.tv.core.network.NetworkKind
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Why the config on screen is not fresh from GitHub. */
enum class ConfigProblem {
    /** GitHub did not answer: the saved copy stays. */
    UNREACHABLE,

    /** GitHub answered with a file the app rejects: the last good copy stays until it is fixed. */
    REJECTED,
}

/** The weather row's three cases, from the offline rules in `:data:weather`. */
sealed interface WeatherHealth {
    data class Fresh(val updatedAt: Instant) : WeatherHealth
    data class Stale(val age: Duration) : WeatherHealth
    /** Nothing to show: no reading yet, or older than 12 h. */
    data object None : WeatherHealth
}

/** Everything the Network page shows (canvas boards "Settings › Network", online and offline). */
data class NetworkUiState(
    val connectivity: Connectivity,
    val kind: NetworkKind,
    val offlineSince: Instant?,
    val configSynced: Instant?,
    val configProblem: ConfigProblem?,
    val update: UpdateStatus,
    val weather: WeatherHealth,
    /** True while Sync now / Try again runs. */
    val syncing: Boolean = false,
)

/** Green when fine, grey when waiting or paused, amber when something needs a fix, blue for an update. */
enum class Tone { OK, IDLE, WARN, UPDATE }

data class StatusRow(val title: String, val detail: String, val status: String, val tone: Tone)

/** Words for the Network page. Pure, so every state is tested without a TV or a network. */
object NetworkText {
    /** The line under the title, from the [rows] it introduces. */
    fun summary(state: NetworkUiState, rows: List<StatusRow>): String {
        return when {
            state.connectivity == Connectivity.OFFLINE ->
                "Your apps, inputs and favorites still work. Only the things below need the internet."
            rows.all { it.tone == Tone.OK || it.tone == Tone.UPDATE } -> "Everything is connected and up to date."
            else -> "Your apps, inputs and favorites still work. Some things below can't update right now."
        }
    }

    fun primaryButton(state: NetworkUiState): String = when {
        state.syncing -> "Syncing…"
        state.connectivity == Connectivity.OFFLINE -> "Try again"
        else -> "Sync now"
    }

    fun rows(state: NetworkUiState, now: Instant, zone: ZoneId, use24Hour: Boolean): List<StatusRow> {
        val offline = state.connectivity == Connectivity.OFFLINE
        fun at(t: Instant) = SettingsText.at(t, now, zone, use24Hour)
        return listOf(
            internet(state, now),
            homeScreenSetup(state, offline, now),
            updates(state.update, offline, ::at),
            weather(state.weather, now, zone, use24Hour),
        )
    }

    private fun internet(state: NetworkUiState, now: Instant): StatusRow =
        if (state.connectivity == Connectivity.OFFLINE) {
            val since = state.offlineSince?.let { " · last online " + SettingsText.ago(it, now) } ?: ""
            StatusRow("Internet", "Not connected$since", "Offline", Tone.IDLE)
        } else {
            val via = when (state.kind) {
                NetworkKind.WIFI -> "Wi-Fi"
                NetworkKind.ETHERNET -> "Ethernet"
                NetworkKind.OTHER, NetworkKind.NONE -> "Connected"
            }
            StatusRow("Internet", via, "Connected", Tone.OK)
        }

    private fun homeScreenSetup(state: NetworkUiState, offline: Boolean, now: Instant): StatusRow {
        val title = "Home screen setup"
        val synced = state.configSynced
        return when {
            offline -> StatusRow(title, "Using the saved copy", "Saved copy", Tone.IDLE)
            state.configProblem == ConfigProblem.REJECTED ->
                StatusRow(title, "The file on GitHub has a problem · using the last good copy", "Needs a fix", Tone.WARN)
            state.configProblem == ConfigProblem.UNREACHABLE ->
                StatusRow(title, "Can't reach GitHub · using the saved copy", "Saved copy", Tone.WARN)
            synced == null -> StatusRow(title, "Checking GitHub…", "Checking", Tone.IDLE)
            else -> StatusRow(title, "Synced " + SettingsText.ago(synced, now), "Up to date", Tone.OK)
        }
    }

    private fun updates(update: UpdateStatus, offline: Boolean, at: (Instant) -> String): StatusRow {
        val title = "Updates"
        return when (update) {
            is UpdateStatus.ReadyToInstall -> StatusRow(title, "${update.version} is ready to install", "Ready", Tone.UPDATE)
            is UpdateStatus.Downloading ->
                if (offline) {
                    StatusRow(title, "Getting ${update.version} ready · continues when back online", "Paused", Tone.IDLE)
                } else {
                    StatusRow(title, "Getting ${update.version} ready · ${SettingsText.percent(update.progress)}", "Downloading", Tone.OK)
                }
            is UpdateStatus.UpToDate -> {
                val checked = update.lastChecked?.let(at)
                if (offline) {
                    StatusRow(title, checked?.let { "Last checked $it" } ?: "Not checked yet", "Paused", Tone.IDLE)
                } else {
                    StatusRow(title, checked?.let { "Checked $it" } ?: "Not checked yet", "Up to date", Tone.OK)
                }
            }
        }
    }

    private fun weather(weather: WeatherHealth, now: Instant, zone: ZoneId, use24Hour: Boolean): StatusRow = when (weather) {
        is WeatherHealth.Fresh -> {
            val at = SettingsText.at(weather.updatedAt, now, zone, use24Hour)
            StatusRow("Weather", "Updated " + at.removePrefix("today "), "Fresh", Tone.OK)
        }
        is WeatherHealth.Stale -> StatusRow("Weather", "Showing the last forecast", staleStatus(weather.age), Tone.IDLE)
        WeatherHealth.None -> StatusRow("Weather", "No forecast to show yet", "Waiting", Tone.IDLE)
    }

    /** "3 h old", or "40 min old" under an hour. */
    private fun staleStatus(age: Duration) = if (age < Duration.ofHours(1)) "${age.toMinutes()} min old" else "${age.toHours()} h old"
}
