package app.dijo.tv.feature.home

import org.junit.Assert.assertEquals
import org.junit.Test

/** The Edit favorites footer offers only what works where focus is. */
class EditHintsTest {
    private fun keys(focus: EditFocus, holding: Boolean = false) = editHints(focus, holding).keys.map { "${it.key} ${it.label}" }

    @Test fun `a focused tile can be picked up, left for another, or removed`() {
        assertEquals(listOf("OK Pick up", "◀ ▶ Choose", "▼ Remove"), keys(EditFocus.TILE))
    }

    @Test fun `with Remove selected the only choices are remove or go back up`() {
        assertEquals(listOf("OK Remove", "▲ Cancel"), keys(EditFocus.REMOVE))
    }

    @Test fun `a held tile drops or moves, and Back drops it`() {
        val hints = editHints(EditFocus.TILE, holding = true)
        assertEquals(listOf("OK Drop", "◀ ▶ Move"), hints.keys.map { "${it.key} ${it.label}" })
        assertEquals("Drop", hints.back.label)
    }

    @Test fun `Add favorite opens All apps and only left leads anywhere`() {
        assertEquals(listOf("OK Add favorite", "◀ Choose"), keys(EditFocus.ADD))
    }

    @Test fun `Back is always offered`() {
        EditFocus.entries.forEach { assertEquals("Back", editHints(it, holding = false).back.key) }
    }
}
