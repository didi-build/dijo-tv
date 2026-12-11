package app.dijo.tv.feature.home.lofi

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RoomMotionTest {
    @Test
    fun `the dog breathes in over 38 percent of 4·6 s, holds, and breathes out`() {
        assertEquals(0f, RoomMotion.breath(0.0), 1e-6f)
        assertEquals(1f, RoomMotion.breath(4.6 * 0.38), 1e-4f)
        assertEquals(1f, RoomMotion.breath(4.6 * 0.45), 1e-6f)
        assertEquals(0.5f, RoomMotion.breath(4.6 * 0.75), 1e-3f)
        assertEquals(0f, RoomMotion.breath(4.6), 1e-4f)
    }

    @Test
    fun `his body grows from the cushion, more up than out`() {
        val full = RoomMotion.body(4.6 * 0.4)
        assertEquals(1.015f, full.a, 1e-5f)
        assertEquals(1.075f, full.d, 1e-5f)
        val origin = full.apply(1114f, 545f)
        assertEquals(1114f, origin.x, 1e-3f)
        assertEquals(545f, origin.y, 1e-3f, "the point he lies on stays put")
        assertEquals(RoomMotion.Affine.IDENTITY.a, RoomMotion.body(0.0).a)
    }

    @Test
    fun `his head lifts about 2 px and nods a degree, and rests exactly where it was drawn`() {
        val rest = RoomMotion.head(0.0)
        val p = rest.apply(1082f, 528f)
        assertEquals(1082f, p.x, 1e-3f)
        assertEquals(528f, p.y, 1e-3f)
        val inBreath = RoomMotion.head(4.6 * 0.4).apply(1082f, 528f)
        assertTrue(inBreath.y < 528f - 1.5f && inBreath.y > 528f - 2.6f, "lifted ${528f - inBreath.y} px")
    }

    @Test
    fun `a piece sways from one side to the other and back, easing at each end`() {
        assertEquals(-1.5f, RoomMotion.sway(0.0, 9f, 1.5f), 1e-5f)
        assertEquals(0f, RoomMotion.sway(4.5, 9f, 1.5f), 1e-4f)
        assertEquals(1.5f, RoomMotion.sway(9.0, 9f, 1.5f), 1e-4f)
        assertEquals(0f, RoomMotion.sway(13.5, 9f, 1.5f), 1e-4f, "on the way back")
        assertEquals(-1.5f, RoomMotion.sway(18.0, 9f, 1.5f), 1e-4f)
        val start = RoomMotion.sway(0.5, 9f, 1.5f) - RoomMotion.sway(0.0, 9f, 1.5f)
        val middle = RoomMotion.sway(5.0, 9f, 1.5f) - RoomMotion.sway(4.5, 9f, 1.5f)
        assertTrue(start in 0f..middle / 4, "eases out of the turn: $start then $middle")
    }

    @Test
    fun `a piece moves less than a thirtieth of a degree from one frame to the next`() {
        var t = 30_000.0
        while (t < 30_020.0) {
            val step = kotlin.math.abs(RoomMotion.sway(t + 1 / 60.0, 5f, 1.5f) - RoomMotion.sway(t, 5f, 1.5f))
            assertTrue(step < 1f / 30, "$step degrees at $t s")
            t += 0.01
        }
    }

    @Test
    fun `steam rises, widens and fades, each wisp on its own timing`() {
        val w = RoomMotion.WISPS[1]
        assertEquals(0f, RoomMotion.wisp(w, 0.5).second, "not started before its delay")
        val (start, a0) = RoomMotion.wisp(w, w.delay.toDouble())
        assertEquals(0f, a0, 1e-6f)
        assertEquals(404f, start.apply(w.x, 398f).y, 0.5f, "starts 6 px low")
        val (_, peak) = RoomMotion.wisp(w, w.delay + 0.22 * w.seconds)
        assertEquals(0.75f, peak, 1e-3f)
        val (late, _) = RoomMotion.wisp(w, w.delay + 0.999 * w.seconds)
        assertEquals(368f, late.apply(w.x, 398f).y, 1f, "ends 30 px up")
        assertTrue(late.a > 1.2f, "and wider")
    }

    @Test
    fun `affine maths composes like CSS transforms`() {
        val t = RoomMotion.Affine.about(10f, 10f, RoomMotion.Affine.rotate(90f))
        val p = t.apply(20f, 10f)
        assertEquals(10f, p.x, 1e-4f)
        assertEquals(20f, p.y, 1e-4f)
    }
}
