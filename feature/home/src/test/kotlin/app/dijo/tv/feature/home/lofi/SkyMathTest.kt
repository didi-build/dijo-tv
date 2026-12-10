package app.dijo.tv.feature.home.lofi

import kotlin.math.exp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SkyMathTest {
    private val cloud = LofiManifest.Cloud(cx = 640f, cy = 120f, scale = 1.25f, speed = 2.459f)
    private val pace = cloud.speed * SkyMath.DRIFT_PACE

    @Test
    fun `clouds start where the layout drew them and drift right at half their speed, times the wind`() {
        assertEquals(0f, SkyMath.cloudOffset(cloud, wind = 1f, seconds = 0.0), 1e-3f)
        assertEquals(12.295f, SkyMath.cloudOffset(cloud, wind = 1f, seconds = 10.0), 1e-2f)
        assertEquals(24.59f, SkyMath.cloudOffset(cloud, wind = 2f, seconds = 10.0), 1e-2f)
    }

    @Test
    fun `a cloud leaves fully past the right of the glass and comes back fully off the left`() {
        val half = 150f * cloud.scale
        val loop = (SkyMath.GLASS_RIGHT - SkyMath.GLASS_LEFT + 2 * half) / pace
        val justBefore = cloud.cx + SkyMath.cloudOffset(cloud, 1f, (SkyMath.GLASS_RIGHT + half - cloud.cx) / pace - 0.01)
        val justAfter = cloud.cx + SkyMath.cloudOffset(cloud, 1f, (SkyMath.GLASS_RIGHT + half - cloud.cx) / pace + 0.01)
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

    @Test
    fun `rain and snow fall one tile per period, leaning with the slant`() {
        SkyMath.fallOffset(0.0, 2f, 10f).let { assertEquals(0f, it.x, 1e-6f); assertEquals(0f, it.y, 1e-6f) }
        val half = SkyMath.fallOffset(1.0, 2f, 0f)
        assertEquals(0f, half.x, 1e-4f)
        assertEquals(220f, half.y, 1e-3f)
        val leaning = SkyMath.fallOffset(1.0, 2f, 10f)
        assertEquals(-220f * kotlin.math.tan(Math.toRadians(10.0)).toFloat(), leaning.x, 1e-3f)
        assertEquals(0f, SkyMath.fallOffset(2.0, 2f, 10f).y, 1e-3f, "after a full period the tile has wrapped")
    }

    @Test
    fun `snow sways from one side to the other and back`() {
        assertEquals(-8f, SkyMath.swayOffset(8f, 4f, 0.0), 1e-4f)
        assertEquals(0f, SkyMath.swayOffset(8f, 4f, 2.0), 1e-3f)
        assertEquals(8f, SkyMath.swayOffset(8f, 4f, 4.0), 1e-4f)
        assertEquals(-8f, SkyMath.swayOffset(8f, 4f, 8.0), 1e-4f)
        assertEquals(0f, SkyMath.swayOffset(0f, 4f, 3.0), "pellets do not sway")
    }

    @Test
    fun `the storm's bolt flickers once every 9 seconds, after 2`() {
        assertEquals(0f, SkyMath.boltAlpha(1.0), "nothing before the first 2 s")
        assertEquals(0f, SkyMath.boltAlpha(2.0 + 9 * 0.5))
        assertEquals(1f, SkyMath.boltAlpha(2.0 + 9 * 0.886), 1e-3f)
        assertEquals(0.15f, SkyMath.boltAlpha(2.0 + 9 * 0.896), 1e-3f)
        assertEquals(1f, SkyMath.boltAlpha(2.0 + 9 + 9 * 0.886), 1e-3f, "and again a loop later")
        assertEquals(0.42f, SkyMath.flashAlpha(2.0 + 9 * 0.886), 1e-3f)
        assertTrue(SkyMath.flashAlpha(2.0 + 9 * 0.93) > 0f, "the sky's flash lingers a little after the bolt")
        assertEquals(0f, SkyMath.boltAlpha(2.0 + 9 * 0.93))
    }

    @Test
    fun `a drop runs 130 px down the glass, fading in and out`() {
        val t = WeatherLayout.Trickle(x = 0f, y = 0f, seconds = 5f, delay = 0f)
        SkyMath.trickle(t, 0.0).let { (run, alpha) -> assertEquals(0f, run, 1e-6f); assertEquals(0f, alpha, 1e-6f) }
        val (midRun, midAlpha) = SkyMath.trickle(t, 2.5)
        assertEquals(1f, midAlpha)
        assertTrue(midRun in 1f..65f, "ease-in: slow start, so less than half way at half time")
        assertEquals(130f, SkyMath.trickle(t, 4.99999).first, 0.01f)
        val delayed = WeatherLayout.Trickle(x = 0f, y = 0f, seconds = 5f, delay = -2.5f)
        assertEquals(midRun, SkyMath.trickle(delayed, 0.0).first, 1e-4f, "a negative delay starts part way")
    }

    @Test
    fun `a blurred band is solid in the middle and half at its edges`() {
        val stops = SkyMath.softBand(top = 100f, height = 200f, sigma = 10f)
        val middle = stops.minByOrNull { kotlin.math.abs(it.first - 200f) }!!
        assertEquals(1f, middle.second, 1e-3f)
        assertTrue(stops.first().second < 0.002f && stops.last().second < 0.002f, "fades out by 3 sigma")
        assertEquals(0.5, 0.5 * (1 - SkyMath.erf(0.0)), 1e-9)
        assertEquals(0.8427, SkyMath.erf(1.0), 1e-4)
    }

    @Test
    fun `easing curves are the CSS ones`() {
        assertEquals(0.0, SkyMath.easeIn(0.0), 1e-9)
        assertEquals(1.0, SkyMath.easeIn(1.0), 1e-6)
        assertTrue(SkyMath.easeIn(0.5) < 0.5, "ease-in starts slow")
    }
}
