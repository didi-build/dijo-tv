package app.dijo.tv.system.homecapture

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether dijo-tv catches the Home button (ARCHITECTURE.md 7.1), and the two ways to change that:
 * Switch back (dijo-tv turns its own service off) and Come back (Android only lets Kojo turn it on,
 * in Accessibility settings).
 */
interface HomeCapture {
    val isOn: StateFlow<Boolean>

    /** "Switch back to Google TV": the next Home press opens Google TV. Favorites stay saved. */
    fun switchBack()

    /** "Make it my home screen": opens Sony's Accessibility settings, where Kojo turns it back on. */
    fun openAccessibilitySettings()
}

/**
 * Until M5 (Spike 002 decides the service): reports "on", since there is nothing to turn off yet,
 * so Switch back does nothing. Opening Accessibility settings is already real.
 */
class HomeCaptureUntilM5(private val context: Context) : HomeCapture {
    private val on = MutableStateFlow(true)
    override val isOn: StateFlow<Boolean> = on.asStateFlow()

    override fun switchBack() = Unit

    override fun openAccessibilitySettings() {
        try {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            // A TV without that page: the Come back card stays, nothing crashes.
        }
    }
}
