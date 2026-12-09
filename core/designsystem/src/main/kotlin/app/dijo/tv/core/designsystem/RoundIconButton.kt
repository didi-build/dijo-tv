package app.dijo.tv.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.tv.material3.Icon
import androidx.tv.material3.Text

private val ButtonFill = Color.White.copy(alpha = 0.08f)

/**
 * 56 px round header button (All apps, Settings). Focused, it takes the same look as a focused tile:
 * a 3 px white ring, a brighter fill and a white icon (the canvas does not draw this state).
 * [enabled] false takes it out of focus order, e.g. while a sheet covers Home.
 */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    iconSize: Int = 24,
    badge: Boolean = false,
    timeSeconds: Float? = null,
    enabled: Boolean = true,
    previewFocused: Boolean = false,
    onClick: () -> Unit = {},
) = RoundIconButton(
    label, modifier, badge, timeSeconds, enabled, previewFocused, onClick,
    stateDescription = null,
) { focused ->
    Icon(
        icon,
        contentDescription = null,
        tint = if (focused) Color.White else DijoColors.TextOnSurface,
        modifier = Modifier.size(iconSize.cdp),
    )
}

/** The same button with its own icon drawing, told whether the button is focused; [stateDescription] e.g. "On". */
@Composable
fun RoundIconButton(
    label: String,
    modifier: Modifier = Modifier,
    badge: Boolean = false,
    timeSeconds: Float? = null,
    enabled: Boolean = true,
    previewFocused: Boolean = false,
    onClick: () -> Unit = {},
    stateDescription: String? = null,
    icon: @Composable (focused: Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState().value || previewFocused
    Box(
        modifier.size(DijoMetrics.ROUND_BUTTON.cdp).semantics {
            contentDescription = label
            stateDescription?.let { this.stateDescription = it }
        },
    ) {
        Box(
            Modifier
                .size(DijoMetrics.ROUND_BUTTON.cdp)
                .clip(CircleShape)
                .background(if (focused) DijoColors.TileSurfaceFocused else ButtonFill)
                .border(
                    if (focused) DijoMetrics.FOCUS_BORDER.cdp else 1.cdp,
                    if (focused) DijoColors.FocusBorder else DijoColors.ButtonOutline,
                    CircleShape,
                )
                .clickable(interaction, indication = null, enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            icon(focused)
        }
        if (badge) PulsingDot(Modifier.align(Alignment.TopEnd), timeSeconds)
    }
}

/**
 * The "update ready" dot: 10 px blue with a 3 px dark ring, and a soft ring that grows and fades
 * once every 4.5 s (canvas: dj-ping).
 */
@Composable
fun PulsingDot(modifier: Modifier = Modifier, timeSeconds: Float? = null) {
    val time = rememberAmbientTime(timeSeconds)
    Canvas(modifier.size(16.cdp)) {
        val r = size.minDimension / 2f
        val inner = r * (10f / 16f)
        val p = (time.value % 4.5f) / 4.5f
        if (p < 0.45f) {
            val t = PingEasing.transform(p / 0.45f)
            drawCircle(DijoColors.UpdateBlue.copy(alpha = 0.5f * (1f - t)), radius = inner * lerp(1f, 2.4f, t))
        }
        drawCircle(DijoColors.Background, radius = r)
        drawCircle(DijoColors.UpdateBlue, radius = inner)
    }
}

private val PingEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

/** "Offline" pill shown in the header only while offline. */
@Composable
fun OfflinePill(modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(Color.White.copy(alpha = 0.06f), CircleShape)
            .border(1.cdp, DijoColors.Hairline, CircleShape)
            .height(DijoMetrics.ROUND_BUTTON.cdp)
            .padding(start = 16.cdp, end = 20.cdp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.cdp),
    ) {
        Icon(DijoIcons.WifiOff, contentDescription = null, tint = OfflineText, modifier = Modifier.size(22.cdp))
        Text(
            "Offline",
            style = dijoText(DijoText.Button),
            color = OfflineText,
        )
    }
}

private val OfflineText = Color(0xFFD7DCE8)
