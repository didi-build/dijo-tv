package app.dijo.tv.feature.home.dev

import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Frame timing over the last [windowNanos] (10 s), as Developer mode shows it. */
data class FrameSummary(
    val fps: Int,
    /** The longest gap between two frames. */
    val slowestMs: Int,
    /** Frames the screen expected but did not get: a 50 ms gap at 60 Hz is two dropped frames. */
    val dropped: Int,
    /** At least 90% of the screen's refresh rate: the panel's dot is green, else amber. */
    val smooth: Boolean,
)

/**
 * Frame times from the frame clock, kept in a ring buffer so recording a frame allocates nothing
 * (the panel must not be what slows Home down). Pure: tested with made-up frame times.
 */
class FrameStats(private val windowNanos: Long = 10_000_000_000L, capacity: Int = 2048) {
    private val times = LongArray(capacity)
    private var start = 0
    private var size = 0

    fun record(frameNanos: Long) {
        if (size == times.size) dropOldest()
        times[(start + size) % times.size] = frameNanos
        size++
        while (size > 1 && at(0) < frameNanos - windowNanos) dropOldest()
    }

    /** Null until two frames have been seen. [framePeriodNanos] is the screen's: 16.7 ms at 60 Hz. */
    fun summary(framePeriodNanos: Long): FrameSummary? {
        if (size < 2) return null
        var slowest = 0L
        var dropped = 0L
        for (i in 1 until size) {
            val gap = at(i) - at(i - 1)
            slowest = maxOf(slowest, gap)
            dropped += maxOf(0L, (gap.toDouble() / framePeriodNanos).roundToLong() - 1)
        }
        val span = at(size - 1) - at(0)
        val fps = (size - 1) * 1e9 / span
        return FrameSummary(
            fps = fps.roundToInt(),
            slowestMs = (slowest / 1e6).roundToInt(),
            dropped = dropped.toInt(),
            smooth = fps >= SMOOTH_SHARE * 1e9 / framePeriodNanos,
        )
    }

    private fun at(i: Int) = times[(start + i) % times.size]

    private fun dropOldest() {
        start = (start + 1) % times.size
        size--
    }

    private companion object {
        const val SMOOTH_SHARE = 0.9
    }
}
