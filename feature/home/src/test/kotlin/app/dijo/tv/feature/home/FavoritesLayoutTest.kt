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

    @Test fun lofiFitsSixAndTheSeventhPeeksIn() {
        val lofi = FavoritesLayout.of(HomeTheme.LOFI)
        assertEquals(listOf(30, 24), listOf(lofi.gap, lofi.bottom))
        assertEquals(true, lofi.fadeEdges)
        // On the 1280 px canvas, with the first tile focused: six end inside the screen, the seventh starts 40 px from its edge.
        val size = lofi.tileSize
        val sixthEnds = DijoMetrics.SCREEN_PADDING_H + size.px(DijoMetrics.TILE_WIDTH_FOCUSED) + 5 * size.px(DijoMetrics.TILE_WIDTH) + 5 * lofi.gap
        assertEquals(1210, sixthEnds)
        assertEquals(1240, sixthEnds + lofi.gap)
    }

    @Test fun focusStopsShortOfTheFade() {
        // Already clear: no scroll. Too far right or left: just enough to clear the 120 px fade.
        assertEquals(0f, scrollToClear(offset = 500f, size = 164f, containerSize = 1280f, margin = 120f))
        assertEquals(104f, scrollToClear(offset = 1100f, size = 164f, containerSize = 1280f, margin = 120f))
        assertEquals(-56f, scrollToClear(offset = 64f, size = 164f, containerSize = 1280f, margin = 120f))
        // A tile wider than the space between the fades is left where it is.
        assertEquals(0f, scrollToClear(offset = 0f, size = 1100f, containerSize = 1280f, margin = 120f))
    }

    @Test fun defaultKeepsTodaysRow() {
        val default = FavoritesLayout.of(HomeTheme.DEFAULT)
        assertEquals(TileSize.Standard, default.tileSize)
        assertEquals(false, default.fadeEdges)
        assertEquals(listOf(20, DijoMetrics.FAVORITES_BOTTOM), listOf(default.gap, default.bottom))
    }
}
