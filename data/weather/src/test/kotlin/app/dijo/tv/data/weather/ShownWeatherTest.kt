package app.dijo.tv.data.weather

import app.dijo.tv.core.model.WeatherCondition
import app.dijo.tv.core.model.config.TemperatureUnits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** The offline rules: fresh, "3 h ago" after twice the refresh interval, hidden after 12 h. */
class ShownWeatherTest {
    private val fetched = Instant.parse("2026-12-07T12:00:00Z")
    private fun shownAfter(age: Duration, r: WeatherReading = reading(fetched)) = shownWeather(r, HighPark, fetched + age)

    @Test fun `a fresh reading shows its look and rounded temperature`() {
        val shown = shownAfter(Duration.ofMinutes(10))!!
        assertEquals(WeatherCondition.FLURRIES, shown.weather.condition)
        assertEquals(-3, shown.weather.temperature)
        assertEquals("Light snow", shown.weather.label)
        assertNull(shown.staleFor)
    }

    @Test fun `stale from twice the refresh interval, with its age`() {
        assertNull(shownAfter(Duration.ofMinutes(59))!!.staleFor)
        assertEquals(Duration.ofHours(3), shownAfter(Duration.ofHours(3))!!.staleFor)
    }

    @Test fun `hidden after 12 hours`() {
        assertEquals(Duration.ofHours(12), shownAfter(Duration.ofHours(12))!!.staleFor)
        assertNull(shownAfter(Duration.ofHours(12).plusMinutes(1)))
    }

    @Test fun `hidden when there is no reading, or it is for another place or unit`() {
        assertNull(shownWeather(null, HighPark, fetched))
        assertNull(shownWeather(reading(fetched), HighPark.copy(latitude = 45.5), fetched))
        assertNull(shownWeather(reading(fetched), HighPark.copy(units = TemperatureUnits.FAHRENHEIT), fetched))
    }

    @Test fun `an unknown weather code shows nothing`() {
        assertNull(shownAfter(Duration.ZERO, reading(fetched, code = 4)))
    }

    @Test fun `a clock set back counts as fresh`() {
        assertNull(shownAfter(Duration.ofHours(-2))!!.staleFor)
    }
}
