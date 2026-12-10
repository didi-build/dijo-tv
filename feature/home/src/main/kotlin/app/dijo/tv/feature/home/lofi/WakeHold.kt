package app.dijo.tv.feature.home.lofi

/**
 * When the room's picture may give way to the live room ("the room wakes up", locked Dec 10): once the
 * live room is drawing and frames have come steadily for [steadyNanos] (about a second), so the
 * cross-fade never starts in the first stutter, but never later than [capNanos] after Home asked for
 * the room. Fed each frame's time; pure, so it is tested without a screen.
 */
class WakeHold(
    private val openedAtNanos: Long,
    private val steadyNanos: Long = 1_000_000_000L,
    private val capNanos: Long = 4_000_000_000L,
    private val jankNanos: Long = 25_000_000L,
) {
    private var last: Long? = null
    private var steadySince: Long? = null

    /** True once the picture may go. Call with each frame's time while the live room is drawing. */
    fun frame(atNanos: Long): Boolean {
        val previous = last
        last = atNanos
        if (previous == null || atNanos - previous > jankNanos) steadySince = atNanos
        val since = steadySince ?: atNanos
        return atNanos - since >= steadyNanos || atNanos - openedAtNanos >= capNanos
    }
}
