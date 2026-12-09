package app.dijo.tv.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoIcons
import app.dijo.tv.core.designsystem.DijoMetrics
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.SideSheet
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.dijoText
import app.dijo.tv.core.designsystem.dropShadow
import app.dijo.tv.core.model.UpdateStatus
import app.dijo.tv.core.network.Connectivity
import java.time.Instant
import java.time.ZoneId

/**
 * The Settings sheet on the right (canvas board "Settings sheet · LOCKED Dec 9"): the Network card, the
 * Home screen theme row, the TV settings and About and help tiles, Use this TV's location, and the update
 * footer. [tvSettings], [network], [theme] and [about] let the caller place
 * focus: TV settings when the sheet opens, the card or tile that opened a page when coming back from it. Back is handled by the caller (see [SettingsRoute]).
 */
@Composable
@Suppress("LongParameterList")
fun SettingsSheet(
    state: SettingsUiState,
    now: Instant,
    zone: ZoneId,
    use24Hour: Boolean,
    actions: SettingsActions = SettingsActions(),
    modifier: Modifier = Modifier,
    tvSettings: FocusRequester = remember { FocusRequester() },
    network: FocusRequester = remember { FocusRequester() },
    about: FocusRequester = remember { FocusRequester() },
    location: FocusRequester = remember { FocusRequester() },
    theme: FocusRequester = remember { FocusRequester() },
    previewFocus: SettingsFocus? = null,
) {
    SideSheet(modifier, spacing = 16.cdp, bottom = 36.cdp) {
        Text(
            "Settings",
            style = dijoText(DijoText.SheetTitle),
            color = DijoColors.TextPrimary,
            modifier = Modifier.padding(bottom = 6.cdp),
        )
        NetworkCard(
            SettingsText.networkCard(state.connectivity, state.lastSynced, now),
            onClick = actions.openNetwork,
            previewFocused = previewFocus == SettingsFocus.NETWORK,
            modifier = Modifier.focusRequester(network),
        )
        ThemeRow(
            state.theme,
            onClick = actions.openTheme,
            previewFocused = previewFocus == SettingsFocus.THEME,
            modifier = Modifier.focusRequester(theme),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.cdp)) {
            Tile(
                DijoIcons.Tv, "TV settings", "Opens Sony settings",
                onClick = actions.openTvSettings,
                previewFocused = previewFocus == SettingsFocus.TV_SETTINGS,
                modifier = Modifier.weight(1f).focusRequester(tvSettings),
            )
            Tile(
                DijoIcons.Help, "About and help", "Switch back to Google TV",
                onClick = actions.openAbout,
                previewFocused = previewFocus == SettingsFocus.ABOUT,
                modifier = Modifier.weight(1f).focusRequester(about),
            )
        }
        LocationRow(
            on = state.location.useDevice,
            detail = SettingsText.locationDetail(state.location, state.configPlace),
            onClick = actions.toggleLocation,
            previewFocused = previewFocus == SettingsFocus.LOCATION,
            modifier = Modifier.focusRequester(location),
        )
        Spacer(Modifier.weight(1f))
        val footerFocused = previewFocus == SettingsFocus.FOOTER
        when (val update = state.update) {
            is UpdateStatus.UpToDate -> UpToDateFooter(
                version = SettingsText.version(state.version),
                detail = if (state.checking) {
                    SettingsText.CHECKING
                } else {
                    SettingsText.upToDate(update, state.connectivity == Connectivity.OFFLINE, now, zone, use24Hour)
                },
                canCheck = state.connectivity != Connectivity.OFFLINE,
                checking = state.checking,
                onCheck = actions.checkForUpdates,
                previewFocused = footerFocused,
            )
            is UpdateStatus.Downloading -> DownloadingCard(update)
            is UpdateStatus.ReadyToInstall -> ReadyCard(update, onInstall = actions.install, previewFocused = footerFocused)
        }
    }
}

/** Focused: a 3 px white border, a brighter fill and a soft shadow, like a focused favorite. */
@Composable
internal fun Modifier.settingsSurface(focused: Boolean, radius: Dp, rest: Color, restBorder: Color): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .then(if (focused) Modifier.dropShadow(radius, 31.cdp, 0.cdp, 16.cdp, 0.35f) else Modifier)
        .clip(shape)
        .background(if (focused) FocusedFill else rest)
        .border(if (focused) DijoMetrics.FOCUS_BORDER.cdp else 1.cdp, if (focused) DijoColors.FocusBorder else restBorder, shape)
}

