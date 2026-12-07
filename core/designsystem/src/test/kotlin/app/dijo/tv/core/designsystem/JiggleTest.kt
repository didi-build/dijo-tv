package app.dijo.tv.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

/** The jiggle's keyframes at uneven stops, as in the canvas's `dj-jiggle-b` (0, 30, 55, 80, 100 %). */
class JiggleTest {
    private val stops = listOf(0f, 0.3f, 0.55f, 0.8f, 1f)
    private val rotation = listOf(0.8f, -0.6f, -0.9f, 0.4f, 0.8f)

    @Test fun `hits each keyframe exactly at its stop`() {
        stops.zip(rotation).forEach { (t, v) -> assertEquals(v, keyframes(stops, rotation, t), 1e-5f) }
    }

    @Test fun `moves linearly between stops`() {
        assertEquals(0.1f, keyframes(stops, rotation, 0.15f), 1e-5f)
        assertEquals(-0.25f, keyframes(stops, rotation, 0.675f), 1e-5f)
    }
}
