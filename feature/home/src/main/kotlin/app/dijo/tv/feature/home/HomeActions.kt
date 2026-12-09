package app.dijo.tv.feature.home

import androidx.compose.runtime.Immutable
import app.dijo.tv.core.model.FavoriteRef

/** What Kojo can do on Home. The screen only reports these; [HomeRoute] carries them out. */
@Immutable
class HomeActions(
    /** OK on a favorite or a drawer item: open the app or switch to the input. */
    val open: (FavoriteRef) -> Unit = {},
    /** Hold OK on a drawer item. */
    val toggleFavorite: (FavoriteRef) -> Unit = {},
    val openAllApps: () -> Unit = {},
    val closeAllApps: () -> Unit = {},
    /** The gear: opens the Settings sheet (Back inside Settings closes it). */
    val openSettings: () -> Unit = {},
    /** The music button: the theme's music on or off (saved on the TV). */
    val toggleMusic: () -> Unit = {},
    /** Hold OK on a Home favorite. */
    val startEditing: (FavoriteRef) -> Unit = {},
    val editPickUpOrDrop: (Int) -> Unit = {},
    val editMove: (Int) -> Unit = {},
    val editRemove: (Int) -> Unit = {},
)

/**
 * Which control screenshot tests draw as focused. A screenshot is one frame, so it cannot show real
 * focus arriving; the app never sets this.
 */
sealed interface PreviewFocus {
    data class Favorite(val index: Int) : PreviewFocus
    data object AllAppsButton : PreviewFocus
    data object MusicButton : PreviewFocus
    data object SettingsButton : PreviewFocus
    data class Drawer(val key: String) : PreviewFocus
    data class EditRemove(val index: Int) : PreviewFocus
    data object EditAdd : PreviewFocus
}
