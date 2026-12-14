package app.dijo.tv.feature.settings

import app.dijo.tv.core.model.UpdateStatus
import app.dijo.tv.core.network.Connectivity
import app.dijo.tv.system.media.ProbeStep
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** The Settings sheet's words, as on the canvas, plus the Limited state the canvas does not draw. */
class SettingsTextTest {
    private val zone = ZoneId.of("America/Toronto")
    private val now = Instant.parse("2026-12-07T11:04:00Z") // 6:04 in Toronto
    private val checked = Instant.parse("2026-12-07T11:02:00Z") // 6:02

    @Test fun `network card online, offline and limited`() {
        assertEquals(
            NetworkCardText("Online", "Connected · synced 2 minutes ago", StatusDot.ONLINE),
            SettingsText.networkCard(Connectivity.ONLINE, now.minus(Duration.ofMinutes(2)), now),
        )
        assertEquals(
            NetworkCardText("Offline", "Not connected · last synced 3 hours ago", StatusDot.IDLE),
            SettingsText.networkCard(Connectivity.OFFLINE, now.minus(Duration.ofHours(3)), now),
        )
        assertEquals(StatusDot.LIMITED, SettingsText.networkCard(Connectivity.LIMITED, null, now).dot)
        assertEquals("Can't reach GitHub · not synced yet", SettingsText.networkCard(Connectivity.LIMITED, null, now).detail)
    }

    @Test fun `ago counts minutes, hours and days, singular when one`() {
        assertEquals("just now", SettingsText.ago(now.minusSeconds(20), now))
        assertEquals("1 minute ago", SettingsText.ago(now.minusSeconds(60), now))
        assertEquals("1 hour ago", SettingsText.ago(now.minus(Duration.ofMinutes(90)), now))
        assertEquals("2 days ago", SettingsText.ago(now.minus(Duration.ofHours(50)), now))
        assertEquals("just now", SettingsText.ago(now.plusSeconds(300), now)) // clock set back
    }

    @Test fun `footer says when updates were last checked`() {
        val up = UpdateStatus.UpToDate(checked)
        assertEquals("Up to date · checked today at 6:02", SettingsText.upToDate(up, offline = false, now, zone, use24Hour = false))
        assertEquals("Offline · last checked today at 6:02", SettingsText.upToDate(up, offline = true, now, zone, use24Hour = false))
        assertEquals("Up to date", SettingsText.upToDate(UpdateStatus.UpToDate(null), offline = false, now, zone, use24Hour = false))
    }

    @Test fun `older checks say yesterday or the date`() {
        val yesterday = checked.minus(Duration.ofDays(1))
        assertEquals("yesterday at 6:02", SettingsText.at(yesterday, now, zone, use24Hour = false, Locale.CANADA))
        // Locale.US: JDK versions disagree on Canadian month abbreviations ("Dec" or "Dec.").
        assertEquals("Dec 5 at 18:02", SettingsText.at(checked.minus(Duration.ofDays(2)).plus(Duration.ofHours(12)), now, zone, use24Hour = true, Locale.US))
    }

    @Test fun `download progress and ready titles`() {
        assertEquals("Getting dijo-tv 1.1.0 ready", SettingsText.downloadingTitle("1.1.0"))
        assertEquals("64%", SettingsText.percent(0.64f))
        assertEquals("1.1.0 is ready to install", SettingsText.readyTitle("1.1.0"))
    }

    @Test fun `device line names the model, Android version and a short code for the TV`() {
        // SHA-256("abc123") starts 6ca1.
        assertEquals("BRAVIA K-55XR8B \u00B7 Android TV 14 \u00B7 device 6CA1", SettingsText.deviceLine("BRAVIA K-55XR8B", "14", "abc123"))
    }

    @Test fun `device line leaves out what the TV does not say`() {
        assertEquals("BRAVIA K-55XR8B \u00B7 Android TV 14", SettingsText.deviceLine("BRAVIA K-55XR8B", "14", null))
        assertEquals("Android TV 14", SettingsText.deviceLine(" ", "14", ""))
    }

    @Test fun `Spotify probe says what OK does next`() {
        val adb = "adb shell cmd notification allow_listener x/y"
        assertEquals("Not allowed yet \u00B7 OK opens notification access", SettingsText.spotifyProbe(ProbeStep.ALLOW, null, adb))
        assertEquals("No access page on this TV \u00B7 $adb", SettingsText.spotifyProbe(ProbeStep.ALLOW, SpotifyProbeNote.NO_ACCESS_PAGE, adb))
        assertEquals("Spotify isn't playing \u00B7 OK opens a test playlist", SettingsText.spotifyProbe(ProbeStep.OPEN_PLAYLIST, null, adb))
        assertEquals(
            "Spotify didn't open \u00B7 Spotify isn't playing \u00B7 OK opens a test playlist",
            SettingsText.spotifyProbe(ProbeStep.OPEN_PLAYLIST, SpotifyProbeNote.NO_SPOTIFY, adb),
        )
        assertEquals("Spotify is paused \u00B7 OK plays", SettingsText.spotifyProbe(ProbeStep.PLAY, null, adb))
        assertEquals("Spotify is playing \u00B7 OK pauses", SettingsText.spotifyProbe(ProbeStep.PAUSE, null, adb))
    }
}
