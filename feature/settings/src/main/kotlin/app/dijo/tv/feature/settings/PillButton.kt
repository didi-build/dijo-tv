package app.dijo.tv.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoMetrics
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.dijoText
import app.dijo.tv.core.designsystem.dropShadow

/**
 * A pill button, usually with an icon (canvas: Settings footer, Network page, dialogs). Focused: a 3 px white border,
 * by default the focused fill and white content, and with [shadow] a soft shadow below.
 */
@Composable
@Suppress("LongParameterList")
internal fun PillButton(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    previewFocused: Boolean,
    padStart: Int,
    padEnd: Int,
    modifier: Modifier = Modifier,
    height: Int = 50,
    rest: Color = Color.White.copy(alpha = 0.06f),
    restBorder: Color = DijoColors.ButtonOutline,
    content: Color = DijoColors.TextOnSurface,
    enabled: Boolean = true,
    focusedFill: Color = PillFocusedFill,
    focusedContent: Color = Color.White,
    bold: Boolean = false,
    shadow: Boolean = false,
    textStyle: DijoText = if (bold) DijoText.CardLabelStrong else DijoText.Button,
    /** Degrees, for an icon that turns while something is in progress. */
    iconRotation: Float = 0f,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused = (interaction.collectIsFocusedAsState().value || previewFocused) && enabled
    val radius = (height / 2).cdp
    val shape = RoundedCornerShape(radius)
    Row(
        modifier
            .then(if (focused && shadow) Modifier.dropShadow(radius, 26.cdp, 0.cdp, 12.cdp, 0.35f) else Modifier)
            .height(height.cdp)
            .clip(shape)
            .background(if (focused) focusedFill else rest)
            .border(if (focused) DijoMetrics.FOCUS_BORDER.cdp else 1.cdp, if (focused) DijoColors.FocusBorder else restBorder, shape)
            .clickable(interaction, indication = null, enabled = enabled, onClick = onClick)
            .padding(start = padStart.cdp, end = padEnd.cdp),
        horizontalArrangement = Arrangement.spacedBy(10.cdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (focused) focusedContent else content
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.cdp).rotate(iconRotation))
        Text(label, style = dijoText(textStyle), color = color)
    }
}

/** Canvas: rgba(255,255,255,0.14) behind a focused pill. */
private val PillFocusedFill = Color.White.copy(alpha = 0.14f)
