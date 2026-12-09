package app.dijo.tv.feature.home.lofi

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SunTimesTest {
    private val toronto = ZoneId.of("America/Toronto")

    private fun assertNear(expected: String, actual: java.time.Instant, zone: ZoneId) {
        val local = actual.atZone(zone).toLocalTime()
        val diff = Duration.between(LocalTime.parse(expected), local).abs()
        assertTrue(diff <= Duration.ofMinutes(2), "expected about $expected, got $local")
    }

    @Test
    fun `High Park in Toronto, shortest and longest days`() {
        // Published times for Toronto (NRC / timeanddate.com).
        val winter = SunTimes.of(LocalDate.of(2026, 12, 21), 43.66, -79.46) as SunTimes.RiseAndSet
        assertNear("07:48", winter.sunrise, toronto)
        assertNear("16:44", winter.sunset, toronto)
        val summer = SunTimes.of(LocalDate.of(2026, 6, 21), 43.66, -79.46) as SunTimes.RiseAndSet
        assertNear("05:36", summer.sunrise, toronto)
        assertNear("21:03", summer.sunset, toronto)
    }

    @Test
    fun `far north, the sun can stay up or down all day`() {
        assertEquals(SunTimes.AlwaysDown, SunTimes.of(LocalDate.of(2026, 12, 21), 69.65, 18.96))
        assertEquals(SunTimes.AlwaysUp, SunTimes.of(LocalDate.of(2026, 6, 21), 69.65, 18.96))
    }
}
