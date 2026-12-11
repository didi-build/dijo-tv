package app.dijo.tv.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoIcons
import app.dijo.tv.core.designsystem.DijoMetrics
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.EaseInOut
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.dijoText
import app.dijo.tv.core.designsystem.dropShadow

/** How a favorite tile is drawn: resting, focused (Home and Edit), or picked up in Edit favorites. */
internal enum class TileLook(val width: Int, val height: Int, val labelRole: DijoText) {
    Rest(DijoMetrics.TILE_WIDTH, DijoMetrics.TILE_HEIGHT, DijoText.TileLabel),
    Focused(DijoMetrics.TILE_WIDTH_FOCUSED, DijoMetrics.TILE_HEIGHT_FOCUSED, DijoText.TileLabelFocused),
    Held(DijoMetrics.TILE_WIDTH_HELD, DijoMetrics.TILE_HEIGHT_HELD, DijoText.TileLabelHeld),
}

/**
 * How big a favorite tile is drawn: [Standard] everywhere, [Compact] in the Lo-fi theme's row
 * (canvas "Lo-fi favorites · step 2": 164 px wide at rest). Every length, the label and the shadow
 * scale by [factor] from the standard tile, rounded to whole canvas pixels as on the board.
 */
internal enum class TileSize(val factor: Float) {
    Standard(1f),
    Compact(164f / DijoMetrics.TILE_WIDTH),
    ;

    fun px(standard: Int): Int = Math.round(standard * factor)
    fun px(standard: Float): Int = Math.round(standard * factor)
}

/** Screenshots capture one frame, so they show the end state instead of the first frame of a change. */
@Composable
internal fun <T> tileMotion(): AnimationSpec<T> = if (LocalInspectionMode.current) snap() else tween(160, easing = EaseInOut)

/**
 * The face of one favorite tile: size, surface, banner or label, border and shadow for [look].
 * Interaction (focus, OK, hold OK) is added by the caller through [modifier].
 */
@Composable
internal fun TileFace(tile: FavoriteTile, look: TileLook, modifier: Modifier = Modifier, size: TileSize = TileSize.Standard) {
    val width by animateDpAsState(size.px(look.width).cdp, tileMotion(), label = "w")
    val height by animateDpAsState(size.px(look.height).cdp, tileMotion(), label = "h")
    val surface = when {
        tile is FavoriteTile.Input -> DijoColors.InputTile
        look == TileLook.Held -> DijoColors.TileSurfaceHeld
        look == TileLook.Focused -> DijoColors.TileSurfaceFocused
        else -> DijoColors.TileSurface
    }
    val background by animateColorAsState(surface, tileMotion(), label = "bg")
    val radius = size.px(DijoMetrics.TILE_RADIUS).cdp
    val shape = RoundedCornerShape(radius)
    val raised = look != TileLook.Rest

    Box(
        modifier
            .size(width, height)
            .then(
                when (look) {
                    // Canvas: 0 18px 40px rgba(0,0,0,.45) focused; 0 26px 50px rgba(0,0,0,.55) held.
                    TileLook.Focused -> Modifier.dropShadow(radius, size.px(34).cdp, 0.cdp, size.px(18).cdp, 0.45f)
                    TileLook.Held -> Modifier.dropShadow(radius, size.px(43).cdp, 0.cdp, size.px(26).cdp, 0.55f)
                    TileLook.Rest -> Modifier
                },
            )
            .clip(shape)
            .background(background),
    ) {
        val banner = (tile as? FavoriteTile.App)?.banner
        if (banner != null) {
            Image(banner, contentDescription = tile.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            TileContent(tile, look, raised, size)
        }
        Box(
            Modifier
                .fillMaxSize()
                .border(
                    if (raised) DijoMetrics.FOCUS_BORDER.cdp else 1.cdp,
                    if (raised) DijoColors.FocusBorder else DijoColors.Hairline,
                    shape,
                ),
        )
    }
}

/** A tile without a banner: label at the bottom left; inputs and apps with an icon show it at the top. */
@Composable
private fun TileContent(tile: FavoriteTile, look: TileLook, raised: Boolean, size: TileSize) {
    val labelColor = if (raised) Color.White else DijoColors.TextOnSurface
    val icon = size.px(28).cdp
    Column(
        Modifier.fillMaxSize().padding(horizontal = size.px(16).cdp, vertical = size.px(14).cdp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        when (tile) {
            is FavoriteTile.Input -> Icon(DijoIcons.Gamepad, null, tint = labelColor, modifier = Modifier.size(icon))
            is FavoriteTile.App -> tile.icon?.let {
                Image(it, null, modifier = Modifier.size(icon).clip(RoundedCornerShape(size.px(6).cdp)))
            } ?: Spacer(Modifier)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.cdp)) {
            Text(tile.label, style = tileText(look.labelRole, size.px(look.labelRole.canvasSize)), color = labelColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            (tile as? FavoriteTile.Input)?.caption?.let {
                // The board keeps the caption at 11 px or more so "HDMI 3" stays readable.
                val caption = tileText(DijoText.TileCaption, maxOf(11, size.px(DijoText.TileCaption.canvasSize)))
                Text(it, style = caption, color = DijoColors.TextMuted, maxLines = 1)
            }
        }
    }
}

/** [role]'s style drawn at [canvasPx] canvas pixels instead of its own size. */
@Composable
private fun tileText(role: DijoText, canvasPx: Int): TextStyle {
    val style = dijoText(role)
    return if (canvasPx.toFloat() == role.canvasSize) style else style.copy(fontSize = style.fontSize * (canvasPx / role.canvasSize))
}

/** Room above and below a tile row so focused and held tiles' shadows are not clipped by the row. */
internal const val SHADOW_ROOM = 40

/** Lays this out as if it were [room] shorter at the top and bottom, while still drawing into that room. */
internal fun Modifier.overlapVertically(room: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val px = room.roundToPx()
    layout(placeable.width, placeable.height - 2 * px) { placeable.place(0, -px) }
}
