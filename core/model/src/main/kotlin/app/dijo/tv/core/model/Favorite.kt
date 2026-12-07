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
