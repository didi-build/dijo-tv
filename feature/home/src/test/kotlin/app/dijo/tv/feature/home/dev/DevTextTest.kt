package app.dijo.tv.feature.home.dev

import app.dijo.tv.system.homecapture.HomeCaptureLog
import app.dijo.tv.core.model.HomeTheme
import app.dijo.tv.feature.home.lofi.LofiReport
import app.dijo.tv.feature.home.music.MusicStatus
import app.dijo.tv.feature.home.lofi.PhaseMix
import app.dijo.tv.system.tv.PictureAccess
import app.dijo.tv.system.tv.PreviewProbe
import app.dijo.tv.system.tv.Shared
import app.dijo.tv.system.media.NowPlaying
import app.dijo.tv.system.media.PlayState
import app.dijo.tv.system.media.Session
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration

class DevTextTest {
    @Test fun `frame rows`() {
        val f = FrameSummary(fps = 41, slowestMs = 68, dropped = 57, smooth = false)
        assertEquals("41 fps", DevText.fps(f))
        assertEquals("68 ms", DevText.slowest(f))
        assertEquals("57 in the last 10 s", DevText.dropped(f))
        assertEquals("–", DevText.fps(null))
    }

    @Test fun `music row says why it is silent`() {
        assertEquals("Playing", DevText.music(MusicStatus.PLAYING))
        assertEquals("Off (music button)", DevText.music(MusicStatus.SWITCHED_OFF))
        assertEquals("Waiting: other sound playing", DevText.music(MusicStatus.OTHER_SOUND))
    }

    @Test fun `memory in whole MB`() {
        assertEquals("24 MB", DevText.memory(24L * 1024 * 1024 + 100))
    }

    @Test fun `weather and its age`() {
        assertEquals("Light snow · 12 min old", DevText.weather("Light snow", Duration.ofMinutes(12)))
        assertEquals("Hidden · 13 h old", DevText.weather(null, Duration.ofHours(13)))
        assertEquals("No reading yet", DevText.weather(null, null))
    }

    @Test fun `location names the source and the place, never coordinates`() {
        assertEquals("TV · High Park, Toronto", DevText.location(fromTv = true, "High Park, Toronto"))
        assertEquals("Config · Toronto", DevText.location(fromTv = false, "Toronto"))
    }

    @Test fun `app line`() {
        assertEquals("1.1.0 · Lo-fi theme", DevText.app("1.1.0", HomeTheme.LOFI))
        assertEquals("1.1.0 · Default theme", DevText.app("1.1.0", HomeTheme.DEFAULT))
    }

    private val mb = 1024L * 1024L
    private val room = LofiReport(redrawMs = 96, atMillis = 10_000, imageBytes = 38 * mb, cacheBytes = 33 * mb, mix = PhaseMix(0f, 0f, 0.7f, 0.3f))

    @Test fun `light lists the times of day in it, biggest first`() {
        assertEquals("Dusk 70% \u00B7 Night 30%", DevText.light(room.mix))
        assertEquals("Day 100%", DevText.light(PhaseMix.DAY))
        assertEquals("Day 66% \u00B7 Dawn 34%", DevText.light(PhaseMix(0.335f, 0.665f, 0f, 0f)))
    }

    @Test fun `redraw time and how long ago`() {
        assertEquals("96 ms \u00B7 5 s ago", DevText.redraw(room, nowMillis = 15_000))
        assertEquals("96 ms \u00B7 2 min ago", DevText.redraw(room, nowMillis = 10_000 + 150_000))
        assertEquals("96 ms \u00B7 1 h ago", DevText.redraw(room, nowMillis = 10_000 + 3_700_000))
    }

    @Test fun `frame work against the screen's frame time`() {
        assertEquals("3.4 app \u00B7 6.1 GPU / 16.7 ms", DevText.work(WorkSummary(3.4f, 6.1f), 1000f / 60))
        assertEquals("\u2013", DevText.work(null, 16.7f))
    }

    @Test fun `memory away from Home and how long ago`() {
        assertEquals("48 MB \u00B7 3 min ago", DevText.away(48L * 1024 * 1024, atMillis = 1_000, nowMillis = 1_000 + 3 * 60_000))
        assertEquals("\u2013", DevText.away(null, 0, 5_000))
    }

    @Test fun `cold start time and how long ago`() {
        assertEquals("0.3 s, live 2.4 s \u00B7 14 min ago", DevText.start(320, 2_400, atMillis = 1_000, nowMillis = 1_000 + 14 * 60_000))
        assertEquals("Live 2.4 s \u00B7 5 s ago", DevText.start(null, 2_400, atMillis = 1_000, nowMillis = 6_000))
        assertEquals("\u2013", DevText.start(320, null, 0, 5_000))
    }

    @Test fun `on Lo-fi memory shows what the room holds`() {
        assertEquals("92 MB (images 38 \u00B7 caches 33)", DevText.memory(92 * mb, room))
    }

