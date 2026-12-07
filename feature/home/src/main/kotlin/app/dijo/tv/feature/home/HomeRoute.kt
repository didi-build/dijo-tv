package app.dijo.tv.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import app.dijo.tv.core.model.FavoriteRef
import app.dijo.tv.data.favorites.FavoritesRepository
import app.dijo.tv.data.favorites.RecentApps
import app.dijo.tv.system.tv.TvApp
import app.dijo.tv.system.tv.TvApps
import app.dijo.tv.system.tv.TvInputs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where Home's data comes from and how it reaches the TV. Built once by the app. */
class HomeDependencies(
    val favorites: FavoritesRepository,
    val recent: RecentApps,
    val tvApps: TvApps,
    val tvInputs: TvInputs,
    /** The HDMI inputs shown in All apps, with Kojo's names for them. */
    val inputs: List<FavoriteRef.Input>,
)

/** Home wired to the TV: loads installed apps off the main thread, opens what Kojo picks, owns the drawer. */
@Composable
fun HomeRoute(header: HomeUiState, deps: HomeDependencies) {
    val context = LocalContext.current
    val refs by deps.favorites.favorites.collectAsState()
    val recent by deps.recent.recent.collectAsState()
    val installed by produceState<List<TvApp>?>(null, deps.tvApps) {
        value = withContext(Dispatchers.Default) { deps.tvApps.installed() }
    }
    var drawerOpen by rememberSaveable { mutableStateOf(false) }

    // Until apps have loaded, show no tiles rather than a row that fills in one tile at a time.
    val tiles = remember(refs, installed) { installed?.let { favoriteTiles(refs, it) } ?: emptyList() }
    val allApps = remember(drawerOpen, installed, recent, refs) {
        if (drawerOpen) allAppsState(installed.orEmpty(), recent, deps.inputs, refs) else null
    }

    val actions = remember(deps) {
        HomeActions(
            open = { ref ->
                when (ref) {
                    is FavoriteRef.App -> deps.tvApps.launchIntent(ref.packageName)?.let { intent ->
                        deps.recent.recordLaunch(ref.packageName)
                        context.startActivity(intent)
                    }
                    is FavoriteRef.Input -> deps.tvInputs.switchTo(ref.hdmiPort)
                }
            },
            toggleFavorite = deps.favorites::toggle,
            openAllApps = { drawerOpen = true },
            closeAllApps = { drawerOpen = false },
        )
    }

    BackHandler(enabled = drawerOpen) { drawerOpen = false }
    HomeScreen(state = header.copy(favorites = tiles), allApps = allApps, actions = actions)
}
