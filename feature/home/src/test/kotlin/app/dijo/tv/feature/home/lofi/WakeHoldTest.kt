package app.dijo.tv.feature.home.lofi

import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The picture gives way once frames have come steadily for a second, and never later than 4 s in. */
class WakeHoldTest {
    private val ms = 1_000_000L

    private fun WakeHold.run(fromMs: Long, toMs: Long, stepMs: Long): Boolean {
        var free = false
        var t = fromMs
        while (t <= toMs) { free = frame(t * ms); t += stepMs }
        return free
    }

    @Test fun `steady frames for a second let the picture go`() {
        val hold = WakeHold(openedAtNanos = 0)
        assertFalse(hold.run(500, 1_400, 16))
        assertTrue(hold.run(1_416, 1_520, 16))
    }

    @Test fun `a stutter starts the second again`() {
        val hold = WakeHold(openedAtNanos = 0)
        assertFalse(hold.run(500, 1_300, 16))
        assertFalse(hold.frame(1_400 * ms), "a 100 ms frame")
        assertFalse(hold.run(1_416, 2_300, 16))
        assertTrue(hold.run(2_316, 2_420, 16))
    }

    @Test fun `a room that keeps stuttering is let go at 4 s`() {
        val hold = WakeHold(openedAtNanos = 0)
        assertFalse(hold.run(500, 3_950, 50))
        assertTrue(hold.frame(4_000 * ms))
    }

    @Test fun `a 50 Hz screen counts as steady`() {
        assertTrue(WakeHold(openedAtNanos = 0).run(200, 1_300, 20))
    }
}
