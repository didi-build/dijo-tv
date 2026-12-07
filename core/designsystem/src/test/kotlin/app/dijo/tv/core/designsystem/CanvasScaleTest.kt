package app.dijo.tv.core.designsystem

import kotlin.test.Test
import kotlin.test.assertEquals

class CanvasScaleTest {
    @Test
    fun `1080p TV at density 2 maps the 1280 canvas onto 960 dp`() {
        assertEquals(0.75f, canvasScale(screenWidthDp = 960))
    }

    @Test
    fun `720p-sized dp screen is drawn one to one`() {
        assertEquals(1f, canvasScale(screenWidthDp = 1280))
    }

    @Test
    fun `focused tile grows by the canvas ratio`() {
        assertEquals(236f / 220f, DijoMetrics.FOCUS_SCALE)
    }
}
