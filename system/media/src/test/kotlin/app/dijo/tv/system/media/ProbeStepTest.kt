package app.dijo.tv.system.media

import org.junit.Assert.assertEquals
import org.junit.Test

/** What OK on the Spotify probe does next. */
class ProbeStepTest {
    private fun spotify(state: PlayState) = Session("com.spotify.tv.android", state, "Song", "Artist", hasArt = true)
    private val youtube = Session("com.google.android.youtube.tv", PlayState.PLAYING, "Video", null, hasArt = false)

    @Test fun withoutAccessItAsksForIt() {
        assertEquals(ProbeStep.ALLOW, probeStep(NowPlaying.NotAllowed))
        assertEquals(ProbeStep.ALLOW, probeStep(NowPlaying.Failed("SecurityException")))
    }

    @Test fun withoutASpotifySessionItOpensThePlaylist() {
        assertEquals(ProbeStep.OPEN_PLAYLIST, probeStep(NowPlaying.Read(emptyList())))
        assertEquals(ProbeStep.OPEN_PLAYLIST, probeStep(NowPlaying.Read(listOf(youtube))))
    }

    @Test fun withSpotifyItTogglesPlayback() {
        assertEquals(ProbeStep.PAUSE, probeStep(NowPlaying.Read(listOf(youtube, spotify(PlayState.PLAYING)))))
        assertEquals(ProbeStep.PAUSE, probeStep(NowPlaying.Read(listOf(spotify(PlayState.BUFFERING)))))
        assertEquals(ProbeStep.PLAY, probeStep(NowPlaying.Read(listOf(spotify(PlayState.PAUSED)))))
        assertEquals(ProbeStep.PLAY, probeStep(NowPlaying.Read(listOf(spotify(PlayState.STOPPED)))))
    }
}