    @Test fun `the Lo-fi rows are dashes on Default`() {
        val readout = DevReadout(null, 24 * mb, atMillis = 20_000)
        val default = devPanelState(readout, room = null, "w", "l", "a", MusicStatus.NO_MUSIC)
        assertEquals(listOf("\u2013", "24 MB", "\u2013"), listOf(default.redraw, default.memory, default.light))
        val lofi = devPanelState(readout, room, "w", "l", "a", MusicStatus.PLAYING)
        assertEquals(listOf("96 ms \u00B7 10 s ago", "24 MB (images 38 \u00B7 caches 33)", "Dusk 70% \u00B7 Night 30%"), listOf(lofi.redraw, lofi.memory, lofi.light))
    }

    @Test fun `home button says how the last press was caught`() {
        assertEquals("key \u00B7 12 s ago", DevText.homeButton(HomeCaptureLog.Catch(HomeCaptureLog.Via.KEY, 1_000), 13_000))
        assertEquals("home screen \u00B7 3 min ago", DevText.homeButton(HomeCaptureLog.Catch(HomeCaptureLog.Via.WINDOW, 0), 180_000))
        assertEquals(DevText.NONE, DevText.homeButton(null, 0))
    }

    @Test fun `windows lists the last three, oldest first, with what Google TV's home led to`() {
        val seen = listOf(
            HomeCaptureLog.Seen("com.netflix.ninja", HomeCaptureLog.Outcome.OTHER, 0),
            HomeCaptureLog.Seen("com.android.tv.settings", HomeCaptureLog.Outcome.OTHER, 0),
            HomeCaptureLog.Seen("com.google.android.apps.tv.launcherx", HomeCaptureLog.Outcome.IGNORED_AWAY, 0),
            HomeCaptureLog.Seen("app.dijo.tv", HomeCaptureLog.Outcome.OTHER, 0),
        )
        assertEquals("settings \u203A home\u00B7skip \u203A dijo", DevText.windows(seen, "app.dijo.tv"))
        assertEquals(DevText.NONE, DevText.windows(emptyList(), "app.dijo.tv"))
    }

    @Test fun `previews says how the probe went, then how many favorites share`() {
        val read = PreviewProbe.Read(
            mapOf(
                "com.netflix.ninja" to Shared(previews = 12, watchNext = 3, withPicture = 15, withVideo = 2, picture = PictureAccess.WEB),
                "com.bell.crave" to Shared(0, 0, 0, 0, PictureAccess.NONE),
            ),
        )
        assertEquals("checking\u2026", DevText.previews(null))
        assertEquals("not allowed", DevText.previews(PreviewProbe.NotAllowed))
        assertEquals("failed \u00B7 SecurityException", DevText.previews(PreviewProbe.Failed("SecurityException")))
        assertEquals("1 of 2 apps share", DevText.previews(read))
        assertEquals("no favorite apps", DevText.previews(PreviewProbe.Read(emptyMap())))
    }

    @Test fun `each favorite app gets a row, named as on its tile`() {
        val read = PreviewProbe.Read(
            mapOf(
                "com.netflix.ninja" to Shared(previews = 12, watchNext = 3, withPicture = 15, withVideo = 2, picture = PictureAccess.WEB),
                "com.amazon.amazonvideo.livingroom" to Shared(4, 0, 4, 0, PictureAccess.BLOCKED),
                "com.bell.crave" to Shared(0, 0, 0, 0, PictureAccess.NONE),
            ),
        )
        assertEquals(
            listOf(
                "Netflix" to "12 prev \u00B7 3 next \u00B7 web pic \u00B7 2 clip",
                "livingroom" to "4 prev \u00B7 pic blocked",
                "Crave" to "nothing shared",
            ),
            DevText.previewApps(read, mapOf("com.netflix.ninja" to "Netflix", "com.bell.crave" to "Crave")),
        )
        assertEquals(emptyList<Pair<String, String>>(), DevText.previewApps(PreviewProbe.NotAllowed, emptyMap()))
    }

    @Test fun `the Playing row shows the session that matters most`() {
        val spotify = Session("com.spotify.tv.android", PlayState.PAUSED, "Espresso", "Sabrina Carpenter", hasArt = true)
        val youtube = Session("com.google.android.youtube.tv", PlayState.PLAYING, "Video", null, hasArt = false)
        assertEquals("checking\u2026", DevText.playing(null))
        assertEquals("not allowed", DevText.playing(NowPlaying.NotAllowed))
        assertEquals("nothing playing", DevText.playing(NowPlaying.Read(emptyList())))
        assertEquals(
            "Spotify \u00B7 paused \u00B7 art \u00B7 Espresso \u2013 Sabrina Carpenter",
            DevText.playing(NowPlaying.Read(listOf(spotify))),
        )
        // Playing beats paused, then Spotify beats other apps.
        assertEquals("tv \u00B7 playing \u00B7 no art \u00B7 +1 \u00B7 Video", DevText.playing(NowPlaying.Read(listOf(spotify, youtube))))
        assertEquals(
            "Spotify \u00B7 playing \u00B7 no art \u00B7 +1 \u00B7 no title",
            DevText.playing(NowPlaying.Read(listOf(youtube, Session("com.spotify.tv.android", PlayState.PLAYING, null, null, false)))),
        )
    }
}
