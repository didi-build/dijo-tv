@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package app.dijo.tv.feature.home

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.alpha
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
import app.dijo.tv.core.designsystem.remoteClickable
import app.dijo.tv.core.designsystem.rememberAmbientTime

/** What Edit favorites shows: the draft as tiles, the tile held (if any), and where focus starts. */
@Immutable
data class EditUiState(val tiles: List<FavoriteTile>, val held: Int? = null, val startKey: String? = null)

/**
 * Edit favorites (canvas: "Editing favorites"). Every tile jiggles; OK picks one up and drops it,
 * left and right carry the held tile, down reaches the focused tile's Remove tip, and the last tile adds a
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
    val tipFocus = remember { mutableMapOf<String, FocusRequester>() }
    fun tileRequester(key: String) = tileFocus.getOrPut(key) { FocusRequester() }
    fun tipRequester(key: String) = tipFocus.getOrPut(key) { FocusRequester() }
    // After a removal, focus moves to the tile that took its place (or Add favorite when none are left).
    var refocusIndex by remember { mutableStateOf<Int?>(null) }
    // What has focus, for the footer. Focus leaving one part clears it before the next part sets it.
    var liveFocus by remember { mutableStateOf(EditFocus.NONE) }
    fun focusReport(part: EditFocus) = { focused: Boolean ->
        if (focused) liveFocus = part else if (liveFocus == part) liveFocus = EditFocus.NONE
    }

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
            verticalAlignment = Alignment.Top,
            contentPadding = PaddingValues(horizontal = DijoMetrics.SCREEN_PADDING_H.cdp, vertical = SHADOW_ROOM.cdp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 112.cdp)
                .overlapVertically(SHADOW_ROOM.cdp)
                .height((DijoMetrics.TILE_HEIGHT_HELD + TIP_ROOM + 2 * SHADOW_ROOM).cdp),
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
                    tipFocus = tipRequester(key),
                    previewFocus = previewFocus,
                    onTileFocus = focusReport(EditFocus.TILE),
                    onTipFocus = focusReport(EditFocus.REMOVE),
                    onOk = { actions.editPickUpOrDrop(index) },
                    onMove = actions.editMove,
                    onRemove = {
                        refocusIndex = index
                        actions.editRemove(index)
                    },
                )
            }
            item(key = "add") {
                TileSlot {
                    AddFavoriteTile(
                        enabled = enabled && state.held == null,
                        focus = addFocus,
                        onFocus = focusReport(EditFocus.ADD),
                        previewFocused = previewFocus == PreviewFocus.EditAdd,
                        onClick = actions.openAllApps,
                    )
                }
            }
        }

        val focus = when (previewFocus) {
            null -> liveFocus
            is PreviewFocus.Favorite -> EditFocus.TILE
            is PreviewFocus.EditRemove -> EditFocus.REMOVE
            PreviewFocus.EditAdd -> EditFocus.ADD
            else -> EditFocus.NONE
        }
        EditFooter(editHints(focus, holding = state.held != null), Modifier.align(Alignment.BottomStart).padding(start = 64.cdp, end = 64.cdp, bottom = 40.cdp))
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

/** Below each tile: room for its Remove tip, so the row does not move when the tip appears. */
private const val TIP_ROOM = 60