private val FocusedFill = Color.White.copy(alpha = 0.14f)

@Composable
private fun NetworkCard(text: NetworkCardText, onClick: () -> Unit, previewFocused: Boolean, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState().value || previewFocused
    Row(
        modifier
            .fillMaxWidth()
            .settingsSurface(focused, 18.cdp, DijoColors.CardSurface, DijoColors.Hairline)
            .clickable(interaction, indication = null, onClick = onClick)
            .padding(22.cdp),
        horizontalArrangement = Arrangement.spacedBy(18.cdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.cdp)) {
            Box(
                Modifier.size(52.cdp).clip(RoundedCornerShape(16.cdp)).background(DijoColors.TileSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(DijoIcons.Wifi, contentDescription = null, tint = textColor(focused), modifier = Modifier.size(28.cdp))
            }
            // A 14 px status dot over the corner, ringed in the sheet color.
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(3.cdp, 3.cdp)
                    .size(14.cdp)
                    .clip(CircleShape)
                    .background(DijoColors.Sheet)
                    .padding(3.cdp)
                    .clip(CircleShape)
                    .background(dotColor(text.dot)),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.cdp)) {
            Text(text.title, style = dijoText(DijoText.CardTitle), color = textColor(focused))
            Text(text.detail, style = dijoText(DijoText.Caption), color = if (focused) DijoColors.TextSecondary else DijoColors.TextMuted)
        }
    }
}

/** "Use this TV's location": a pin, the title and its status, and a switch. OK flips the switch. */
@Composable
private fun LocationRow(on: Boolean, detail: String, onClick: () -> Unit, previewFocused: Boolean, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState().value || previewFocused
    Row(
        modifier
            .fillMaxWidth()
            .settingsSurface(focused, 18.cdp, DijoColors.SettingsTile, DijoColors.DrawerTileOutline)
            .clickable(interaction, indication = null, onClickLabel = if (on) "Turn off" else "Turn on", onClick = onClick)
            .padding(horizontal = 20.cdp, vertical = 16.cdp),
        horizontalArrangement = Arrangement.spacedBy(16.cdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(DijoIcons.Pin, contentDescription = null, tint = textColor(focused), modifier = Modifier.size(26.cdp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.cdp)) {
            Text("Use this TV's location", style = dijoText(DijoText.TileLabel), color = textColor(focused))
            Text(detail, style = dijoText(DijoText.TileDetail), color = if (focused) DijoColors.TextSecondary else DijoColors.TextMuted)
        }
        SwitchPill(on)
    }
}

/** A 44 × 26 switch: green with the knob right when on, grey with it left when off. */
@Composable
internal fun SwitchPill(on: Boolean) {
    Box(
        Modifier
            .size(width = 44.cdp, height = 26.cdp)
            .clip(CircleShape)
            .background(if (on) DijoColors.Online else DijoColors.TileSurface)
            .padding(3.cdp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(20.cdp).clip(CircleShape).background(Color.White))
    }
}

@Composable
private fun Tile(
    icon: ImageVector,
    title: String,
    detail: String,
    onClick: () -> Unit,
    previewFocused: Boolean,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState().value || previewFocused
    Column(
        modifier
            .height(150.cdp)
            .settingsSurface(focused, 18.cdp, DijoColors.SettingsTile, DijoColors.DrawerTileOutline)
            .clickable(interaction, indication = null, onClick = onClick)
            .padding(20.cdp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(icon, contentDescription = null, tint = textColor(focused), modifier = Modifier.size(30.cdp))
        Column(verticalArrangement = Arrangement.spacedBy(3.cdp)) {
            Text(title, style = dijoText(DijoText.TileLabel), color = textColor(focused))
            Text(detail, style = dijoText(DijoText.TileDetail), color = if (focused) DijoColors.TextSecondary else DijoColors.TextMuted)
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun UpToDateFooter(
    version: String,
    detail: String,
    canCheck: Boolean,
    checking: Boolean,
    onCheck: () -> Unit,
    previewFocused: Boolean,
) {
    Row(
        Modifier.fillMaxWidth().topHairline(1.cdp).padding(top = 20.cdp),
        horizontalArrangement = Arrangement.spacedBy(16.cdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.cdp)) {
            Text(version, style = dijoText(DijoText.CardLabel), color = DijoColors.TextPrimary)
            Text(detail, style = dijoText(DijoText.Caption), color = DijoColors.TextMuted)
        }
        // Checking: the icon turns and the label says so. The button stays enabled so it keeps focus;
        // the route ignores presses until the answer is in.
        PillButton(
            if (checking) "Checking…" else "Check for updates",
            icon = if (checking) DijoIcons.Refresh else DijoIcons.Download,
            iconRotation = if (checking) spinningDegrees() else 0f,
            onClick = onCheck,
            enabled = canCheck,
            previewFocused = previewFocused,
            rest = Color.White.copy(alpha = 0.06f),
            restBorder = DijoColors.ButtonOutline,
            content = DijoColors.TextOnSurface,
            modifier = Modifier.alpha(if (canCheck) 1f else 0.4f),
            padStart = 18,
            padEnd = 22,
        )
    }
}

@Composable
private fun DownloadingCard(update: UpdateStatus.Downloading) {
    // Passive on purpose: nothing to press while it downloads (ARCHITECTURE.md 10).
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.cdp))
            .background(DijoColors.ProgressCard)
            .border(1.cdp, DijoColors.Hairline, RoundedCornerShape(18.cdp))
            .padding(start = 22.cdp, end = 18.cdp, top = 18.cdp, bottom = 18.cdp),
        verticalArrangement = Arrangement.spacedBy(12.cdp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(SettingsText.downloadingTitle(update.version), style = dijoText(DijoText.CardLabelStrong), color = DijoColors.TextOnSurface)
            Text(SettingsText.percent(update.progress), style = dijoText(DijoText.CardLabel), color = DijoColors.TextMuted)
        }
        Box(Modifier.fillMaxWidth().height(8.cdp).clip(RoundedCornerShape(4.cdp)).background(DijoColors.Hairline)) {
            Box(
                Modifier
                    .fillMaxWidth(update.progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.cdp))
                    .background(DijoColors.TextMuted),
            )
        }
        Text("Downloading in the background. Nothing to do yet.", style = dijoText(DijoText.Caption), color = DijoColors.TextMuted)
    }
}

