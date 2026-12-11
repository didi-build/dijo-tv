package app.dijo.tv.feature.home.lofi

import android.os.SystemClock
import app.dijo.tv.feature.home.appMemoryBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What the app holds while Home is out of view, measured a moment after the Lo-fi room let go of its
 * images ([LiveRoom]), for Developer mode's "Memory away" row: the lower it is, the less likely the
 * TV closes the launcher to make room for the app on top (and Home then starts cold).
 */
object RoomAway {
    /** The app's memory then, as Developer mode's Memory row counts it; null until Home has been left once. */
    @Volatile var bytes: Long? = null
        private set

    /** When that was, on the elapsed-realtime clock. */
    @Volatile var atMillis: Long = 0L
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var pending: Job? = null

    /**
     * Asks for a garbage collection, so the room's memory goes back to the TV now rather than whenever
     * the app next needs some (Home is out of view, so the pause is never seen), then measures.
     */
    internal fun measureSoon() {
        pending?.cancel()
        pending = scope.launch {
            Runtime.getRuntime().gc()
            delay(SETTLE_MS) // bitmaps' pixels are freed just after the collection that finds them unused
            bytes = appMemoryBytes()
            atMillis = SystemClock.elapsedRealtime()
        }
    }

    private const val SETTLE_MS = 1_000L
}