/** A tile's place in the row: the tile centred in the held tile's height, then the tip's room. */
@Composable
private fun TileSlot(tip: @Composable () -> Unit = {}, tile: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(DijoMetrics.TILE_HEIGHT_HELD.cdp), contentAlignment = Alignment.Center) { tile() }
        Box(Modifier.height(TIP_ROOM.cdp), contentAlignment = Alignment.TopCenter) { tip() }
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
    tipFocus: FocusRequester,
    previewFocus: PreviewFocus?,
    onTileFocus: (Boolean) -> Unit,
    onTipFocus: (Boolean) -> Unit,
    onOk: () -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    // Read in onFocusChanged, which runs as focus moves: the tip stays focusable while focus passes
    // from the tile down to it.
    var tileFocused by remember { mutableStateOf(false) }
    var tipFocused by remember { mutableStateOf(false) }
    val previewTip = previewFocus == PreviewFocus.EditRemove(index)
    val focused = tileFocused || previewFocus == PreviewFocus.Favorite(index)
    val showTip = enabled && !anyHeld && (focused || tipFocused || previewTip)
    val look = when {
        held -> TileLook.Held
        focused || tipFocused || previewTip -> TileLook.Focused
        else -> TileLook.Rest
    }
    val bringIntoView = remember { BringIntoViewRequester() }
    val pxPerCanvasPx = with(androidx.compose.ui.platform.LocalDensity.current) { 1.cdp.toPx() }
    val interaction = remember { MutableInteractionSource() }

    // The held tile keeps its place on screen as it moves along the row.
    if (held) LaunchedEffect(index) { bringIntoView.bringIntoView() }

    TileSlot(
        tip = {
            RemoveTip(
                visible = showTip,
                focus = tipFocus,
                tileFocus = tileFocus,
                previewFocused = previewTip,
                onFocusChanged = {
                    tipFocused = it
                    onTipFocus(it)
                },
                onClick = onRemove,
            )
        },
    ) {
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
                        .focusProperties {
                            up = FocusRequester.Cancel
                            down = if (anyHeld) FocusRequester.Cancel else tipFocus
                        }
                        .onFocusChanged {
                            tileFocused = it.isFocused
                            onTileFocus(it.isFocused)
                        }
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
                        .remoteClickable(interaction, enabled = enabled, onClick = onOk),
                )
            }
            if (held) Icon(DijoIcons.ChevronRight, null, tint = Color.White, modifier = Modifier.size(22.cdp))
        }
    }
}

/**
 * "Remove" under the focused tile: a small tip pointing up at it. Down from the tile selects it
 * (red, with the focus ring), OK removes the tile, up goes back. Hidden, it cannot take focus.
 */
@Composable
@Suppress("LongParameterList")
private fun RemoveTip(
    visible: Boolean,
    focus: FocusRequester,
    tileFocus: FocusRequester,
    previewFocused: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    var hasFocus by remember { mutableStateOf(false) }
    val selected = hasFocus || previewFocused
    val fill = if (selected) DijoColors.Danger else DijoColors.BadgeSurface
    val shape = RoundedCornerShape(12.cdp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(top = 6.cdp)
            .alpha(if (visible) 1f else 0f)
            .focusRequester(focus)
            .focusProperties {
                canFocus = visible
                up = tileFocus
                down = FocusRequester.Cancel
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
            }
            .onFocusChanged {
                hasFocus = it.isFocused
                onFocusChanged(it.isFocused)
            }
            .remoteClickable(interaction, enabled = visible, onClick = onClick),
    ) {
        // The caret: a small triangle pointing up at the tile.
        Box(
            Modifier
                .size(width = 16.cdp, height = 8.cdp)
                .drawBehind {
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(size.width / 2, 0f)
                        lineTo(size.width, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                    drawPath(path, fill)
                },
        )
        Row(
            Modifier
                .height(38.cdp)
                .background(fill, shape)
                .border(
                    if (selected) DijoMetrics.FOCUS_BORDER.cdp else 1.cdp,
                    if (selected) DijoColors.FocusBorder else DijoColors.BadgeOutline,
                    shape,
                )
                .padding(horizontal = 14.cdp),
            horizontalArrangement = Arrangement.spacedBy(8.cdp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(DijoIcons.Trash, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.cdp))
            Text("Remove", style = dijoText(DijoText.KeyChip), color = Color.White)
        }
    }
}

/** The last tile: a dashed outline with "+ Add favorite" that opens All apps. */
@Composable
private fun AddFavoriteTile(
    enabled: Boolean,
    focus: FocusRequester,
    onFocus: (Boolean) -> Unit,
    previewFocused: Boolean,
    onClick: () -> Unit,
) {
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
            .onFocusChanged { onFocus(it.isFocused) }
            .remoteClickable(interaction, enabled = enabled, onClick = onClick),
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

/** The key legend at the bottom (canvas footer): only the keys that do something right now. */
@Composable
private fun EditFooter(hints: EditHints, modifier: Modifier = Modifier) {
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
        hints.keys.forEach { KeyHint(it.key, it.label) }
        Spacer(Modifier.weight(1f))
        KeyHint(hints.back.key, hints.back.label)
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
