package app.dijo.tv.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoIcons
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.SideSheet
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.cssLineHeight
import app.dijo.tv.core.designsystem.dijoText
import java.time.Instant
import java.time.ZoneId

/** What the Network page's buttons do. Defaults do nothing, for screenshots. */
data class NetworkActions(
    val syncNow: () -> Unit = {},
    val openWifiSettings: () -> Unit = {},
)

/** Which button screenshots draw as focused. */
enum class NetworkFocus { PRIMARY, WIFI }

/**
 * Settings › Network (canvas boards "Settings › Network", online and offline): what depends on the
 * internet and how each part is doing, then Sync now (Try again offline) and Wi-Fi settings.
 * The primary button takes focus when the page opens ([primary]); Back is handled by the caller.
 */
@Composable
@Suppress("LongParameterList")
fun NetworkPage(
    state: NetworkUiState,
    now: Instant,
    zone: ZoneId,
    use24Hour: Boolean,
    actions: NetworkActions = NetworkActions(),
    modifier: Modifier = Modifier,
    primary: FocusRequester = remember { FocusRequester() },
    previewFocus: NetworkFocus? = null,
) {
    val rows = NetworkText.rows(state, now, zone, use24Hour)
    SideSheet(modifier, spacing = 14.cdp, top = 30.cdp, bottom = 32.cdp) {
        // A reminder of where Back goes, not a button: Back on the remote does it.
        Row(horizontalArrangement = Arrangement.spacedBy(6.cdp), verticalAlignment = Alignment.CenterVertically) {
            Icon(DijoIcons.ChevronLeft, contentDescription = null, tint = DijoColors.TextMuted, modifier = Modifier.size(16.cdp))
            Text("Settings", style = dijoText(DijoText.CaptionStrong), color = DijoColors.TextMuted)
        }
        Text("Network", style = dijoText(DijoText.SheetTitle), color = DijoColors.TextPrimary, modifier = Modifier.padding(bottom = 4.cdp))
        Text(
            NetworkText.summary(state, rows),
            style = dijoText(DijoText.Hint),
            color = DijoColors.TextMuted,
            modifier = Modifier.padding(bottom = 6.cdp).cssLineHeight((15f * 1.5f).cdp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.cdp))
                .background(DijoColors.CardSurface)
                .border(1.cdp, DijoColors.Hairline, RoundedCornerShape(18.cdp)),
        ) {
            rows.forEachIndexed { i, row -> StatusLine(row, divider = i > 0) }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(14.cdp)) {
            PillButton(
                NetworkText.primaryButton(state),
                icon = DijoIcons.Refresh,
                onClick = actions.syncNow,
                enabled = !state.syncing,
                previewFocused = previewFocus == NetworkFocus.PRIMARY,
                padStart = 24,
                padEnd = 24,
                height = 54,
                shadow = true,
                modifier = Modifier.focusRequester(primary),
            )
            PillButton(
                "Wi-Fi settings",
                icon = DijoIcons.Wifi,
                onClick = actions.openWifiSettings,
                previewFocused = previewFocus == NetworkFocus.WIFI,
                padStart = 24,
                padEnd = 24,
                height = 54,
                shadow = true,
            )
        }
    }
}

@Composable
private fun StatusLine(row: StatusRow, divider: Boolean) {
    val tone = toneColor(row.tone)
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (divider) Modifier.topRule(1.cdp) else Modifier)
            .padding(horizontal = 20.cdp, vertical = 16.cdp),
        horizontalArrangement = Arrangement.spacedBy(16.cdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.size(10.cdp).clip(CircleShape).background(tone))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.cdp)) {
            Text(row.title, style = dijoText(DijoText.RowTitle), color = DijoColors.TextPrimary)
            Text(row.detail, style = dijoText(DijoText.Caption), color = DijoColors.TextMuted)
        }
        Text(row.status, style = dijoText(DijoText.CaptionStrong), color = tone)
    }
}

private fun toneColor(tone: Tone): Color = when (tone) {
    Tone.OK -> DijoColors.Online
    Tone.IDLE -> DijoColors.Idle
    Tone.WARN -> DijoColors.Limited
    Tone.UPDATE -> DijoColors.UpdateBlue
}

private fun Modifier.topRule(width: Dp): Modifier = drawBehind {
    drawLine(DijoColors.RowDivider, Offset(0f, 0f), Offset(size.width, 0f), width.toPx())
}
