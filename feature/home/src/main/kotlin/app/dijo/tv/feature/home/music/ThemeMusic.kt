package app.dijo.tv.feature.home.music

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Plays [asset] (the theme's clip, null for none) by [musicStatus]'s rules while composed, and
 * returns the status. "On Home" is Home's activity being in front: opening an app or input, a phone
 * casting, or the screen going off all take it out of front. Coming back to Home looks again for
 * other sound, so the music returns unless something else is still playing.
 */
@Composable
fun rememberThemeMusic(asset: String?, switchedOn: Boolean): MusicStatus {
    val context = LocalContext.current
    val player = remember { ThemeMusicPlayer(context) }
    var otherSound by remember { mutableStateOf(false) }
    DisposableEffect(player) {
        player.onOtherSound = { otherSound = it }
        onDispose { player.release() }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val onHome = state.isAtLeast(Lifecycle.State.RESUMED)
    // On arriving at Home, or when the button goes on: is something else already playing?
    LaunchedEffect(onHome, switchedOn, asset) {
        if (onHome && switchedOn && asset != null) otherSound = player.otherSoundPlaying()
    }
    val status = musicStatus(asset != null, switchedOn, onHome, otherSound)
    LaunchedEffect(status, asset) {
        if (status == MusicStatus.PLAYING && asset != null) player.play(asset) else player.stop(FADE_OUT_MS)
    }
    return status
}
