package app.dijo.tv.data.weather

import app.dijo.tv.core.model.config.TemperatureUnits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The request we send and how we read the answer. */
class OpenMeteoTest {
    @Test fun `asks only for the three current values, in the configured unit`() {
        assertEquals(
            "https://api.open-meteo.com/v1/forecast?latitude=43.66&longitude=-79.46" +
                "&current=temperature_2m,weather_code,is_day&temperature_unit=celsius&timezone=auto",
            OpenMeteo.url(HighPark),
        )
        assert(OpenMeteo.url(HighPark.copy(units = TemperatureUnits.FAHRENHEIT)).contains("temperature_unit=fahrenheit"))
    }

    @Test fun `reads code, day or night, and temperature`() {
        assertEquals(CurrentWeather(71, isDay = true, temperature = -3.2), OpenMeteo.parse(forecastBody()))
        assertEquals(false, OpenMeteo.parse(forecastBody(isDay = 0))?.isDay)
    }

    @Test fun `an error answer, a missing value or broken JSON reads as nothing`() {
        assertNull(OpenMeteo.parse("""{"error":true,"reason":"Latitude must be in range of -90 to 90°."}"""))
        assertNull(OpenMeteo.parse("""{"current":{"temperature_2m":1.0,"is_day":1}}"""))
        assertNull(OpenMeteo.parse("<html>busy</html>"))
    }
}
