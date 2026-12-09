package app.dijo.tv.feature.home.dev

import app.dijo.tv.core.model.HomeTheme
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
}
