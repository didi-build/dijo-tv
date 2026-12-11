package app.dijo.tv.system.homecapture

import android.os.SystemClock

/**
 * What Home capture last did and the windows it saw, for Developer mode, so how this TV reports Home
 * and its settings pages can be read off the screen instead of guessed (Dec 11: opening TV settings
 * brought dijo-tv back over it, twice). Kept for the life of the process; nothing is saved.
 */
object HomeCaptureLog {
    /** How a Home press was caught. */
    enum class Via { KEY, WINDOW }

    /** What a window coming to the front led to. */
    enum class Outcome { OPENED, IGNORED_AWAY, SAME_PRESS, OTHER }

    data class Catch(val via: Via, val atMillis: Long)
    data class Seen(val packageName: String, val outcome: Outcome, val atMillis: Long)

    /** The last Home press that opened dijo-tv, on the elapsed-realtime clock. */
    @Volatile var lastCatch: Catch? = null
        private set

    /** The last few windows seen, oldest first. */
    @Volatile var recent: List<Seen> = emptyList()
        private set

    internal fun caught(via: Via) {
        lastCatch = Catch(via, SystemClock.elapsedRealtime())
    }

    internal fun saw(packageName: String?, outcome: Outcome) {
        val seen = Seen(packageName ?: "?", outcome, SystemClock.elapsedRealtime())
        val last = recent.lastOrNull()
        // The same window again (apps send many) replaces the last entry, so the list shows changes.
        val kept = if (last != null && last.packageName == seen.packageName && last.outcome == seen.outcome) recent.dropLast(1) else recent
        recent = (kept + seen).takeLast(KEEP)
    }

    private const val KEEP = 5
}
