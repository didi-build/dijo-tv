package app.dijo.tv.feature.home

import app.dijo.tv.core.designsystem.DijoMetrics
import app.dijo.tv.core.model.HomeTheme
import org.junit.Assert.assertEquals
import org.junit.Test

/** The Lo-fi row matches the board locked on Dec 11 ("Lo-fi favorites · step 2"); Default is unchanged. */
class FavoritesLayoutTest {
    @Test fun lofiTilesMatchTheBoard() {
        val size = FavoritesLayout.of(HomeTheme.LOFI).tileSize
        assertEquals(164 to 92, size.px(DijoMetrics.TILE_WIDTH) to size.px(DijoMetrics.TILE_HEIGHT))
        assertEquals(176 to 99, size.px(DijoMetrics.TILE_WIDTH_FOCUSED) to size.px(DijoMetrics.TILE_HEIGHT_FOCUSED))
        assertEquals(10, size.px(DijoMetrics.TILE_RADIUS))
    }

    @Test fun lofiShowsFiveFavoritesWithWideGapsNearTheBottom() {
        val lofi = FavoritesLayout.of(HomeTheme.LOFI)
        assertEquals(listOf(5, 40, 24), listOf(lofi.maxTiles, lofi.gap, lofi.bottom))
    }

    @Test fun defaultKeepsTodaysRow() {
        val default = FavoritesLayout.of(HomeTheme.DEFAULT)
        assertEquals(TileSize.Standard, default.tileSize)
        assertEquals(listOf(20, DijoMetrics.FAVORITES_BOTTOM, Int.MAX_VALUE), listOf(default.gap, default.bottom, default.maxTiles))
    }
}
