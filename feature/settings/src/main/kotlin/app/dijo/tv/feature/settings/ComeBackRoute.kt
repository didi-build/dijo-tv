package app.dijo.tv.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import app.dijo.tv.system.homecapture.HomeCapture

/**
 * The Come back dialog over Home, while dijo-tv isn't the home screen. Make it my home screen opens
 * Accessibility settings; Just look around (or Back) hides it until the app starts afresh.
 */
@Composable
fun ComeBackRoute(homeCapture: HomeCapture) {
    val isOn by homeCapture.isOn.collectAsState()
    var lookingAround by rememberSaveable { mutableStateOf(false) }
    if (isOn || lookingAround) return
    val makeHome = remember { FocusRequester() }
    ScrimDialog(scrim = 0.7f, onDismiss = { lookingAround = true }, initialFocus = makeHome) {
        ComeBackDialog(
            onMakeHome = homeCapture::openAccessibilitySettings,
            onLookAround = { lookingAround = true },
            makeHome = makeHome,
        )
    }
}
