package app.dijo.tv.feature.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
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
 * board locked on Dec 11 ("Lo-fi favorites · step 2"): 164 px tiles grouped at the left, 24 px from
 * the bottom, so the room above stays open; with the cue locked Dec 25 ("More than six · A"): 30 px
 * gaps, so six fit and a seventh peeks in at the right edge, and [fadeEdges].
 */
internal enum class FavoritesLayout(
    val tileSize: TileSize,
    val gap: Int,
    val headingGap: Int,
    val bottom: Int,
    /**
     * When favorites sit past an edge, the tiles fade out into the room over the last [EDGE_FADE] px
     * there (a fade of the tiles, not a strip over the room), and focus stops short of the fade, so
     * the next tile peeks in.
     */
    val fadeEdges: Boolean,
) {
    Default(TileSize.Standard, gap = 20, headingGap = 12, bottom = DijoMetrics.FAVORITES_BOTTOM, fadeEdges = false),
    Lofi(TileSize.Compact, gap = 30, headingGap = 9, bottom = 24, fadeEdges = true),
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
@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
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
    var rowHasFocus by remember { mutableStateOf(false) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val list = rememberLazyListState()
    val fadeEnd by animateFloatAsState(if (layout.fadeEdges && list.canScrollForward) 1f else 0f, tileMotion(), label = "fadeEnd")
    val fadeStart by animateFloatAsState(if (layout.fadeEdges && list.canScrollBackward) 1f else 0f, tileMotion(), label = "fadeStart")
    val bringIntoView = if (layout.fadeEdges) {
        val margin = with(LocalDensity.current) { EDGE_FADE.cdp.toPx() }
        remember(margin) { ClearOfFade(margin) }
    } else {
        LocalBringIntoViewSpec.current
    }
    Column(modifier) {
        Text(
            "Favorites",
            style = dijoText(DijoText.SectionTitle),
            color = DijoColors.SectionTitle,
            modifier = Modifier.padding(start = DijoMetrics.SCREEN_PADDING_H.cdp),
        )
        Spacer(Modifier.height(layout.headingGap.cdp))
        CompositionLocalProvider(LocalBringIntoViewSpec provides bringIntoView) {
        LazyRow(
            state = list,
            horizontalArrangement = Arrangement.spacedBy(layout.gap.cdp),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = DijoMetrics.SCREEN_PADDING_H.cdp, vertical = SHADOW_ROOM.cdp),
            modifier = Modifier
                .overlapVertically(SHADOW_ROOM.cdp)
                .height((layout.tileSize.px(DijoMetrics.TILE_HEIGHT_FOCUSED) + 2 * SHADOW_ROOM).cdp)
                .fadeEdges(EDGE_FADE.cdp, { fadeStart }, { fadeEnd })
                .onFocusChanged { rowHasFocus = it.hasFocus }
                .focusRestorer { first },
        ) {
            itemsIndexed(tiles, key = { _, tile -> tile.ref.key }) { index, tile ->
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
    }
    // When Home opens, and whenever the launcher comes back to the front, the first tile takes focus.
    // Favorites load a moment after the first frame, so Android has usually focused the All apps
    // button by then; the window gaining focus can also undo a request made before it. Coming back
    // with focus already in the row keeps the tile Kojo was on; an open sheet keeps its own focus.
    LaunchedEffect(windowFocused) {
        if (windowFocused && enabled && !rowHasFocus) first.requestWhenAttached()
    }
}

/** How wide the fade at an edge of the row is, in canvas pixels ("More than six · A"). */
internal const val EDGE_FADE = 120

/**
 * Fades the tiles out toward the left and right edges: [start] and [end] (0 to 1) say how strongly.
 * Drawn as a mask on the row's own layer, so the room behind shows through and no edge is drawn.
 */
private fun Modifier.fadeEdges(width: Dp, start: () -> Float, end: () -> Float): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val w = width.toPx()
            val s = start()
            val e = end()
            if (s > 0f) {
                drawRect(
                    Brush.horizontalGradient(0f to Color.Black.copy(alpha = 1f - s), 1f to Color.Black, startX = 0f, endX = w),
                    size = Size(w, size.height),
                    blendMode = BlendMode.DstIn,
                )
            }
            if (e > 0f) {
                drawRect(
                    Brush.horizontalGradient(0f to Color.Black, 1f to Color.Black.copy(alpha = 1f - e), startX = size.width - w, endX = size.width),
                    topLeft = Offset(size.width - w, 0f),
                    size = Size(w, size.height),
                    blendMode = BlendMode.DstIn,
                )
            }
        }

/**
 * Scrolls the row only as far as keeps the focused tile [margin] px clear of both edges, so it never
 * sits in the fade and the next tile peeks in. A tile already clear does not scroll the row.
 */
@OptIn(ExperimentalFoundationApi::class)
internal class ClearOfFade(private val margin: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        scrollToClear(offset, size, containerSize, margin)
}

/** How far to scroll so [offset]..[offset]+[size] sits within [margin] of both ends of [containerSize]. */
internal fun scrollToClear(offset: Float, size: Float, containerSize: Float, margin: Float): Float {
    val end = offset + size
    return when {
        size > containerSize - 2 * margin -> 0f
        offset < margin -> offset - margin
        end > containerSize - margin -> end - (containerSize - margin)
        else -> 0f
    }
}
