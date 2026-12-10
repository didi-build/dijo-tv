package app.dijo.tv.feature.home.dev

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FrameWorkTest {
    private val ms = 1_000_000L
    private val s = 1_000_000_000L

    @Test fun `nothing before the first frame`() {
        assertNull(FrameWork().summary())
    }

    @Test fun `app and GPU time are averaged separately, to a tenth of a ms`() {
        val work = FrameWork()
        work.record(1 * s, appNanos = 2 * ms, gpuNanos = 6 * ms)
        work.record(1 * s + 16 * ms, appNanos = 4 * ms, gpuNanos = 7 * ms)
        assertEquals(WorkSummary(3f, 6.5f), work.summary())
    }

    @Test fun `only the last 10 seconds count`() {
        val work = FrameWork()
        work.record(1 * s, appNanos = 40 * ms, gpuNanos = 40 * ms)
        work.record(12 * s, appNanos = 2 * ms, gpuNanos = 5 * ms)
        assertEquals(WorkSummary(2f, 5f), work.summary())
    }

    @Test fun `a full buffer lets go of its oldest frame`() {
        val work = FrameWork(capacity = 2)
        work.record(1 * s, appNanos = 30 * ms, gpuNanos = 30 * ms)
        work.record(1 * s + 16 * ms, appNanos = 2 * ms, gpuNanos = 4 * ms)
        work.record(1 * s + 32 * ms, appNanos = 4 * ms, gpuNanos = 6 * ms)
        assertEquals(WorkSummary(3f, 5f), work.summary())
    }
}
