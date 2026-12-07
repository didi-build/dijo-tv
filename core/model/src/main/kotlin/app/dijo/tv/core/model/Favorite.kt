package app.dijo.tv.core.model

/** One entry in Kojo's favorites row: an installed app or an HDMI input. */
sealed interface FavoriteRef {
    /** Identity for lists and comparisons: an input is the same favorite whatever it is named. */
    val key: String

    data class App(val packageName: String) : FavoriteRef {
        override val key: String get() = "app:$packageName"
    }

    /** [name] is what Kojo calls the device on that port ("PlayStation"); null shows "HDMI n". */
    data class Input(val hdmiPort: Int, val name: String? = null) : FavoriteRef {
        override val key: String get() = "input:$hdmiPort"
    }
}

/** Hold OK in All apps: removes [ref] if it is in the list, otherwise adds it at the end. */
fun List<FavoriteRef>.toggled(ref: FavoriteRef): List<FavoriteRef> =
    if (any { it.key == ref.key }) filterNot { it.key == ref.key } else this + ref

/**
 * Favorites as stored text, one per line: `app:<package>` or `input:<port>:<name>`.
 * Package names never contain ':' or line breaks; input names have line breaks removed.
 */
object FavoriteCodec {
    fun encode(refs: List<FavoriteRef>): String = refs.joinToString("\n") { ref ->
        when (ref) {
            is FavoriteRef.App -> "app:${ref.packageName}"
            is FavoriteRef.Input -> "input:${ref.hdmiPort}:${ref.name.orEmpty().replace(Regex("[\\r\\n]"), " ")}"
        }
    }

    /** Lines it does not understand are skipped, so a newer format never crashes an older build. */
    fun decode(text: String): List<FavoriteRef> = text.lineSequence().mapNotNull { line ->
        val parts = line.split(":", limit = 3)
        when {
            parts.size == 2 && parts[0] == "app" && parts[1].isNotBlank() -> FavoriteRef.App(parts[1])
            parts.size == 3 && parts[0] == "input" ->
                parts[1].toIntOrNull()?.let { FavoriteRef.Input(it, parts[2].ifBlank { null }) }
            else -> null
        }
    }.toList()
}
