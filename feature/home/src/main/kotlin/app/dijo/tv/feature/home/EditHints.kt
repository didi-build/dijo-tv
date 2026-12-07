package app.dijo.tv.feature.home

/** What has focus in Edit favorites, for the footer. */
internal enum class EditFocus { NONE, TILE, REMOVE, ADD }

/** One key in the footer: the key's chip and what it does now. */
internal data class KeyHintSpec(val key: String, val label: String)

/** The footer: the keys that do something right now, with Back on its own at the end. */
internal data class EditHints(val keys: List<KeyHintSpec>, val back: KeyHintSpec)

/**
 * The footer follows focus, so it only offers what works at this moment. Back always works: it
 * drops a held tile, otherwise it saves and leaves (see [HomeRoute]).
 */
internal fun editHints(focus: EditFocus, holding: Boolean): EditHints {
    if (holding) {
        return EditHints(listOf(KeyHintSpec("OK", "Drop"), KeyHintSpec("◀ ▶", "Move")), KeyHintSpec("Back", "Drop"))
    }
    val keys = when (focus) {
        EditFocus.TILE -> listOf(KeyHintSpec("OK", "Pick up"), KeyHintSpec("◀ ▶", "Choose"), KeyHintSpec("▼", "Remove"))
        EditFocus.REMOVE -> listOf(KeyHintSpec("OK", "Remove"), KeyHintSpec("▲", "Cancel"))
        EditFocus.ADD -> listOf(KeyHintSpec("OK", "Add favorite"), KeyHintSpec("◀", "Choose"))
        EditFocus.NONE -> emptyList()
    }
    return EditHints(keys, KeyHintSpec("Back", "Done"))
}
