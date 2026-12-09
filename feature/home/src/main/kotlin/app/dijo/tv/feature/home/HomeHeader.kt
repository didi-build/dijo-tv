package app.dijo.tv.feature.home

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoIcons
import app.dijo.tv.core.designsystem.DijoMetrics
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.MusicIcon
import app.dijo.tv.core.designsystem.OfflinePill
import app.dijo.tv.core.designsystem.RoundIconButton
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.cssLineHeight
import app.dijo.tv.core.designsystem.dijoText
import kotlinx.coroutines.delay
import app.dijo.tv.core.model.HomeTheme
import java.time.LocalDateTime

/**
 * Clock and date on the left (weather effect behind, on the Default theme only: in Lo-fi the weather is
 * in the room's window), status and buttons on the right.
 */
@Composable
@Suppress("LongParameterList")
internal fun HomeHeader(
    state: HomeUiState,
    now: LocalDateTime,
    use24Hour: Boolean,
    timeSeconds: Float?,
    onOpenAllApps: () -> Unit,
    allAppsFocus: FocusRequester,
    onOpenSettings: () -> Unit,
    settingsFocus: FocusRequester,
    enabled: Boolean,
    previewFocus: PreviewFocus?,
    onToggleMusic: () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = DijoMetrics.SCREEN_PADDING_H.cdp, end = DijoMetrics.SCREEN_PADDING_H.cdp, top = 32.cdp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        // The clock block sizes itself to its text. The weather effect is drawn behind it without
        // taking layout space (matchParentSize), so it can never squeeze or clip the date line.
        Box(Modifier.width(460.cdp)) {
            state.weather?.takeIf { state.theme == HomeTheme.DEFAULT }?.let {
                Box(Modifier.matchParentSize()) {
                    WeatherEffect(
                        it.condition,
                        Modifier
                            .wrapContentSize(Alignment.TopStart, unbounded = true)
                            .offset((-30).cdp, (-16).cdp),
                        timeSeconds,
                    )
                }
            }
            Column {
                Text(
                    HeaderText.clock(now, use24Hour),
                    style = dijoText(DijoText.Clock),
                    color = DijoColors.TextPrimary,
                    modifier = Modifier.cssLineHeight((88f * 0.95f).cdp),
                )
                Text(
                    HeaderText.dateLine(now, state.weather, state.weatherStaleLabel),
                    style = dijoText(DijoText.Date),
                    color = DijoColors.TextSecondary,
                    modifier = Modifier.padding(top = 10.cdp),
                )
            }
        }
        Column(Modifier.padding(top = 8.cdp), horizontalAlignment = Alignment.End) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.cdp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.isOffline) OfflinePill()
            state.music?.let { on ->
                RoundIconButton(
                    label = "Theme music",
                    stateDescription = if (on) "On" else "Off",
                    enabled = enabled,
                    previewFocused = previewFocus == PreviewFocus.MusicButton,
                    onClick = onToggleMusic,
                ) { focused -> MusicIcon(on, focused) }
            }
            RoundIconButton(
                DijoIcons.AllApps,
                label = "All apps",
                enabled = enabled,
                previewFocused = previewFocus == PreviewFocus.AllAppsButton,
                onClick = onOpenAllApps,
                modifier = Modifier.focusRequester(allAppsFocus),
            )
            RoundIconButton(
                DijoIcons.Settings,
                label = "Settings",
                iconSize = 26,
                badge = state.updateReady,
                timeSeconds = timeSeconds,
                enabled = enabled,
                previewFocused = previewFocus == PreviewFocus.SettingsButton,
                onClick = onOpenSettings,
                modifier = Modifier.focusRequester(settingsFocus),
            )
        }
        state.castName?.let { CastLine(it, Modifier.padding(top = 14.cdp)) }
        }
    }
}

/** "Cast to: Living Room TV": what to pick in a phone's Cast menu to play on this TV. */
@Composable
private fun CastLine(name: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.cdp), verticalAlignment = Alignment.CenterVertically) {
        Icon(DijoIcons.Cast, contentDescription = "Cast name", tint = DijoColors.TextMuted, modifier = Modifier.size(18.cdp))
        Text(name, style = dijoText(DijoText.Hint), color = DijoColors.TextSecondary, maxLines = 1)
    }
}

/** The current time, updated on each new minute. */
@Composable
internal fun rememberMinuteClock(): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val n = LocalDateTime.now()
            now = n
            delay((60 - n.second) * 1000L - n.nano / 1_000_000L)
        }
    }
    return now
}

@Composable
internal fun rememberUse24Hour(): Boolean = DateFormat.is24HourFormat(LocalContext.current)
