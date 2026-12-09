package app.dijo.tv.feature.home.dev

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Made-up frame times in, the panel's frame numbers out. */
class FrameStatsTest {
    private val ms = 1_000_000L
    private val period60 = 16_666_667L

    private fun FrameStats.frames(gapsMs: List<Double>, from: Long = 0L): Long {
        var t = from
        record(t)
        gapsMs.forEach { t += (it * ms).toLong(); record(t) }
        return t
    }

    @Test fun `nothing to say until two frames`() {
        val stats = FrameStats()
        assertNull(stats.summary(period60))
        stats.record(0)
        assertNull(stats.summary(period60))
    }

    @Test fun `a steady 60 Hz is smooth with nothing dropped`() {
        val stats = FrameStats()
        stats.frames(List(120) { 16.667 })
        assertEquals(FrameSummary(fps = 60, slowestMs = 17, dropped = 0, smooth = true), stats.summary(period60))
    }

    @Test fun `a 50 ms gap is two dropped frames and the slowest`() {
        val stats = FrameStats()
        stats.frames(List(59) { 16.667 } + 50.0)
        val summary = stats.summary(period60)!!
        assertEquals(2, summary.dropped)
        assertEquals(50, summary.slowestMs)
    }

    @Test fun `frames every 25 ms are 40 fps, not smooth`() {
        val stats = FrameStats()
        stats.frames(List(80) { 25.0 })
        val summary = stats.summary(period60)!!
        assertEquals(40, summary.fps)
        assertEquals(false, summary.smooth)
    }

    @Test fun `only the last 10 seconds count`() {
        val stats = FrameStats()
        // A bad second long ago, then 11 s of smooth frames.
        val end = stats.frames(List(10) { 100.0 })
        stats.frames(List(660) { 16.667 }, from = end + 16 * ms)
        assertEquals(0, stats.summary(period60)!!.dropped)
    }

    @Test fun `a full buffer keeps the newest frames`() {
        val stats = FrameStats(capacity = 8)
        stats.frames(List(20) { 16.667 })
        assertEquals(60, stats.summary(period60)!!.fps)
    }
}
