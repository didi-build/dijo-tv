package app.dijo.tv.feature.home.lofi

import kotlin.math.exp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SkyMathTest {
    private val cloud = LofiManifest.Cloud(cx = 640f, cy = 120f, scale = 1.25f, speed = 2.459f)

    @Test
    fun `clouds start where the layout drew them and drift right at their speed and the wind's`() {
        assertEquals(0f, SkyMath.cloudOffset(cloud, wind = 1f, seconds = 0.0), 1e-3f)
        assertEquals(24.59f, SkyMath.cloudOffset(cloud, wind = 1f, seconds = 10.0), 1e-2f)
        assertEquals(49.18f, SkyMath.cloudOffset(cloud, wind = 2f, seconds = 10.0), 1e-2f)
    }

    @Test
    fun `a cloud leaves fully past the right of the glass and comes back fully off the left`() {
        val half = 150f * cloud.scale
        val loop = (SkyMath.GLASS_RIGHT - SkyMath.GLASS_LEFT + 2 * half) / cloud.speed
        val justBefore = cloud.cx + SkyMath.cloudOffset(cloud, 1f, (SkyMath.GLASS_RIGHT + half - cloud.cx) / cloud.speed - 0.01)
        val justAfter = cloud.cx + SkyMath.cloudOffset(cloud, 1f, (SkyMath.GLASS_RIGHT + half - cloud.cx) / cloud.speed + 0.01)
        assertEquals(SkyMath.GLASS_RIGHT + half, justBefore, 0.1f)
        assertEquals(SkyMath.GLASS_LEFT - half, justAfter, 0.1f)
        assertEquals(0f, SkyMath.cloudOffset(cloud, 1f, loop.toDouble()), 0.05f, "one full loop later it is back")
    }

    @Test
    fun `stars twinkle between 75 and 100 percent`() {
        val star = LofiManifest.Star(x = 0f, y = 0f, r = 1f, opacity = 0.5f, period = 4f, delay = 1f)
        assertEquals(0.75f, SkyMath.starAlpha(star, 1.0), 1e-4f)
        assertEquals(1f, SkyMath.starAlpha(star, 3.0), 1e-4f)
        assertEquals(0.75f, SkyMath.starAlpha(star, 5.0), 1e-4f)
    }

    @Test
    fun `a soft disc matches a blurred circle`() {
        // Deep inside a big disc it is solid; on its edge it is half.
        assertEquals(1.0, SkyMath.blurredDisc(0f, 500f, 24f), 1e-3)
        assertEquals(0.5, SkyMath.blurredDisc(500f, 500f, 24f), 0.02)
        // The centre of a disc of radius r blurred by sigma: 1 - exp(-r²/2σ²).
        assertEquals(1 - exp(-22.0 * 22 / (2 * 24.0 * 24)), SkyMath.blurredDisc(0f, 22f, 24f), 1e-3)
        val stops = SkyMath.softDisc(130f, 24f)
        assertEquals(0f, stops.first().first)
        assertEquals(1f, stops.last().first)
        assertTrue(stops.last().second < 0.01f, "fades out by 3 sigma")
        assertTrue(stops.zipWithNext().all { (a, b) -> b.second <= a.second + 1e-6f }, "never brightens outwards")
    }

    @Test
    fun `the moon's lit shape follows the design's path`() {
        assertEquals("M 790.00 66.00 A 22.00 22.00 0 0 1 790.00 110.00 A 0.00 22.00 0 0 1 790.00 66.00 Z", SkyMath.moonPath(0.25))
        assertEquals("M 790.00 66.00 A 22.00 22.00 0 0 0 790.00 110.00 A 22.00 22.00 0 0 0 790.00 66.00 Z", SkyMath.moonPath(0.5))
    }

    @Test
    fun `CSS filters become the standard colour matrices`() {
        val identity = CssFilter().colorMatrix()
        val expected = floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
        expected.indices.forEach { assertEquals(expected[it], identity[it], 1e-3f, "identity [$it]") }
        // brightness scales every channel
        assertEquals(0.5f, CssFilter(brightness = 0.5f).colorMatrix()[0], 1e-4f)
        // saturate(0) turns colours to grey with the standard luminance weights
        val grey = CssFilter(saturate = 0f).colorMatrix()
        assertEquals(0.213f, grey[0], 1e-4f)
        assertEquals(0.715f, grey[1], 1e-4f)
        assertEquals(0.072f, grey[2], 1e-4f)
        // full sepia's first row
        val sepia = CssFilter(sepia = 1f).colorMatrix()
        assertEquals(0.393f, sepia[0], 1e-4f)
        assertEquals(0.769f, sepia[1], 1e-4f)
    }
}
