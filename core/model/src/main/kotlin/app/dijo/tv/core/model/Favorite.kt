package app.dijo.tv.core.model

/** One entry in Kojo's favorites row: an installed app or an HDMI input. */
sealed interface FavoriteRef {
    data class App(val packageName: String) : FavoriteRef
    /** [name] is what Kojo calls the device on that port ("PlayStation"); null shows "HDMI n". */
    data class Input(val hdmiPort: Int, val name: String? = null) : FavoriteRef
}
