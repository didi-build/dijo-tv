package app.dijo.tv.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoIcons
import app.dijo.tv.core.designsystem.DijoMetrics
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.EaseInOut
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.dijoText

/** Room above and below the tiles so the focused tile's shadow is not clipped by the row. */
private const val SHADOW_ROOM = 40

/**
 * The favorites row: a "Favorites" heading and one tile per favorite, left to right.
 * The first tile takes focus when Home opens; coming back to the row returns to the last tile focused.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun FavoritesRow(
    tiles: List<FavoriteTile>,
    onOpen: (FavoriteTile) -> Unit,
    modifier: Modifier = Modifier,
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
            itemsIndexed(tiles, key = { _, tile -> tile.ref.toString() }) { index, tile ->
                FavoriteTileView(
                    tile,
                    onClick = { onOpen(tile) },
                    previewFocused = index == previewFocusIndex,
                    modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                )
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}

/** Lays this out as if it were [room] shorter at the top and bottom, while still drawing into that room. */
private fun Modifier.overlapVertically(room: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val px = room.roundToPx()
    layout(placeable.width, placeable.height - 2 * px) { placeable.place(0, -px) }
}

/**
 * The canvas's `box-shadow: 0 18px 40px rgba(0,0,0,.45)`, drawn only outside the tile. Compose's elevation
 * shadow would show through the focused tile's see-through surface.
 */
private fun Modifier.outsideShadow(radius: Dp, blur: Dp, offsetY: Dp): Modifier = drawBehind {
    val r = radius.toPx()
    val tile = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
    val paint = android.graphics.Paint().apply {
        color = Color.Black.toArgb()
        // CSS blur 40 px is a Gaussian with sigma 20; Android's shadow radius is about sigma / 0.57735.
        setShadowLayer(blur.toPx(), 0f, offsetY.toPx(), Color.Black.copy(alpha = 0.45f).toArgb())
    }
    clipPath(tile, ClipOp.Difference) {
        drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint) }
    }
}

@Composable
private fun FavoriteTileView(
    tile: FavoriteTile,
    onClick: () -> Unit,
    previewFocused: Boolean,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hasFocus by interaction.collectIsFocusedAsState()
    val focused = hasFocus || previewFocused
    // Screenshots capture one frame, so they show the end state instead of the first frame of the grow.
    val still = LocalInspectionMode.current
    fun <T> motion(): AnimationSpec<T> = if (still) snap() else tween(160, easing = EaseInOut)

    val width by animateDpAsState(
        (if (focused) DijoMetrics.TILE_WIDTH_FOCUSED else DijoMetrics.TILE_WIDTH).cdp, motion(), label = "w",
    )
    val height by animateDpAsState(
        (if (focused) DijoMetrics.TILE_HEIGHT_FOCUSED else DijoMetrics.TILE_HEIGHT).cdp, motion(), label = "h",
    )
    val surface = when {
        tile is FavoriteTile.Input -> DijoColors.InputTile
        focused -> DijoColors.TileSurfaceFocused
        else -> DijoColors.TileSurface
    }
    val background by animateColorAsState(surface, motion(), label = "bg")
    val shape = RoundedCornerShape(DijoMetrics.TILE_RADIUS.cdp)

    Box(
        modifier
            .size(width, height)
            .then(if (focused) Modifier.outsideShadow(DijoMetrics.TILE_RADIUS.cdp, blur = 34.cdp, offsetY = 18.cdp) else Modifier)
            .clip(shape)
            .background(background)
            .clickable(interaction, indication = null, onClick = onClick),
    ) {
        val banner = (tile as? FavoriteTile.App)?.banner
        if (banner != null) {
            Image(banner, contentDescription = tile.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            TileContent(tile, focused)
        }
        Box(
            Modifier
                .fillMaxSize()
                .border(
                    if (focused) DijoMetrics.FOCUS_BORDER.cdp else 1.cdp,
                    if (focused) DijoColors.FocusBorder else DijoColors.Hairline,
                    shape,
                ),
        )
    }
}

/** A tile without a banner: label at the bottom left; inputs and apps with an icon show it at the top. */
@Composable
private fun TileContent(tile: FavoriteTile, focused: Boolean) {
    val labelStyle = dijoText(if (focused) DijoText.TileLabelFocused else DijoText.TileLabel)
    val labelColor = if (focused) Color.White else DijoColors.TextOnSurface
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.cdp, vertical = 14.cdp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        when (tile) {
            is FavoriteTile.Input -> Icon(DijoIcons.Gamepad, null, tint = labelColor, modifier = Modifier.size(28.cdp))
            is FavoriteTile.App -> tile.icon?.let {
                Image(it, null, modifier = Modifier.size(28.cdp).clip(RoundedCornerShape(6.cdp)))
            } ?: Spacer(Modifier)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.cdp)) {
            Text(tile.label, style = labelStyle, color = labelColor, maxLines = 1)
            (tile as? FavoriteTile.Input)?.caption?.let {
                Text(it, style = dijoText(DijoText.TileCaption), color = DijoColors.TextMuted, maxLines = 1)
            }
        }
    }
}
