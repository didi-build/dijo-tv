package app.dijo.tv.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.dijo.tv.data.favorites.FavoritesRepository
import app.dijo.tv.system.tv.TvApp
import app.dijo.tv.system.tv.TvApps
import app.dijo.tv.system.tv.TvInputs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Home wired to the TV: loads installed apps off the main thread and opens what Kojo picks. */
@Composable
fun HomeRoute(header: HomeUiState, favorites: FavoritesRepository, tvApps: TvApps, inputs: TvInputs) {
    val context = LocalContext.current
    val refs by favorites.favorites.collectAsState()
    val installed by produceState<List<TvApp>?>(null, tvApps) {
        value = withContext(Dispatchers.Default) { tvApps.installed() }
    }
    // Until apps have loaded, show no tiles rather than a row that fills in one tile at a time.
    val tiles = remember(refs, installed) { installed?.let { favoriteTiles(refs, it) } ?: emptyList() }

    HomeScreen(
        state = header.copy(favorites = tiles),
        onOpenFavorite = { tile ->
            when (tile) {
                is FavoriteTile.App -> tvApps.launchIntent(tile.ref.packageName)?.let(context::startActivity)
                is FavoriteTile.Input -> inputs.switchTo(tile.ref.hdmiPort)
            }
        },
    )
}