@Composable
private fun ReadyCard(update: UpdateStatus.ReadyToInstall, onInstall: () -> Unit, previewFocused: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.cdp))
            .background(DijoColors.UpdateBlueSurface)
            .border(1.cdp, DijoColors.UpdateBlueOutline, RoundedCornerShape(18.cdp))
            .padding(start = 22.cdp, end = 18.cdp, top = 18.cdp, bottom = 18.cdp),
        horizontalArrangement = Arrangement.spacedBy(16.cdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.cdp)) {
            Text(SettingsText.readyTitle(update.version), style = dijoText(DijoText.CardLabelStrong), color = DijoColors.OnUpdateBlueSurface)
            Text("Takes about 10 seconds, then dijo-tv reopens", style = dijoText(DijoText.Caption), color = DijoColors.OnUpdateBlueSurfaceMuted)
        }
        PillButton(
            "Install",
            icon = DijoIcons.Download,
            onClick = onInstall,
            previewFocused = previewFocused,
            rest = DijoColors.UpdateBlue,
            restBorder = DijoColors.UpdateBlue,
            content = DijoColors.OnUpdateBlue,
            focusedFill = DijoColors.UpdateBlue,
            focusedContent = DijoColors.OnUpdateBlue,
            bold = true,
            padStart = 26,
            padEnd = 26,
        )
    }
}

private fun textColor(focused: Boolean) = if (focused) Color.White else DijoColors.TextOnSurface

private fun dotColor(dot: StatusDot) = when (dot) {
    StatusDot.ONLINE -> DijoColors.Online
    StatusDot.LIMITED -> DijoColors.Limited
    StatusDot.IDLE -> DijoColors.Idle
}

private fun Modifier.topHairline(width: Dp): Modifier = drawBehind {
    drawLine(DijoColors.Divider, Offset(0f, 0f), Offset(size.width, 0f), width.toPx())
}

/** One turn a second, for as long as it is on screen. */
@Composable
private fun spinningDegrees(): Float {
    val spin = rememberInfiniteTransition(label = "checking")
    val degrees by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "degrees")
    return degrees
}
