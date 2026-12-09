package app.dijo.tv.feature.home.lofi

import java.time.Instant
import kotlin.math.abs
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MoonPhaseTest {
    private fun assertPhase(expected: Double, at: String) {
        val p = MoonPhase.at(Instant.parse(at)).phase
        val off = min(abs(p - expected), 1 - abs(p - expected)) // phase wraps at 1
        assertTrue(off < 0.025, "phase at $at was $p, expected about $expected") // within about 0.7 days
    }

    @Test
    fun `matches published new and full moons`() {
        assertPhase(0.0, "2024-01-11T11:57:00Z") // new moon
        assertPhase(0.5, "2024-01-25T17:54:00Z") // full moon
        assertPhase(0.0, "2026-12-09T00:52:00Z") // new moon
        assertPhase(0.5, "2026-12-24T01:28:00Z") // full moon
    }

    @Test
    fun `lit fraction, glow and waxing side follow the phase`() {
        assertEquals(0.0, MoonPhase(0.0).lit, 1e-9)
        assertEquals(1.0, MoonPhase(0.5).lit, 1e-9)
        assertEquals(0.5, MoonPhase(0.25).lit, 1e-9)
        assertTrue(MoonPhase(0.25).waxing)
        assertFalse(MoonPhase(0.75).waxing)
        assertEquals(0.36f, MoonPhase(0.5).glow, 1e-6f)
        assertEquals(0.06f, MoonPhase(0.0).glow, 1e-6f)
        assertEquals(0.30f, MoonPhase(0.5).floorLight, 1e-6f)
    }
}
