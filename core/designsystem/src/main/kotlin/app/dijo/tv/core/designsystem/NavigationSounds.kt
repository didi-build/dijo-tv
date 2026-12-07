package app.dijo.tv.core.designsystem

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager

/**
 * The TV's own navigation "tick" when the arrows move focus, as Google TV's home screen plays it.
 * Put it on a screen's root. Arrows that a control handles itself (moving a held tile) never reach
 * it. Silent at an edge, where focus doesn't move. Android plays it only while the TV's sound
 * feedback setting is on, so turning that off silences dijo-tv too.
 */
@Composable
fun Modifier.navigationSounds(): Modifier {
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val audio = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    return onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        val (direction, sound) = Arrows[event.key.nativeKeyCode] ?: return@onKeyEvent false
        // The same move Compose would make next; doing it here tells us whether focus moved.
        val moved = focusManager.moveFocus(direction)
        if (moved) audio?.playSoundEffect(sound)
        moved
    }
}

private val Arrows: Map<Int, Pair<FocusDirection, Int>> = mapOf(
    AndroidKeyEvent.KEYCODE_DPAD_UP to (FocusDirection.Up to AudioManager.FX_FOCUS_NAVIGATION_UP),
    AndroidKeyEvent.KEYCODE_DPAD_DOWN to (FocusDirection.Down to AudioManager.FX_FOCUS_NAVIGATION_DOWN),
    AndroidKeyEvent.KEYCODE_DPAD_LEFT to (FocusDirection.Left to AudioManager.FX_FOCUS_NAVIGATION_LEFT),
    AndroidKeyEvent.KEYCODE_DPAD_RIGHT to (FocusDirection.Right to AudioManager.FX_FOCUS_NAVIGATION_RIGHT),
)
