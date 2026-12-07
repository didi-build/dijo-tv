package app.dijo.tv.core.designsystem

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MotionTest {
    @Test
    fun `alternate goes up then back down`() {
        assertEquals(0f, alternate(0f, 10f))
        assertEquals(0.5f, alternate(5f, 10f))
        assertEquals(0.5f, alternate(15f, 10f))
        assertEquals(0f, alternate(20f, 10f), 1e-5f)
    }

    @Test
    fun `keyframes hit each frame exactly`() {
        val v = listOf(0f, 10f, -5f)
        assertEquals(0f, keyframes(v, 0f))
        assertEquals(10f, keyframes(v, 0.5f))
        assertEquals(-5f, keyframes(v, 1f))
    }

    @Test
    fun `orbs start where the canvas draws them`() {
        val violet = DijoOrbs[0].stateAt(0f)
        assertEquals(250f, violet.center.x)
        assertEquals(550f, violet.radiusX)
    }

    @Test
    fun `hue rotation keeps alpha and returns after a full turn`() {
        val c = DijoColors.OrbTeal
        val back = rotateHue(rotateHue(c, 120f), 240f)
        assertTrue(abs(back.red - c.red) < 0.01f && abs(back.green - c.green) < 0.01f && abs(back.blue - c.blue) < 0.01f)
        assertEquals(c.alpha, rotateHue(c, 30f).alpha, 1e-3f)
    }

    @Test
    fun `grey has no hue to rotate`() {
        assertEquals(Color.Gray, rotateHue(Color.Gray, 90f))
    }
}
