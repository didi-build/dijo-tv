package app.dijo.tv.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoIcons
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.dijoText
import app.dijo.tv.system.media.MediaSessions
import app.dijo.tv.system.media.NowPlaying
import app.dijo.tv.system.media.ProbeStep
import app.dijo.tv.system.media.SPOTIFY
import app.dijo.tv.system.media.TEST_PLAYLIST
import app.dijo.tv.system.media.probeStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Developer mode's Spotify probe, the Settings half (About and help). OK does the next step: ask for
 * notification access, then open a test playlist in Spotify, then play or pause it. Home's
 * Developer mode panel shows what is playing. A probe, not a design: it reuses the About rows' look.
 */
@Composable
internal fun SpotifyProbeRow(sessions: MediaSessions) {
    val scope = rememberCoroutineScope()
    var now by remember { mutableStateOf<NowPlaying>(NowPlaying.NotAllowed) }
    var note by remember { mutableStateOf<SpotifyProbeNote?>(null) }
    var presses by remember { mutableIntStateOf(0) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    // Read again after each press, on coming back from Spotify or the TV's settings, and every second.
    LaunchedEffect(windowFocused, presses) {
        while (true) {
            now = withContext(Dispatchers.IO) { sessions.read() }
            delay(1_000)
        }
    }
    val step = probeStep(now)
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState().value
    Row(
        Modifier
            .fillMaxWidth()
            .settingsSurface(focused, 18.cdp, DijoColors.CardSurface, DijoColors.Hairline)
            .clickable(interaction, indication = null) {
                scope.launch {
                    note = withContext(Dispatchers.IO) {
                        when (step) {
                            ProbeStep.ALLOW -> if (sessions.openAccessSettings()) null else SpotifyProbeNote.NO_ACCESS_PAGE
                            ProbeStep.OPEN_PLAYLIST -> if (sessions.openSpotifyPlaylist(TEST_PLAYLIST)) null else SpotifyProbeNote.NO_SPOTIFY
                            ProbeStep.PLAY, ProbeStep.PAUSE ->
                                if (sessions.play(SPOTIFY, play = step == ProbeStep.PLAY)) null else SpotifyProbeNote.NO_SESSION
                        }
                    }
                    presses++
                }
            }
            .padding(horizontal = 20.cdp, vertical = 16.cdp),
        horizontalArrangement = Arrangement.spacedBy(16.cdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (focused) Color.White else DijoColors.TextOnSurface
        Icon(DijoIcons.Terminal, contentDescription = null, tint = color, modifier = Modifier.size(26.cdp))
        Column(Modifier.weight(1f).padding(end = 4.cdp), verticalArrangement = Arrangement.spacedBy(3.cdp)) {
            Text("Spotify probe", style = dijoText(DijoText.ActionTitle), color = color)
            Text(
                SettingsText.spotifyProbe(step, note, sessions.grantCommand),
                style = dijoText(DijoText.Caption),
                color = if (focused) DijoColors.TextSecondary else DijoColors.TextMuted,
            )
        }
    }
}
