package app.dijo.tv.feature.home.dev

import kotlin.math.roundToInt

/**
 * How long the app and the GPU spent making each frame, on average over the last 10 s. Unlike fps,
 * which stops at the screen's refresh rate, this shows the room to spare: 5 ms of a 16.7 ms frame
 * is plenty, 15 ms is close to the edge.
 */
data class WorkSummary(val appMs: Float, val gpuMs: Float)

/**
 * Per-frame work times from Android's frame metrics, in a ring buffer so recording allocates
 * nothing. Pure: tested with made-up times.
 */
class FrameWork(private val windowNanos: Long = 10_000_000_000L, capacity: Int = 2048) {
    private val at = LongArray(capacity)
    private val app = LongArray(capacity)
    private val gpu = LongArray(capacity)
    private var start = 0
    private var size = 0

    /** One frame that finished at [atNanos]: [appNanos] on the app's threads, [gpuNanos] on the GPU. */
    fun record(atNanos: Long, appNanos: Long, gpuNanos: Long) {
        if (size == at.size) dropOldest()
        val i = (start + size) % at.size
        at[i] = atNanos
        app[i] = appNanos
        gpu[i] = gpuNanos
        size++
        while (size > 1 && at[start] < atNanos - windowNanos) dropOldest()
    }

    /** Null before any frame. */
    fun summary(): WorkSummary? {
        if (size == 0) return null
        var appSum = 0L
        var gpuSum = 0L
        for (k in 0 until size) {
            val i = (start + k) % at.size
            appSum += app[i]
            gpuSum += gpu[i]
        }
        return WorkSummary(tenths(appSum / size), tenths(gpuSum / size))
    }

    private fun tenths(nanos: Long) = (nanos / 1e5).roundToInt() / 10f

    private fun dropOldest() {
        start = (start + 1) % at.size
        size--
    }
}
