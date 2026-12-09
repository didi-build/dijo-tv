package app.dijo.tv.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoIcons
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.SideSheet
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.dijoText
import app.dijo.tv.core.model.HomeTheme

/** Each theme's name and descriptions, as on the canvas boards. */
internal object ThemeText {
    fun name(theme: HomeTheme) = when (theme) {
        HomeTheme.DEFAULT -> "Default"
        HomeTheme.LOFI -> "Lo-fi"
    }

    /** The short line on the Settings sheet's row. */
    fun short(theme: HomeTheme) = when (theme) {
        HomeTheme.DEFAULT -> "Soft colours"
        HomeTheme.LOFI -> "Cozy room, follows the sky"
    }

    /** The longer line on the theme page. */
    fun long(theme: HomeTheme) = when (theme) {
        HomeTheme.DEFAULT -> "Soft colours that drift slowly"
        HomeTheme.LOFI -> "A cozy room. The window follows the time of day and the weather"
    }
}

/**
 * The Settings sheet's "Home screen theme" row (canvas board "Settings sheet · LOCKED Dec 9"): a small
 * preview of the theme in use, its name large, a short description and a chevron. OK opens the page.
 */
@Composable
internal fun ThemeRow(theme: HomeTheme, onClick: () -> Unit, previewFocused: Boolean, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState().value || previewFocused
    Row(
        modifier
            .fillMaxWidth()
            .settingsSurface(focused, 18.cdp, DijoColors.SettingsTile, DijoColors.DrawerTileOutline)
            .clickable(interaction, indication = null, onClickLabel = "Choose", onClick = onClick)
            .padding(start = 14.cdp, end = 22.cdp, top = 14.cdp, bottom = 14.cdp),
        horizontalArrangement = Arrangement.spacedBy(18.cdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThemePreview(theme, width = 128.cdp, radius = 10.cdp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.cdp)) {
            val muted = if (focused) DijoColors.TextSecondary else DijoColors.TextMuted
            Text("Home screen theme", style = dijoText(DijoText.RowOverline), color = muted)
            Text(ThemeText.name(theme), style = dijoText(DijoText.CardTitle), color = rowText(focused))
            Text(ThemeText.short(theme), style = dijoText(DijoText.TileDetail), color = muted)
        }
        Icon(DijoIcons.ChevronRight, contentDescription = null, tint = rowText(focused), modifier = Modifier.size(22.cdp))
    }
}

/**
 * Settings › Home screen theme (canvas board "Settings › Home screen theme · LOCKED Dec 9"): one row
 * per theme with a large preview, its name and description; the one in use has a check and "In use".
 * OK switches at once, with no confirm; Home changes behind the sheet. [inUseRow] takes focus when the
 * page opens. Back is handled by the caller.
 */
@Composable
fun ThemePage(
    inUse: HomeTheme,
    onChoose: (HomeTheme) -> Unit,
    modifier: Modifier = Modifier,
    inUseRow: FocusRequester = remember { FocusRequester() },
    previewFocus: HomeTheme? = null,
) {
    // The board's gaps: 16 px, less 6 above the title and 4 above the caption, plus 8 below it.
    SideSheet(modifier, spacing = 0.cdp, top = 30.cdp) {
        BackHint()
        Spacer(Modifier.height(10.cdp))
        Text("Home screen theme", style = dijoText(DijoText.SheetTitle), color = DijoColors.TextPrimary)
        Spacer(Modifier.height(12.cdp))
        Text("Changes right away. You can see it behind this panel.", style = dijoText(DijoText.Hint), color = DijoColors.TextMuted)
        Spacer(Modifier.height(24.cdp))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(16.cdp)) {
            HomeTheme.entries.forEach { theme ->
                ThemeOption(
                    theme,
                    selected = theme == inUse,
                    onClick = { onChoose(theme) },
                    previewFocused = previewFocus == theme,
                    modifier = if (theme == inUse) Modifier.focusRequester(inUseRow) else Modifier,
                )
            }
        }
    }
}

