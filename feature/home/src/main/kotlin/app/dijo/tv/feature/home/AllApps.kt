package app.dijo.tv.feature.home

import androidx.compose.runtime.Immutable
import app.dijo.tv.core.model.FavoriteRef
import app.dijo.tv.system.tv.TvApp

/** One button in the All apps drawer. */
@Immutable
data class DrawerItem(val ref: FavoriteRef, val label: String, val isFavorite: Boolean)

/** The All apps drawer: Recent (one row), every app A to Z, then the HDMI inputs. */
@Immutable
data class AllAppsUiState(
    val recent: List<DrawerItem>,
    val apps: List<DrawerItem>,
    val inputs: List<DrawerItem>,
    /** Opened from Add favorite in Edit favorites: plain OK adds or removes instead of opening. */
    val choosingFavorites: Boolean = false,
) {
    companion object {
        /** Recent is one row of the three-column grid. */
        const val RECENT_COUNT = 3
    }
}

/**
 * Builds the drawer. [recentPackages] is most recent first; apps uninstalled since are skipped.
 * [installed] is sorted again here so A to Z never depends on the source's order.
 */
fun allAppsState(
    installed: List<TvApp>,
    recentPackages: List<String>,
    inputs: List<FavoriteRef.Input>,
    favorites: List<FavoriteRef>,
    choosingFavorites: Boolean = false,
): AllAppsUiState {
    val favoriteKeys = favorites.mapTo(HashSet()) { it.key }
    val byPackage = installed.associateBy { it.packageName }
    fun item(app: TvApp): DrawerItem {
        val ref = FavoriteRef.App(app.packageName)
        return DrawerItem(ref, app.label, ref.key in favoriteKeys)
    }
    return AllAppsUiState(
        recent = recentPackages.mapNotNull(byPackage::get).take(AllAppsUiState.RECENT_COUNT).map(::item),
        apps = installed.sortedBy { it.label.lowercase() }.map(::item),
        inputs = inputs.map { input ->
            val port = "HDMI ${input.hdmiPort}"
            DrawerItem(input, if (input.name.isNullOrBlank()) port else "${input.name} \u00B7 $port", input.key in favoriteKeys)
        },
        choosingFavorites = choosingFavorites,
    )
}
