package app.dijo.tv.feature.home

import app.dijo.tv.core.model.FavoriteRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The rules of Edit favorites, on the draft alone. */
class EditSessionTest {
    private val a = FavoriteRef.App("a")
    private val b = FavoriteRef.App("b")
    private val c = FavoriteRef.App("c")
    private val start = EditSession(listOf(a, b, c))

    @Test fun `OK picks a tile up and OK again drops it`() {
        val held = start.pickUpOrDrop(1)
        assertEquals(1, held.held)
        assertNull(held.pickUpOrDrop(1).held)
    }

    @Test fun `a held tile moves with left and right and stays held`() {
        val moved = start.pickUpOrDrop(0).moveHeld(+1).moveHeld(+1)
        assertEquals(listOf(b, c, a), moved.draft)
        assertEquals(2, moved.held)
    }

    @Test fun `moving stops at either end`() {
        assertEquals(start.pickUpOrDrop(0), start.pickUpOrDrop(0).moveHeld(-1))
        assertEquals(listOf(a, b, c), start.pickUpOrDrop(2).moveHeld(+1).draft)
    }

    @Test fun `left and right do nothing to the order while no tile is held`() {
        assertEquals(start, start.moveHeld(+1))
    }

    @Test fun `remove takes the tile out of the draft`() {
        assertEquals(listOf(a, c), start.remove(1).draft)
    }

    @Test fun `back drops the held tile where it is`() {
        val dropped = start.pickUpOrDrop(0).moveHeld(+1).drop()
        assertEquals(listOf(b, a, c), dropped.draft)
        assertNull(dropped.held)
    }

    @Test fun `add favorite appends to the draft, and toggling again removes it`() {
        val d = FavoriteRef.App("d")
        assertEquals(listOf(a, b, c, d), start.toggle(d).draft)
        assertEquals(listOf(a, b, c), start.toggle(d).toggle(d).draft)
    }
}
