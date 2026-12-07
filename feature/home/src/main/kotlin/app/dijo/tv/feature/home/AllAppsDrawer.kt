package app.dijo.tv.feature.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoIcons
import app.dijo.tv.core.designsystem.DijoMetrics
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.dijoText
import app.dijo.tv.core.designsystem.dropShadow

/** Six grid columns: apps take two (three across), inputs take three (two across), headings all six. */
private const val COLUMNS = 6

/**
 * The All apps sheet on the right. OK opens an item, holding OK adds or removes it as a favorite.
 * The first item takes focus when the sheet opens. Back is handled by the caller (see [HomeRoute]).
 */
@Composable
internal fun AllAppsDrawer(
    state: AllAppsUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    previewFocusKey: String? = null,
) {
    val first = remember { FocusRequester() }
    // The first button of the first non-empty section takes focus when the sheet opens.
    val firstKey = listOf("Recent" to state.recent, "All apps" to state.apps, "Inputs" to state.inputs)
        .firstOrNull { it.second.isNotEmpty() }
        ?.let { (title, items) -> itemKey(title, items.first()) }
    Column(
        modifier
            .width(DijoMetrics.SHEET_WIDTH.cdp)
            .fillMaxHeight()
            .dropShadow(0.cdp, blur = 51.cdp, offsetX = (-30).cdp, offsetY = 0.cdp, alpha = 0.45f)
            .background(DijoColors.Sheet)
            .leftHairline(1.cdp)
            .padding(start = 40.cdp, end = 40.cdp, top = 34.cdp),
        verticalArrangement = Arrangement.spacedBy(12.cdp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Apps", style = dijoText(DijoText.SheetTitle), color = DijoColors.TextPrimary, modifier = Modifier.alignByBaseline())
            Text(
                if (state.choosingFavorites) "OK to add or remove a favorite" else "Hold OK to add or remove a favorite",
                style = dijoText(DijoText.Hint),
                color = DijoColors.TextMuted,
                modifier = Modifier.alignByBaseline(),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(COLUMNS),
            horizontalArrangement = Arrangement.spacedBy(12.cdp),
            verticalArrangement = Arrangement.spacedBy(12.cdp),
            contentPadding = PaddingValues(bottom = 34.cdp),
        ) {
            val choosing = state.choosingFavorites
            section("Recent", state.recent, span = 2, actions, previewFocusKey, firstKey, first, choosing)
            section("All apps", state.apps, span = 2, actions, previewFocusKey, firstKey, first, choosing)
            section("Inputs", state.inputs, span = 3, actions, previewFocusKey, firstKey, first, choosing, compact = true)
        }
    }
    LaunchedEffect(Unit) { first.requestWhenAttached() }
}

/** A heading and its buttons; an empty section (no Recent yet, no inputs) is left out entirely. */
@Suppress("LongParameterList")
private fun LazyGridScope.section(
    title: String,
    items: List<DrawerItem>,
    span: Int,
    actions: HomeActions,
    previewFocusKey: String?,
    firstKey: String?,
    first: FocusRequester,
    choosing: Boolean,
    compact: Boolean = false,
) {
    if (items.isEmpty()) return
    item(key = "h:$title", span = { GridItemSpan(COLUMNS) }, contentType = "heading") {
        Text(
            title,
            // The drawer headings drop the row heading's 0.2 px letter spacing (canvas).
            style = dijoText(DijoText.SectionTitle).copy(letterSpacing = 0.sp),
            color = DijoColors.SectionTitle,
            modifier = Modifier.padding(top = 2.cdp),
        )
    }
    items(items, key = { itemKey(title, it) }, span = { GridItemSpan(span) }, contentType = { "item" }) { item ->
        val key = itemKey(title, item)
        DrawerButton(
            item,
            compact = compact,
            onClick = { if (choosing) actions.toggleFavorite(item.ref) else actions.open(item.ref) },
            onLongClick = { actions.toggleFavorite(item.ref) },
            previewFocused = key == previewFocusKey,
            modifier = if (key == firstKey) Modifier.focusRequester(first) else Modifier,
        )
    }
}

/** The same app can be in Recent and in All apps, so a button's key carries its section. */
internal fun itemKey(section: String, item: DrawerItem): String = "$section:${item.ref.key}"

private fun Modifier.leftHairline(width: Dp): Modifier = drawBehind {
    drawLine(DijoColors.Hairline, Offset(0f, 0f), Offset(0f, size.height), width.toPx())
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerButton(
    item: DrawerItem,
    compact: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    previewFocused: Boolean,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState().value || previewFocused
    val shape = RoundedCornerShape(12.cdp)
    val border = if (focused) DijoMetrics.FOCUS_BORDER else 1
    Box(
        modifier
            .fillMaxWidth()
            .height((if (compact) 56 else 64).cdp)
            .clip(shape)
            .background(if (focused) DijoColors.TileSurfaceFocused else DijoColors.DrawerTile)
            .border(border.cdp, if (focused) DijoColors.FocusBorder else DijoColors.DrawerTileOutline, shape)
            .combinedClickable(interaction, indication = null, onLongClick = onLongClick, onClick = onClick),
    ) {
        Text(
            item.label,
            style = dijoText(if (focused) DijoText.DrawerLabelFocused else DijoText.DrawerLabel),
            color = if (focused) Color.White else DijoColors.TextOnSurface,
            // Long names wrap to a second line, as on the canvas ("Google Play Store").
            maxLines = if (compact) 1 else 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(if (compact) Alignment.CenterStart else Alignment.BottomStart)
                .padding(start = 14.cdp, end = 30.cdp, bottom = if (compact) 0.cdp else 12.cdp),
        )
        // Canvas: a 16 px star 9 px from the top and 10 px from the right, inside the border;
        // vertically centred on the shorter input buttons.
        Icon(
            if (item.isFavorite) DijoIcons.StarFilled else DijoIcons.Star,
            contentDescription = if (item.isFavorite) "Favorite" else "Not a favorite",
            tint = if (item.isFavorite) DijoColors.FavoriteStar else DijoColors.TextMuted,
            modifier = Modifier
                .align(if (compact) Alignment.CenterEnd else Alignment.TopEnd)
                .padding(top = if (compact) 0.cdp else (9 + border).cdp, end = (10 + border).cdp)
                .size(16.cdp),
        )
    }
}
