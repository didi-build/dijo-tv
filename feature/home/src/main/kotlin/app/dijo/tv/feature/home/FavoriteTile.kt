package app.dijo.tv.feature.home

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.dijo.tv.core.model.FavoriteRef
import app.dijo.tv.system.tv.TvApp

/** What one tile in the favorites row shows. */
@Immutable
sealed interface FavoriteTile {
    val ref: FavoriteRef
    val label: String

    data class App(
        override val ref: FavoriteRef.App,
        override val label: String,
        val banner: ImageBitmap?,
        val icon: ImageBitmap?,
    ) : FavoriteTile

    data class Input(override val ref: FavoriteRef.Input, override val label: String, val caption: String?) : FavoriteTile
}

/**
 * Builds the row from Kojo's saved favorites and the apps installed on the TV.
 * A favorite whose app is no longer installed is left out (it comes back if the app is reinstalled).
 * Input names come from the config's [inputs] when it lists the port, so renaming a device in the
 * config renames its tile too.
 */
fun favoriteTiles(refs: List<FavoriteRef>, installed: List<TvApp>, inputs: List<FavoriteRef.Input> = emptyList()): List<FavoriteTile> {
    val byPackage = installed.associateBy { it.packageName }
    val nameByPort = inputs.associate { it.hdmiPort to it.name }
    return refs.mapNotNull { ref ->
        when (ref) {
            is FavoriteRef.App -> byPackage[ref.packageName]?.let { app ->
                FavoriteTile.App(ref, app.label, app.banner?.asImageBitmap(), app.icon?.asImageBitmap())
            }
            is FavoriteRef.Input -> {
                val port = "HDMI ${ref.hdmiPort}"
                val name = nameByPort[ref.hdmiPort] ?: ref.name
                if (name.isNullOrBlank()) FavoriteTile.Input(ref, port, caption = null)
                else FavoriteTile.Input(ref, name, caption = port)
            }
        }
    }
}
