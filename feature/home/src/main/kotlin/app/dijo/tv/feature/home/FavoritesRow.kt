package app.dijo.tv.feature.home

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.requestWhenAttached
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoMetrics
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.holdableClickable
import app.dijo.tv.core.designsystem.dijoText
import app.dijo.tv.core.model.HomeTheme

/**
 * How the favorites row is laid out for each Home theme. Default is the original row. Lo-fi is the
 * board locked on Dec 11 ("Lo-fi favorites · step 2"): five favorites at most, 164 px tiles with 40 px
 * gaps, grouped at the left, 24 px from the bottom, so the room above stays open.
 */
internal enum class FavoritesLayout(
    val tileSize: TileSize,
    val gap: Int,
    val headingGap: Int,
    val bottom: Int,
    val maxTiles: Int,
) {
    Default(TileSize.Standard, gap = 20, headingGap = 12, bottom = DijoMetrics.FAVORITES_BOTTOM, maxTiles = Int.MAX_VALUE),
    Lofi(TileSize.Compact, gap = 40, headingGap = 9, bottom = 24, maxTiles = 5),
    ;

    companion object {
        /** While the saved theme is still being read (null), the original row. */
        fun of(theme: HomeTheme?): FavoritesLayout = when (theme) {
            HomeTheme.DEFAULT, null -> Default
            HomeTheme.LOFI -> Lofi
        }
    }
}

/**
 * The favorites row: a "Favorites" heading and one tile per favorite, left to right. OK opens a tile,
 * holding OK starts Edit favorites. The first tile takes focus when Home opens; coming back to the
 * row returns to the last tile focused.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun FavoritesRow(
    tiles: List<FavoriteTile>,
    onOpen: (FavoriteTile) -> Unit,
    onHold: (FavoriteTile) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    previewFocusIndex: Int? = null,
    first: FocusRequester = remember { FocusRequester() },
    /** Where Up goes from any tile: All apps, not whichever header button happens to be nearest. */
    up: FocusRequester? = null,
    layout: FavoritesLayout = FavoritesLayout.Default,
) {
    if (tiles.isEmpty()) return
    val shown = if (tiles.size > layout.maxTiles) tiles.take(layout.maxTiles) else tiles
    var rowHasFocus by remember { mutableStateOf(false) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    Column(modifier) {
        Text(
            "Favorites",
            style = dijoText(DijoText.SectionTitle),
            color = DijoColors.SectionTitle,
            modifier = Modifier.padding(start = DijoMetrics.SCREEN_PADDING_H.cdp),
        )
        Spacer(Modifier.height(layout.headingGap.cdp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(layout.gap.cdp),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = DijoMetrics.SCREEN_PADDING_H.cdp, vertical = SHADOW_ROOM.cdp),
            modifier = Modifier
                .overlapVertically(SHADOW_ROOM.cdp)
                .height((layout.tileSize.px(DijoMetrics.TILE_HEIGHT_FOCUSED) + 2 * SHADOW_ROOM).cdp)
                .onFocusChanged { rowHasFocus = it.hasFocus }
                .focusRestorer { first },
        ) {
            itemsIndexed(shown, key = { _, tile -> tile.ref.key }) { index, tile ->
                val interaction = remember { MutableInteractionSource() }
                val focused = interaction.collectIsFocusedAsState().value || index == previewFocusIndex
                TileFace(
                    tile,
                    if (focused) TileLook.Focused else TileLook.Rest,
                    size = layout.tileSize,
                    modifier = (if (index == 0) Modifier.focusRequester(first) else Modifier)
                        .then(if (up != null) Modifier.focusProperties { this.up = up } else Modifier)
                        .holdableClickable(
                            interaction,
                            enabled = enabled,
                            onHold = { onHold(tile) },
                            onClick = { onOpen(tile) },
                        ),
                )
            }
        }
    }
    // When Home opens, and whenever the launcher comes back to the front, the first tile takes focus.
    // Favorites load a moment after the first frame, so Android has usually focused the All apps
    // button by then; the window gaining focus can also undo a request made before it. Coming back
    // with focus already in the row keeps the tile Kojo was on; an open sheet keeps its own focus.
    LaunchedEffect(windowFocused) {
        if (windowFocused && enabled && !rowHasFocus) first.requestWhenAttached()
    }
}
