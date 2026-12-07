@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package app.dijo.tv.feature.home

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.key
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.requestWhenAttached
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoIcons
import app.dijo.tv.core.designsystem.DijoMetrics
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.dijoText
import app.dijo.tv.core.designsystem.jiggle
import app.dijo.tv.core.designsystem.rememberAmbientTime

/** What Edit favorites shows: the draft as tiles, the tile held (if any), and where focus starts. */
@Immutable
data class EditUiState(val tiles: List<FavoriteTile>, val held: Int? = null, val startKey: String? = null)

/**
 * Edit favorites (canvas: "Editing favorites"). Every tile jiggles; OK picks one up and drops it,
 * left and right carry the held tile, up reaches a tile's remove badge, and the last tile adds a
 * favorite through All apps. Back (drop, then Done) is handled by [HomeRoute].
 */
@Composable
@Suppress("LongParameterList")
internal fun EditFavorites(
    state: EditUiState,
    actions: HomeActions,
    addFocus: FocusRequester,
    enabled: Boolean,
    timeSeconds: Float?,
    previewFocus: PreviewFocus?,
    modifier: Modifier = Modifier,
) {
    val time = rememberAmbientTime(timeSeconds)
    val tileFocus = remember { mutableMapOf<String, FocusRequester>() }
    val badgeFocus = remember { mutableMapOf<String, FocusRequester>() }
    fun tileRequester(key: String) = tileFocus.getOrPut(key) { FocusRequester() }
    fun badgeRequester(key: String) = badgeFocus.getOrPut(key) { FocusRequester() }
    // After a removal, focus moves to the tile that took its place (or Add favorite when none are left).
    var refocusIndex by remember { mutableStateOf<Int?>(null) }

    Box(modifier.fillMaxSize()) {
        Column(
            Modifier.padding(start = 64.cdp, end = 64.cdp, top = 44.cdp),
            verticalArrangement = Arrangement.spacedBy(10.cdp),
        ) {
            Text("Editing favorites", style = dijoText(DijoText.EditTitle), color = DijoColors.TextPrimary)
            Text(
                "Pick a tile up and move it, or remove it. Changes save on Done.",
                style = dijoText(DijoText.EditSubtitle),
                color = DijoColors.TextSecondary,
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(20.cdp),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = DijoMetrics.SCREEN_PADDING_H.cdp, vertical = SHADOW_ROOM.cdp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 144.cdp)
                .overlapVertically(SHADOW_ROOM.cdp)
                .height((DijoMetrics.TILE_HEIGHT_HELD + 2 * SHADOW_ROOM).cdp),
        ) {
            itemsIndexed(state.tiles, key = { _, tile -> tile.ref.key }) { index, tile ->
                val key = tile.ref.key
                EditTile(
                    tile = tile,
                    index = index,
                    held = state.held == index,
                    anyHeld = state.held != null,
                    enabled = enabled,
                    time = time,
                    tileFocus = tileRequester(key),
                    badgeFocus = badgeRequester(key),
                    previewFocus = previewFocus,
                    onOk = { actions.editPickUpOrDrop(index) },
                    onMove = actions.editMove,
                    onRemove = {
                        refocusIndex = index
                        actions.editRemove(index)
                    },
                )
            }
            item(key = "add") {
                AddFavoriteTile(
                    enabled = enabled && state.held == null,
                    focus = addFocus,
                    previewFocused = previewFocus == PreviewFocus.EditAdd,
                    onClick = actions.openAllApps,
                )
            }
        }

        EditFooter(Modifier.align(Alignment.BottomStart).padding(start = 64.cdp, end = 64.cdp, bottom = 40.cdp))
    }

    LaunchedEffect(Unit) {
        val start = state.startKey?.takeIf { k -> state.tiles.any { it.ref.key == k } }
        (start?.let(::tileRequester) ?: state.tiles.firstOrNull()?.ref?.key?.let(::tileRequester) ?: addFocus)
            .requestWhenAttached()
    }
    LaunchedEffect(state.tiles.size, refocusIndex) {
        val removedAt = refocusIndex ?: return@LaunchedEffect
        val target = state.tiles.getOrNull(removedAt.coerceAtMost(state.tiles.lastIndex))
        (target?.let { tileRequester(it.ref.key) } ?: addFocus).requestWhenAttached()
        refocusIndex = null
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
@Suppress("LongParameterList")
private fun EditTile(
    tile: FavoriteTile,
    index: Int,
    held: Boolean,
    anyHeld: Boolean,
    enabled: Boolean,
    time: androidx.compose.runtime.State<Float>,
    tileFocus: FocusRequester,
    badgeFocus: FocusRequester,
    previewFocus: PreviewFocus?,
    onOk: () -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState().value || previewFocus == PreviewFocus.Favorite(index)
    val look = when {
        held -> TileLook.Held
        focused -> TileLook.Focused
        else -> TileLook.Rest
    }
    val bringIntoView = remember { BringIntoViewRequester() }
    val pxPerCanvasPx = with(androidx.compose.ui.platform.LocalDensity.current) { 1.cdp.toPx() }

    // The held tile keeps its place on screen as it moves along the row.
    if (held) LaunchedEffect(index) { bringIntoView.bringIntoView() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.cdp),
        modifier = Modifier.bringIntoViewRequester(bringIntoView),
    ) {
        if (held) Icon(DijoIcons.ChevronLeft, null, tint = Color.White, modifier = Modifier.size(22.cdp))
        Box(
            // Held: lifted 10 px and still. Otherwise every tile jiggles, out of step with its neighbours.
            if (held) Modifier.offset(y = (-10).cdp) else Modifier.jiggle(time, index, pxPerCanvasPx),
        ) {
            TileFace(
                tile,
                look,
                modifier = Modifier
                    .focusRequester(tileFocus)
                    .focusProperties { up = if (anyHeld) FocusRequester.Cancel else badgeFocus }
                    .onPreviewKeyEvent { event ->
                        val delta = when (event.key.nativeKeyCode) {
                            AndroidKeyEvent.KEYCODE_DPAD_LEFT -> -1
                            AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> +1
                            else -> 0
                        }
                        if (!held || delta == 0) return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyDown) onMove(delta)
                        true
                    }
                    .clickable(interaction, indication = null, enabled = enabled, onClick = onOk),
            )
            RemoveBadge(
                focus = badgeFocus,
                tileFocus = tileFocus,
                enabled = enabled && !anyHeld,
                previewFocused = previewFocus == PreviewFocus.EditRemove(index),
                onClick = onRemove,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 10.cdp, y = (-10).cdp),
            )
        }
        if (held) Icon(DijoIcons.ChevronRight, null, tint = Color.White, modifier = Modifier.size(22.cdp))
    }
}

