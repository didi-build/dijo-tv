package app.dijo.tv.feature.home.music

/**
 * Hands out a looped clip's samples in chunks, wrapping from its last sample straight to its first,
 * so the stream it feeds never has a gap at the join. Pure: tested without audio.
 */
class LoopFeed(private val clip: ShortArray) {
    private var next = 0

    init {
        require(clip.isNotEmpty()) { "an empty clip cannot loop" }
    }

    /** Fills [into] from where the last call stopped, wrapping round as often as needed. */
    fun fill(into: ShortArray) {
        var at = 0
        while (at < into.size) {
            val n = minOf(into.size - at, clip.size - next)
            System.arraycopy(clip, next, into, at, n)
            at += n
            next = (next + n) % clip.size
        }
    }
}
