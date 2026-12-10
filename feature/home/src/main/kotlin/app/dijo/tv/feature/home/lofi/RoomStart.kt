package app.dijo.tv.feature.home.lofi

import android.os.Process
import android.os.SystemClock

/**
 * When the Lo-fi room was first ready after the app started (a cold start: the TV just turned on,
 * or Android closed the launcher to make room for another app). Kept for the life of the process,
 * for Developer mode, so the panel can show it even when switched on later.
 */
object RoomStart {
    /** Milliseconds from Android asking for the app to the room's first frame, or null before it. */
    @Volatile var afterMs: Long? = null
        private set

    /** When that was, on the elapsed-realtime clock. */
    @Volatile var atMillis: Long = 0L
        private set

    internal fun shown() {
        if (afterMs != null) return
        afterMs = SystemClock.uptimeMillis() - Process.getStartRequestedUptimeMillis()
        atMillis = SystemClock.elapsedRealtime()
    }
}