@Composable
private fun ThemeOption(theme: HomeTheme, selected: Boolean, onClick: () -> Unit, previewFocused: Boolean, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState().value || previewFocused
    Row(
        modifier
            .fillMaxWidth()
            .settingsSurface(focused, 18.cdp, DijoColors.SettingsTile, DijoColors.DrawerTileOutline)
            .selectable(selected, interaction, indication = null, role = Role.RadioButton, onClick = onClick)
            .padding(start = 14.cdp, end = 22.cdp, top = 14.cdp, bottom = 14.cdp),
        horizontalArrangement = Arrangement.spacedBy(20.cdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            ThemePreview(theme, width = 208.cdp, radius = 12.cdp)
            if (selected) InUseCheck(Modifier.align(Alignment.TopEnd).padding(8.cdp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.cdp)) {
            Text(ThemeText.name(theme), style = dijoText(DijoText.CardTitle), color = rowText(focused))
            // Wraps to two lines: the line height goes on the style (cssLineHeight is for one line).
            val lineHeight = with(LocalDensity.current) { (14f * 1.4f).cdp.toSp() }
            Text(ThemeText.long(theme), style = dijoText(DijoText.Caption).copy(lineHeight = lineHeight), color = DijoColors.TextMuted)
            if (selected) Text("In use", style = dijoText(DijoText.CaptionStrong), color = DijoColors.Online)
        }
    }
}

/** A white 28 px disc with a dark check, over the preview's corner. */
@Composable
private fun InUseCheck(modifier: Modifier = Modifier) {
    Box(
        modifier.size(28.cdp).clip(CircleShape).background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Icon(DijoIcons.Check, contentDescription = null, tint = DijoColors.Background, modifier = Modifier.size(16.cdp))
    }
}

/** A 16:9 picture of a theme: the room for Lo-fi, three soft glows for Default. */
@Composable
internal fun ThemePreview(theme: HomeTheme, width: Dp, radius: Dp) {
    val shape = RoundedCornerShape(radius)
    Box(
        Modifier
            .width(width)
            .aspectRatio(16f / 9f)
            .clip(shape)
            .background(DijoColors.Background)
            .border(1.cdp, Color.White.copy(alpha = 0.06f), shape),
    ) {
        when (theme) {
            HomeTheme.LOFI -> Image(
                painterResource(R.drawable.theme_lofi),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            HomeTheme.DEFAULT -> Canvas(Modifier.fillMaxSize()) { ORBS.forEach { glow(it) } }
        }
    }
}

/** The canvas's three glows: box (left, top, width, height) as fractions of the preview, and colour. */
private data class Glow(val left: Float, val top: Float, val width: Float, val height: Float, val color: Color)

private val ORBS = listOf(
    Glow(-0.2344f, -0.4444f, 0.8594f, 1.0556f, Color(98, 88, 196).copy(alpha = 0.52f)),
    Glow(0.5f, -0.1667f, 0.7812f, 1.1389f, Color(40, 130, 165).copy(alpha = 0.40f)),
    Glow(0.2031f, 0.6111f, 0.7031f, 0.9722f, Color(140, 72, 160).copy(alpha = 0.30f)),
)

/** CSS `radial-gradient(closest-side, colour, transparent)` filling the glow's box. */
private fun DrawScope.glow(g: Glow) {
    val w = g.width * size.width
    val h = g.height * size.height
    val center = Offset(g.left * size.width + w / 2, g.top * size.height + h / 2)
    withTransform({ scale(w / h, 1f, pivot = center) }) {
        drawCircle(Brush.radialGradient(listOf(g.color, g.color.copy(alpha = 0f)), center, h / 2), h / 2, center)
    }
}

private fun rowText(focused: Boolean) = if (focused) Color.White else DijoColors.TextOnSurface
