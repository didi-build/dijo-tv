package app.dijo.tv.feature.home.music

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class LoopFeedTest {
    private val clip = shortArrayOf(1, 2, 3, 4, 5)

    @Test fun `chunks run on from one call to the next`() {
        val feed = LoopFeed(clip)
        val chunk = ShortArray(2)
        feed.fill(chunk); assertContentEquals(shortArrayOf(1, 2), chunk)
        feed.fill(chunk); assertContentEquals(shortArrayOf(3, 4), chunk)
    }

    @Test fun `the last sample is followed straight by the first, no gap at the join`() {
        val feed = LoopFeed(clip)
        val chunk = ShortArray(4)
        feed.fill(chunk)
        feed.fill(chunk)
        assertContentEquals(shortArrayOf(5, 1, 2, 3), chunk)
    }

    @Test fun `a chunk longer than the clip wraps as many times as it needs`() {
        val feed = LoopFeed(clip)
        val chunk = ShortArray(12)
        feed.fill(chunk)
        assertContentEquals(shortArrayOf(1, 2, 3, 4, 5, 1, 2, 3, 4, 5, 1, 2), chunk)
    }

    @Test fun `many chunks in a row are exactly the clip repeated`() {
        val feed = LoopFeed(clip)
        val chunk = ShortArray(3)
        val heard = (1..10).flatMap { feed.fill(chunk); chunk.toList() }
        assertContentEquals((0 until 30).map { clip[it % 5] }, heard)
    }

    @Test fun `an empty clip is refused`() {
        assertFailsWith<IllegalArgumentException> { LoopFeed(ShortArray(0)) }
    }
}
