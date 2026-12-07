package app.dijo.tv.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.tv.material3.Icon
import androidx.tv.material3.Text

private val ButtonFill = Color.White.copy(alpha = 0.08f)

/** 56 px round header button (All apps, Settings). Focus behavior arrives with the favorites row. */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    iconSize: Int = 24,
    badge: Boolean = false,
    timeSeconds: Float? = null,
) {
    Box(modifier.size(DijoMetrics.ROUND_BUTTON.cdp).semantics { contentDescription = label }) {
        Box(
            Modifier
                .size(DijoMetrics.ROUND_BUTTON.cdp)
                .background(ButtonFill, CircleShape)
                .border(1.cdp, DijoColors.ButtonOutline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = DijoColors.TextOnSurface, modifier = Modifier.size(iconSize.cdp))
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
