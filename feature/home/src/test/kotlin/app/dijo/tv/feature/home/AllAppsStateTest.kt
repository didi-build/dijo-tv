package app.dijo.tv.feature.home

import app.dijo.tv.core.model.FavoriteRef
import app.dijo.tv.system.tv.TvApp
import org.junit.Assert.assertEquals
import org.junit.Test

/** The seam between installed apps, launch history, favorites and what the drawer lists. */
class AllAppsStateTest {
    private fun app(pkg: String, label: String) = TvApp(pkg, label, banner = null, icon = null)

    private val installed = listOf(app("tubi", "Tubi"), app("bell", "bell"), app("crave", "Crave"), app("yt", "YouTube"))

    @Test fun `all apps are A to Z, ignoring case and the source order`() {
        val state = allAppsState(installed, emptyList(), emptyList(), emptyList())
        assertEquals(listOf("bell", "Crave", "Tubi", "YouTube"), state.apps.map { it.label })
    }

    @Test fun `recent keeps launch order, skips uninstalled apps and fills one row`() {
        val state = allAppsState(installed, listOf("yt", "gone", "tubi", "crave", "bell"), emptyList(), emptyList())
        assertEquals(listOf("YouTube", "Tubi", "Crave"), state.recent.map { it.label })
    }

    @Test fun `stars follow the favorites, inputs matched by port`() {
        val state = allAppsState(
            installed,
            emptyList(),
            listOf(FavoriteRef.Input(3, "PlayStation"), FavoriteRef.Input(1, "Laptop")),
            listOf(FavoriteRef.App("crave"), FavoriteRef.Input(3)),
        )
        assertEquals(listOf("Crave"), state.apps.filter { it.isFavorite }.map { it.label })
        assertEquals(listOf(true, false), state.inputs.map { it.isFavorite })
    }

    @Test fun `inputs read name and port, or the port alone`() {
        val state = allAppsState(emptyList(), emptyList(), listOf(FavoriteRef.Input(3, "PlayStation"), FavoriteRef.Input(2)), emptyList())
        assertEquals(listOf("PlayStation · HDMI 3", "HDMI 2"), state.inputs.map { it.label })
    }
}
