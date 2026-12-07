package app.dijo.tv.feature.settings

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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoIcons
import app.dijo.tv.core.designsystem.DijoLogo
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.SideSheet
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.dijoText

/**
 * Settings › About and help (canvas board "Settings › About and help"): the version, remote tips,
 * Switch back to Google TV, and the device line for support. Switch back, the only control, takes
 * focus ([switchBack]); Back is handled by the caller.
 */
@Composable
fun AboutPage(
    version: String,
    deviceLine: String,
    onSwitchBack: () -> Unit,
    modifier: Modifier = Modifier,
    switchBack: FocusRequester = remember { FocusRequester() },
    previewFocused: Boolean = false,
) {
    SideSheet(modifier, spacing = 14.cdp, top = 30.cdp, bottom = 32.cdp) {
        BackHint()
        Text("About and help", style = dijoText(DijoText.SheetTitle), color = DijoColors.TextPrimary, modifier = Modifier.padding(bottom = 4.cdp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.cdp))
                .background(DijoColors.CardSurface)
                .border(1.cdp, DijoColors.Hairline, RoundedCornerShape(18.cdp))
                .padding(horizontal = 22.cdp, vertical = 20.cdp),
            horizontalArrangement = Arrangement.spacedBy(18.cdp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DijoLogo()
            Column(verticalArrangement = Arrangement.spacedBy(3.cdp)) {
                Text(SettingsText.version(version), style = dijoText(DijoText.AboutTitle), color = DijoColors.TextPrimary)
                Text("Made for Kojo · Christmas 2026", style = dijoText(DijoText.Caption), color = DijoColors.TextMuted)
            }
        }
        Column(Modifier.padding(horizontal = 4.cdp, vertical = 6.cdp), verticalArrangement = Arrangement.spacedBy(12.cdp)) {
            Text("REMOTE TIPS", style = dijoText(DijoText.Overline), color = DijoColors.OverlineText)
            Tip("Home", "Come back here from anywhere")
            Tip("Hold OK", "On a favorite to move or remove it")
            Tip("Cast", "From your phone, same as before")
        }
        Spacer(Modifier.weight(1f))
        SwitchBackButton(onSwitchBack, previewFocused, Modifier.focusRequester(switchBack))
        Text(deviceLine, style = dijoText(DijoText.TileDetail), color = DijoColors.TextFaint)
    }
}

/** "‹ Settings" above a page's title: a reminder of where Back goes, not a button. */
@Composable
internal fun BackHint() {
    Row(horizontalArrangement = Arrangement.spacedBy(6.cdp), verticalAlignment = Alignment.CenterVertically) {
        Icon(DijoIcons.ChevronLeft, contentDescription = null, tint = DijoColors.TextMuted, modifier = Modifier.size(16.cdp))
        Text("Settings", style = dijoText(DijoText.CaptionStrong), color = DijoColors.TextMuted)
    }
}

@Composable
private fun Tip(key: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.cdp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .defaultMinSize(minWidth = 74.cdp)
                .height(30.cdp)
                .clip(RoundedCornerShape(8.cdp))
                .background(DijoColors.TipChip)
                .border(1.cdp, DijoColors.TipChipOutline, RoundedCornerShape(8.cdp))
                .padding(horizontal = 10.cdp),
            contentAlignment = Alignment.Center,
        ) {
            Text(key, style = dijoText(DijoText.ChipLabel), color = DijoColors.TextOnSurface)
        }
        Text(text, style = dijoText(DijoText.Hint), color = DijoColors.TextSecondary)
    }
}

@Composable
private fun SwitchBackButton(onClick: () -> Unit, previewFocused: Boolean, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState().value || previewFocused
    Row(
        modifier
            .fillMaxWidth()
            .settingsSurface(focused, 18.cdp, DijoColors.CardSurface, DijoColors.Hairline)
            .clickable(interaction, indication = null, onClick = onClick)
            .padding(horizontal = 20.cdp, vertical = 18.cdp),
        horizontalArrangement = Arrangement.spacedBy(16.cdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (focused) Color.White else DijoColors.TextOnSurface
        Icon(DijoIcons.SwitchBack, contentDescription = null, tint = color, modifier = Modifier.size(26.cdp))
        Column(verticalArrangement = Arrangement.spacedBy(3.cdp)) {
            Text("Switch back to Google TV", style = dijoText(DijoText.ActionTitle), color = color)
            Text(
                "Uses the original home screen. You can switch back anytime.",
                style = dijoText(DijoText.Caption),
                color = if (focused) DijoColors.TextSecondary else DijoColors.TextMuted,
            )
        }
    }
}
