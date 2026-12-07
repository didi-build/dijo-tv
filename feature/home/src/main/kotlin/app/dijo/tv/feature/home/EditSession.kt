package app.dijo.tv.feature.home

import app.dijo.tv.core.model.FavoriteRef
import app.dijo.tv.core.model.toggled

/**
 * Edit favorites as a draft: nothing is saved until Done. [held] is the index of the tile Kojo has
 * picked up, or null. Every change returns a new session, so the rules are tested without a screen.
 */
data class EditSession(val draft: List<FavoriteRef>, val held: Int? = null) {
    /** OK on a tile: picks it up, or drops the tile already held. */
    fun pickUpOrDrop(index: Int): EditSession =
        if (held != null) copy(held = null) else copy(held = index.takeIf { it in draft.indices })

    /** Back while holding a tile: drops it where it is now. */
    fun drop(): EditSession = copy(held = null)

    /** Left or right while holding: the tile swaps with its neighbour. Stops at either end. */
    fun moveHeld(delta: Int): EditSession {
        val from = held ?: return this
        val to = (from + delta).coerceIn(draft.indices)
        if (to == from) return this
        val moved = draft.toMutableList().apply { add(to, removeAt(from)) }
        return EditSession(moved, held = to)
    }

    /** OK on a tile's remove badge. */
    fun remove(index: Int): EditSession {
        if (index !in draft.indices) return this
        return EditSession(draft.filterIndexed { i, _ -> i != index }, held = null)
    }

    /** Add favorite opens All apps; OK there adds or removes an item from the draft. */
    fun toggle(ref: FavoriteRef): EditSession = EditSession(draft.toggled(ref), held = null)
}
