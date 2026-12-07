package app.dijo.tv.core.model

import app.dijo.tv.core.model.WeatherCondition.CLEAR_DAY
import app.dijo.tv.core.model.WeatherCondition.CLEAR_NIGHT
import app.dijo.tv.core.model.WeatherCondition.CLOUDY_NIGHT
import app.dijo.tv.core.model.WeatherCondition.FLURRIES
import app.dijo.tv.core.model.WeatherCondition.HEAVY_SNOW
import app.dijo.tv.core.model.WeatherCondition.PARTLY_CLOUDY_DAY
import app.dijo.tv.core.model.WeatherCondition.SLEET
import app.dijo.tv.core.model.WeatherCondition.THUNDERSTORM
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The code-to-look table: what Kojo sees for each weather Open-Meteo can report. */
class WeatherCodesTest {
    private fun condition(code: Int, isDay: Boolean = true) = WeatherCodes.lookOf(code, isDay)?.condition

    @Test fun `sky codes have a night version`() {
        assertEquals(CLEAR_DAY, condition(0, isDay = true))
        assertEquals(CLEAR_NIGHT, condition(0, isDay = false))
        assertEquals(PARTLY_CLOUDY_DAY, condition(2, isDay = true))
        assertEquals(CLOUDY_NIGHT, condition(3, isDay = false))
        assertEquals("Clear", WeatherCodes.lookOf(0, isDay = false)?.label)
    }

    @Test fun `rain, snow and storms look the same by day and night`() {
        for (code in listOf(45, 53, 63, 66, 73, 86, 95)) {
            assertEquals("code $code", condition(code, isDay = true), condition(code, isDay = false))
        }
    }

    @Test fun `light and heavy snow and freezing rain get their own looks`() {
        assertEquals(FLURRIES, condition(71))
        assertEquals(HEAVY_SNOW, condition(75))
        assertEquals(SLEET, condition(67))
        assertEquals(THUNDERSTORM, condition(99))
    }

    /** Every documented WMO code maps; every one of the 15 looks is reachable. */
    @Test fun `every documented code maps, and every look is used`() {
        val documented = listOf(0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99)
        val used = documented.flatMap { listOf(condition(it, true), condition(it, false)) }
        assertEquals(emptyList<Int>(), documented.filter { condition(it) == null })
        assertEquals(WeatherCondition.entries.toSet(), used.filterNotNull().toSet())
    }

    @Test fun `an unknown code shows no weather rather than a guess`() {
        assertNull(WeatherCodes.lookOf(4, isDay = true))
        assertNull(WeatherCodes.lookOf(-1, isDay = false))
    }
}
