package app.dijo.tv.feature.home.lofi

import java.time.Duration
import java.time.Instant
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DayCycleTest {
    // A Toronto December day, in UTC: sunrise 12:45, sunset 21:42.
    private val sunrise = Instant.parse("2026-12-09T12:45:00Z")
    private val sunset = Instant.parse("2026-12-09T21:42:00Z")
    private val sun = SunTimes.RiseAndSet(sunrise, sunset)

    private fun at(t: Instant) = DayCycle.mix(t, sun)

    @Test
    fun `each time of day holds where the design shows it`() {
        assertEquals(PhaseMix.NIGHT, at(Instant.parse("2026-12-09T05:00:00Z")), "midnight")
        assertEquals(PhaseMix.DAWN, at(sunrise), "sunrise")
        assertEquals(PhaseMix.DAY, at(Instant.parse("2026-12-09T17:00:00Z")), "noon")
        assertEquals(PhaseMix.DUSK, at(sunset), "sunset")
        assertEquals(PhaseMix.NIGHT, at(sunset.plus(Duration.ofHours(2))), "evening")
    }

    @Test
    fun `halfway through a change the two neighbours are even`() {
        val m = at(sunrise.minus(Duration.ofMinutes(30)))
        assertEquals(0.5f, m.dawn, 0.01f)
        assertEquals(0.5f, m.night, 0.01f)
        val d = at(sunset.minus(Duration.ofMinutes(75)).plus(Duration.ofSeconds(75 * 30)))
        assertEquals(0.5f, d.day, 0.01f)
        assertEquals(0.5f, d.dusk, 0.01f)
    }

    @Test
    fun `over a whole day the mix always adds up, has at most two neighbours and never jumps`() {
        val neighbours = setOf(setOf(0, 1), setOf(1, 2), setOf(2, 3), setOf(3, 0))
        var last: PhaseMix? = null
        var t = Instant.parse("2026-12-09T05:00:00Z")
        repeat(24 * 60) {
            val m = at(t)
            val w = listOf(m.dawn, m.day, m.dusk, m.night)
            assertEquals(1f, w.sum(), 1e-4f, "at $t")
            val on = w.indices.filter { w[it] > 1e-4f }.toSet()
            assertTrue(on.size == 1 || on in neighbours, "at $t: $m")
            last?.let { p ->
                val step = listOf(p.dawn - m.dawn, p.day - m.day, p.dusk - m.dusk, p.night - m.night).maxOf { abs(it) }
                assertTrue(step < 0.05f, "jump of $step at $t")
            }
            last = m
            t = t.plusSeconds(60)
        }
    }

    @Test
    fun `on a very short day the changes meet at solar noon`() {
        val shortSun = SunTimes.RiseAndSet(sunrise, sunrise.plus(Duration.ofHours(2)))
        val noon = sunrise.plus(Duration.ofHours(1))
        val m = DayCycle.mix(noon, shortSun)
        assertEquals(1f, m.day, 1e-4f)
        assertEquals(1f, m.dawn + m.day + m.dusk + m.night, 1e-4f)
    }

    @Test
    fun `midnight sun and polar night hold one phase`() {
        assertEquals(PhaseMix.DAY, DayCycle.mix(sunrise, SunTimes.AlwaysUp))
        assertEquals(PhaseMix.NIGHT, DayCycle.mix(sunrise, SunTimes.AlwaysDown))
    }

    @Test
    fun `the easing is CSS ease-in-out`() {
        assertEquals(0.0, DayCycle.easeInOut(0.0), 1e-6)
        assertEquals(0.5, DayCycle.easeInOut(0.5), 1e-6)
        assertEquals(1.0, DayCycle.easeInOut(1.0), 1e-6)
        assertEquals(0.0817, DayCycle.easeInOut(0.2), 0.002) // slow start
        assertEquals(1 - DayCycle.easeInOut(0.2), DayCycle.easeInOut(0.8), 1e-6) // symmetric
    }
}
