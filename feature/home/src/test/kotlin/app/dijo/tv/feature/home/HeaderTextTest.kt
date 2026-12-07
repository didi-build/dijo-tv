package app.dijo.tv.feature.home

import app.dijo.tv.core.model.WeatherCondition
import app.dijo.tv.core.model.WeatherNow
import java.time.Duration
import java.time.LocalDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class HeaderTextTest {
    private val sat = LocalDateTime.of(2026, 12, 6, 18, 6)
    private val snow = WeatherNow(WeatherCondition.SNOW, -3, "Light snow")

    @Test
    fun `clock follows the TV's 12 or 24 hour setting`() {
        assertEquals("6:06", HeaderText.clock(sat, use24Hour = false, Locale.CANADA))
        assertEquals("18:06", HeaderText.clock(sat, use24Hour = true, Locale.CANADA))
    }

    @Test
    fun `date line matches the canvas`() {
        assertEquals("Sunday, December 6 · \u22123° Light snow", HeaderText.dateLine(sat, snow, null, Locale.CANADA))
    }

    @Test
    fun `stale weather says how old it is`() {
        assertEquals("\u22123° Light snow · 3 h ago", HeaderText.weather(snow, "3 h ago"))
    }

    @Test
    fun `the stale label counts minutes under an hour, then whole hours`() {
        assertEquals("40 min ago", HeaderText.staleLabel(Duration.ofMinutes(40)))
        assertEquals("1 h ago", HeaderText.staleLabel(Duration.ofMinutes(119)))
        assertEquals("3 h ago", HeaderText.staleLabel(Duration.ofHours(3).plusMinutes(20)))
    }

    @Test
    fun `no weather yet shows the date alone`() {
        assertEquals("Sunday, December 6", HeaderText.dateLine(sat, null, null, Locale.CANADA))
    }

    @Test
    fun `warm temperatures have no sign`() {
        assertEquals("12° Sunny", HeaderText.weather(WeatherNow(WeatherCondition.CLEAR_DAY, 12, "Sunny"), null))
    }
}
