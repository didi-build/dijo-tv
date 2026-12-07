package app.dijo.tv.core.designsystem

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * OK opens, holding OK does something else (Edit favorites, add or remove a favorite), on a TV remote.
 *
 * Compose's `combinedClickable` (foundation 1.7) only detects a long press from touch: from a remote
 * it only ever clicks. This reads the OK key itself. A hold is either the remote repeating the key
 * while it is held, or the key staying down for the system's long-press time, whichever comes first;
 * a short press clicks on release. Focus comes with it, through [interaction].
 */
@Composable
fun Modifier.holdableClickable(
    interaction: MutableInteractionSource,
    enabled: Boolean = true,
    onHold: () -> Unit,
    onClick: () -> Unit,
): Modifier = remoteKeys(interaction, enabled, onHold, onClick)

/**
 * A plain OK button for screens reached by holding OK (Edit favorites). Compose's `clickable`
 * takes the remote's key repeats from a hold that began on another control as a fresh press and
 * clicks on release; this only clicks for a press that began here.
 */
@Composable
fun Modifier.remoteClickable(interaction: MutableInteractionSource, enabled: Boolean = true, onClick: () -> Unit): Modifier =
    remoteKeys(interaction, enabled, onHold = null, onClick)

@Composable
private fun Modifier.remoteKeys(
    interaction: MutableInteractionSource,
    enabled: Boolean,
    onHold: (() -> Unit)?,
    onClick: () -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val click by rememberUpdatedState(onClick)
    val hold by rememberUpdatedState(onHold)
    val holdAfter = LocalViewConfiguration.current.longPressTimeoutMillis
    val holds = onHold != null
    val gesture = remember(holds) { HoldGesture(onClick = { click() }, onHold = if (holds) ({ hold?.invoke() }) else null) }
    val timer = remember { arrayOfNulls<Job>(1) }
    return this
        .semantics {
            onClick { click(); true }
            if (holds) onLongClick { hold?.invoke(); true }
        }
        .onFocusChanged { state ->
            if (!state.isFocused) {
                timer[0]?.cancel()
                gesture.cancel()
            }
        }
        .onKeyEvent { event ->
            if (!enabled || event.key.nativeKeyCode !in SelectKeys) return@onKeyEvent false
            when (event.type) {
                KeyEventType.KeyDown -> {
                    val native = event.nativeKeyEvent
                    if (gesture.keyDown(native.repeatCount, native.isLongPress)) {
                        timer[0]?.cancel()
                        timer[0] = scope.launch {
                            delay(holdAfter)
                            gesture.holdTimeReached()
                        }
                    }
                    true
                }
                KeyEventType.KeyUp -> {
                    timer[0]?.cancel()
                    gesture.keyUp()
                    true
                }
                else -> false
            }
        }
        .focusable(enabled, interaction)
}

private val SelectKeys = setOf(
    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
    AndroidKeyEvent.KEYCODE_ENTER,
    AndroidKeyEvent.KEYCODE_NUMPAD_ENTER,
)

/**
 * The press-or-hold decision, kept apart from Compose so it is unit tested. One instance per control.
 * Fires [onClick] or [onHold] at most once per press; never both.
 */
class HoldGesture(private val onClick: () -> Unit, private val onHold: (() -> Unit)?) {
    private var down = false
    private var held = false

    /** A key-down for OK. Returns true when the caller should start the hold timer. */
    fun keyDown(repeatCount: Int, systemLongPress: Boolean): Boolean {
        if (!down) {
            if (repeatCount > 0) return false // A press that began somewhere else (focus moved mid-hold).
            down = true
            held = false
            if (onHold == null) return false // A plain button: it clicks on release, however long the press.
            if (systemLongPress) fireHold()
            return !held
        }
        if (onHold == null) return false
        if (!held && (repeatCount > 0 || systemLongPress)) fireHold()
        return false
    }

    /** The key has stayed down for the long-press time. */
    fun holdTimeReached() {
        if (down && !held && onHold != null) fireHold()
    }

    fun keyUp() {
        if (down && !held) onClick()
        down = false
        held = false
    }

    /** Focus left mid-press: nothing fires. */
    fun cancel() {
        down = false
        held = false
    }

    private fun fireHold() {
        held = true
        onHold?.invoke()
    }
}
