package app.dijo.tv.feature.home.lofi

import android.os.Process
import android.os.SystemClock

/**
 * How long the Lo-fi room took to appear the first time Home opened after the app started (a cold
 * start: the TV just turned on, or Android closed the launcher to make room for another app), timed
 * from Home first asking for the room, not from the process starting: the TV can start the process
 * long before Home shows (at boot, for the Home button service). Kept for the life of the process,
 * for Developer mode, so the panel can show it even when switched on later.
 */
object RoomStart {
    @Volatile private var openedAt: Long? = null

    /** Milliseconds from Home asking for the room to its first live frame, or null before it. */
    @Volatile var afterMs: Long? = null
        private set

    /** When that was, on the elapsed-realtime clock. */
    @Volatile var atMillis: Long = 0L
        private set

    /** Milliseconds from Home asking for the room to the saved picture of it showing, or null. */
    @Volatile var pictureAfterMs: Long? = null
        private set

    internal fun opened() {
        if (openedAt == null) openedAt = SystemClock.uptimeMillis()
    }

    internal fun pictureShown() {
        if (pictureAfterMs == null) pictureAfterMs = sinceStart()
    }

    internal fun shown() {
        if (afterMs != null) return
        afterMs = sinceStart()
        atMillis = SystemClock.elapsedRealtime()
    }

    private fun sinceStart() = SystemClock.uptimeMillis() - (openedAt ?: Process.getStartRequestedUptimeMillis())
}
