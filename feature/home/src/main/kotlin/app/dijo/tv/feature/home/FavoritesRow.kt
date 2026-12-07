package app.dijo.tv.feature.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.requestWhenAttached
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoMetrics
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.dijoText

/**
 * The favorites row: a "Favorites" heading and one tile per favorite, left to right. OK opens a tile,
 * holding OK starts Edit favorites. The first tile takes focus when Home opens; coming back to the
 * row returns to the last tile focused.
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun FavoritesRow(
    tiles: List<FavoriteTile>,
    onOpen: (FavoriteTile) -> Unit,
    onHold: (FavoriteTile) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    previewFocusIndex: Int? = null,
) {
    if (tiles.isEmpty()) return
    val first = remember { FocusRequester() }
    Column(modifier) {
        Text(
            "Favorites",
            style = dijoText(DijoText.SectionTitle),
            color = DijoColors.SectionTitle,
            modifier = Modifier.padding(start = DijoMetrics.SCREEN_PADDING_H.cdp),
        )
        Spacer(Modifier.height(12.cdp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(20.cdp),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = DijoMetrics.SCREEN_PADDING_H.cdp, vertical = SHADOW_ROOM.cdp),
            modifier = Modifier
                .overlapVertically(SHADOW_ROOM.cdp)
                .height((DijoMetrics.TILE_HEIGHT_FOCUSED + 2 * SHADOW_ROOM).cdp)
                .focusRestorer { first },
        ) {
            itemsIndexed(tiles, key = { _, tile -> tile.ref.key }) { index, tile ->
                val interaction = remember { MutableInteractionSource() }
                val focused = interaction.collectIsFocusedAsState().value || index == previewFocusIndex
                TileFace(
                    tile,
                    if (focused) TileLook.Focused else TileLook.Rest,
                    modifier = (if (index == 0) Modifier.focusRequester(first) else Modifier)
                        .combinedClickable(
                            interaction,
                            indication = null,
                            enabled = enabled,
                            onLongClick = { onHold(tile) },
                            onClick = { onOpen(tile) },
                        ),
                )
            }
        }
    }
    LaunchedEffect(Unit) { first.requestWhenAttached() }
}
