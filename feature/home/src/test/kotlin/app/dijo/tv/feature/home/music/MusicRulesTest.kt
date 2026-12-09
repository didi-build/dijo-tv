package app.dijo.tv.feature.home.music

import app.dijo.tv.core.model.HomeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicRulesTest {
    @Test fun `plays only with music, the button on, Home in front and nothing else playing`() {
        assertEquals(MusicStatus.PLAYING, musicStatus(themeHasMusic = true, switchedOn = true, onHome = true, otherSound = false))
    }

    @Test fun `off by the button`() {
        assertEquals(MusicStatus.SWITCHED_OFF, musicStatus(true, switchedOn = false, onHome = true, otherSound = false))
    }

    @Test fun `away from Home it stops, even with the button on`() {
        assertEquals(MusicStatus.AWAY, musicStatus(true, true, onHome = false, otherSound = false))
    }

    @Test fun `never competes with other sound`() {
        assertEquals(MusicStatus.OTHER_SOUND, musicStatus(true, true, onHome = true, otherSound = true))
    }

    @Test fun `a theme without music says so first`() {
        assertEquals(MusicStatus.NO_MUSIC, musicStatus(themeHasMusic = false, switchedOn = true, onHome = true, otherSound = false))
    }

    @Test fun `one clip per theme, and Default has none`() {
        assertEquals("music/lofi.ogg", HomeTheme.LOFI.musicAsset())
        assertNull(HomeTheme.DEFAULT.musicAsset())
    }
}
