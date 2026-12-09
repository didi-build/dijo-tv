package app.dijo.tv.feature.home.lofi

import app.dijo.tv.core.model.WeatherCondition
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LofiMomentTest {
    private val london = LatLon(51.5, -0.13)
    private fun at(h: Int, m: Int, place: LatLon? = london, condition: WeatherCondition? = null) =
        LofiMoment.at(ZonedDateTime.of(2026, 12, 6, h, m, 0, 0, ZoneOffset.UTC), place, condition)

    @Test
    fun `midday and midnight are plain day and night`() {
        assertEquals(PhaseMix.DAY, at(12, 0).mix)
        assertEquals(PhaseMix.NIGHT, at(0, 0).mix)
    }

    @Test
    fun `the shares still add up to one after rounding`() {
        for (minute in 0 until 24 * 60 step 7) {
            val mix = at(minute / 60, minute % 60).mix
            assertEquals(1f, mix.dawn + mix.day + mix.dusk + mix.night, 1e-5f, "at minute $minute")
        }
    }

    @Test
    fun `nothing changes from one minute to the next in the middle of the day, so no new frame is drawn`() {
        assertEquals(at(12, 0), at(12, 1))
    }

    @Test
    fun `while the light changes, each minute is a new moment`() {
        val a = at(15, 30)
        val b = at(15, 31)
        assertTrue(a != b, "sunset in London is about 15:53; the light is changing")
    }

    @Test
    fun `without a place the day runs from 7 to 19`() {
        assertEquals(PhaseMix.NIGHT, at(5, 0, place = null).mix)
        assertEquals(PhaseMix.DAY, at(12, 0, place = null).mix)
        assertEquals(PhaseMix.NIGHT, at(21, 0, place = null).mix)
    }

    @Test
    fun `the weather picks the look, clear without one`() {
        assertEquals(LofiWeather.CLEAR, at(12, 0).look)
        assertEquals(LofiWeather.of(WeatherCondition.SNOW), at(12, 0, condition = WeatherCondition.SNOW).look)
    }
}
