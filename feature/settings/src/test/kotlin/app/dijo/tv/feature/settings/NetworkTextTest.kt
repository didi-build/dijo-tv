package app.dijo.tv.feature.settings

import app.dijo.tv.core.model.UpdateStatus
import app.dijo.tv.core.network.Connectivity
import app.dijo.tv.core.network.NetworkKind
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** The Network page in every state: the canvas's online and offline, plus Limited and a rejected config. */
class NetworkTextTest {
    private val zone = ZoneId.of("America/Toronto")
    private val now = Instant.parse("2026-12-07T11:04:00Z") // 6:04 in Toronto
    private val at602 = Instant.parse("2026-12-07T11:02:00Z")

    private val online = NetworkUiState(
        connectivity = Connectivity.ONLINE,
        kind = NetworkKind.WIFI,
        offlineSince = null,
        configSynced = now.minus(Duration.ofMinutes(2)),
        configProblem = null,
        update = UpdateStatus.UpToDate(at602),
        weather = WeatherHealth.Fresh(at602),
    )
    private val offline = online.copy(
        connectivity = Connectivity.OFFLINE,
        offlineSince = now.minus(Duration.ofHours(3)),
        weather = WeatherHealth.Stale(Duration.ofHours(3)),
    )

    private fun rows(s: NetworkUiState) = NetworkText.rows(s, now, zone, use24Hour = false)

    @Test fun `online matches the canvas`() {
        assertEquals(
            listOf(
                StatusRow("Internet", "Wi-Fi", "Connected", Tone.OK),
                StatusRow("Home screen setup", "Synced 2 minutes ago", "Up to date", Tone.OK),
                StatusRow("Updates", "Checked today at 6:02", "Up to date", Tone.OK),
                StatusRow("Weather", "Updated at 6:02", "Fresh", Tone.OK),
            ),
            rows(online),
        )
        assertEquals("Everything is connected and up to date.", NetworkText.summary(online, rows(online)))
        assertEquals("Sync now", NetworkText.primaryButton(online))
    }

    @Test fun `offline matches the canvas`() {
        assertEquals(
            listOf(
                StatusRow("Internet", "Not connected · last online 3 hours ago", "Offline", Tone.IDLE),
                StatusRow("Home screen setup", "Using the saved copy", "Saved copy", Tone.IDLE),
                StatusRow("Updates", "Last checked today at 6:02", "Paused", Tone.IDLE),
                StatusRow("Weather", "Showing the last forecast", "3 h old", Tone.IDLE),
            ),
            rows(offline),
        )
        assertEquals("Try again", NetworkText.primaryButton(offline))
        assertEquals(
            "Your apps, inputs and favorites still work. Only the things below need the internet.",
            NetworkText.summary(offline, rows(offline)),
        )
    }

    @Test fun `GitHub not answering or a broken config file shows amber, and the summary says so`() {
        val limited = online.copy(connectivity = Connectivity.LIMITED, configProblem = ConfigProblem.UNREACHABLE)
        assertEquals(StatusRow("Home screen setup", "Can't reach GitHub · using the saved copy", "Saved copy", Tone.WARN), rows(limited)[1])
        assertEquals(
            "Your apps, inputs and favorites still work. Some things below can't update right now.",
            NetworkText.summary(limited, rows(limited)),
        )
        val rejected = online.copy(configProblem = ConfigProblem.REJECTED)
        assertEquals("Needs a fix", rows(rejected)[1].status)
        assertEquals(Tone.WARN, rows(rejected)[1].tone)
    }

    @Test fun `an update downloading or ready shows in the Updates row`() {
        assertEquals("Getting 1.1.0 ready · 64%", rows(online.copy(update = UpdateStatus.Downloading("1.1.0", 0.64f)))[2].detail)
        assertEquals(StatusRow("Updates", "1.1.0 is ready to install", "Ready", Tone.UPDATE), rows(online.copy(update = UpdateStatus.ReadyToInstall("1.1.0")))[2])
        assertEquals("Paused", rows(offline.copy(update = UpdateStatus.Downloading("1.1.0", 0.64f)))[2].status)
    }

    @Test fun `before the first sync and the first forecast`() {
        val fresh = online.copy(configSynced = null, update = UpdateStatus.UpToDate(null), weather = WeatherHealth.None, kind = NetworkKind.ETHERNET)
        val r = rows(fresh)
        assertEquals("Ethernet", r[0].detail)
        assertEquals("Checking GitHub…", r[1].detail)
        assertEquals("Not checked yet", r[2].detail)
        assertEquals(StatusRow("Weather", "No forecast to show yet", "Waiting", Tone.IDLE), r[3])
        assertEquals("Not connected", rows(offline.copy(offlineSince = null))[0].detail)
    }

    @Test fun `while syncing the button says so`() {
        assertEquals("Syncing…", NetworkText.primaryButton(online.copy(syncing = true)))
    }
}
