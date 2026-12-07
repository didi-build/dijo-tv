package app.dijo.tv.feature.home

import app.dijo.tv.core.model.FavoriteRef
import app.dijo.tv.system.tv.TvApp
import org.junit.Assert.assertEquals
import org.junit.Test

/** The seam between saved favorites and what is installed on the TV. */
class FavoriteTilesTest {
    private fun app(pkg: String, label: String) = TvApp(pkg, label, banner = null, icon = null)

    private val installed = listOf(app("com.netflix.ninja", "Netflix"), app("com.google.android.youtube.tv", "YouTube"))

    @Test fun `keeps Kojo's order, not the installed order`() {
        val tiles = favoriteTiles(
            listOf(FavoriteRef.App("com.google.android.youtube.tv"), FavoriteRef.App("com.netflix.ninja")),
            installed,
        )
        assertEquals(listOf("YouTube", "Netflix"), tiles.map { it.label })
    }

    @Test fun `leaves out a favorite whose app is not installed`() {
        val tiles = favoriteTiles(listOf(FavoriteRef.App("gone.app"), FavoriteRef.App("com.netflix.ninja")), installed)
        assertEquals(listOf("Netflix"), tiles.map { it.label })
    }

    @Test fun `named input shows its name with the port as caption`() {
        val tile = favoriteTiles(listOf(FavoriteRef.Input(3, "PlayStation")), emptyList()).single() as FavoriteTile.Input
        assertEquals("PlayStation", tile.label)
        assertEquals("HDMI 3", tile.caption)
    }

    @Test fun `the config's name for a port wins over the saved one`() {
        val tile = favoriteTiles(listOf(FavoriteRef.Input(3, "PlayStation")), emptyList(), listOf(FavoriteRef.Input(3, "PS5")))
            .single() as FavoriteTile.Input
        assertEquals("PS5", tile.label)
    }

    @Test fun `unnamed input shows the port alone`() {
        val tile = favoriteTiles(listOf(FavoriteRef.Input(1)), emptyList()).single() as FavoriteTile.Input
        assertEquals("HDMI 1", tile.label)
        assertEquals(null, tile.caption)
    }
}