/**
 * The round "–" on each tile's corner (canvas: 30 px, #2A3046, 2 px outline). Focused it takes the
 * white focus ring like every other control; the canvas does not draw that state.
 */
@Composable
private fun RemoveBadge(
    focus: FocusRequester,
    tileFocus: FocusRequester,
    enabled: Boolean,
    previewFocused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState().value || previewFocused
    Box(
        modifier
            .size(30.cdp)
            .clip(CircleShape)
            .background(DijoColors.BadgeSurface)
            .border(
                if (focused) DijoMetrics.FOCUS_BORDER.cdp else 2.cdp,
                if (focused) DijoColors.FocusBorder else DijoColors.BadgeOutline,
                CircleShape,
            )
            .focusRequester(focus)
            .focusProperties {
                down = tileFocus
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
            }
            .clickable(interaction, indication = null, enabled = enabled, onClickLabel = "Remove", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(DijoIcons.Minus, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(14.cdp))
    }
}

/** The last tile: a dashed outline with "+ Add favorite" that opens All apps. */
@Composable
private fun AddFavoriteTile(enabled: Boolean, focus: FocusRequester, previewFocused: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState().value || previewFocused
    val look = if (focused) TileLook.Focused else TileLook.Rest
    val shape = RoundedCornerShape(DijoMetrics.TILE_RADIUS.cdp)
    val color = if (focused) Color.White else DijoColors.SectionTitle
    Row(
        Modifier
            .size(look.width.cdp, look.height.cdp)
            .then(
                if (focused) Modifier.background(DijoColors.TileSurfaceFocused, shape).border(DijoMetrics.FOCUS_BORDER.cdp, Color.White, shape)
                else Modifier.dashedBorder(2.cdp, DijoColors.DashedOutline, DijoMetrics.TILE_RADIUS.cdp)
            )
            .focusRequester(focus)
            .clickable(interaction, indication = null, enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(10.cdp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(DijoIcons.Plus, null, tint = color, modifier = Modifier.size(22.cdp))
        Text("Add favorite", style = dijoText(look.labelRole), color = color, textAlign = TextAlign.Center)
    }
}

/** CSS `2px dashed`: dashes and gaps about three times the stroke width, drawn inside the edge. */
private fun Modifier.dashedBorder(width: Dp, color: Color, radius: Dp): Modifier = drawBehind {
    val w = width.toPx()
    drawRoundRect(
        color = color,
        topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
        size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(radius.toPx() - w / 2),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * w, 3 * w))),
    )
}

/** The key legend at the bottom (canvas footer). */
@Composable
private fun EditFooter(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.cdp)
    Row(
        modifier
            .fillMaxWidth()
            .background(DijoColors.FooterSurface, shape)
            .border(1.cdp, DijoColors.Hairline, shape)
            .padding(horizontal = 22.cdp, vertical = 16.cdp),
        horizontalArrangement = Arrangement.spacedBy(30.cdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KeyHint("OK", "Pick up / drop")
        KeyHint("◀ ▶", "Move")
        KeyHint("▲", "Select remove")
        Spacer(Modifier.weight(1f))
        KeyHint("Back", "Done")
    }
}

@Composable
private fun KeyHint(key: String, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.cdp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .defaultMinSize(minWidth = 34.cdp)
                .height(30.cdp)
                .background(DijoColors.KeyChip, RoundedCornerShape(8.cdp))
                .padding(horizontal = 8.cdp),
            contentAlignment = Alignment.Center,
        ) {
            Text(key, style = dijoText(DijoText.KeyChip), color = Color.White)
        }
        Text(label, style = dijoText(DijoText.Footer), color = DijoColors.FooterText)
    }
}
