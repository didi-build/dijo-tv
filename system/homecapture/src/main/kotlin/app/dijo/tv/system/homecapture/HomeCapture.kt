package app.dijo.tv.system.homecapture

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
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

    /**
     * Call just before dijo-tv opens another screen itself (the TV's settings), so that Google TV's
     * home showing behind it for a moment is not taken for a Home press.
     */
    fun leavingOnPurpose()
}

/**
 * The real Home capture: on when Android lists [HomeCaptureService] as an enabled accessibility
 * service. The setting is watched, so turning it on in Accessibility settings (or Switch back)
 * updates [isOn] straight away and the Come back card reacts.
 */
class AccessibilityHomeCapture(context: Context) : HomeCapture {
    private val app = context.applicationContext
    private val on = MutableStateFlow(read())
    override val isOn: StateFlow<Boolean> = on.asStateFlow()

    init {
        instances += this
        app.contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
            false,
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) = refresh()
            },
        )
    }

    override fun switchBack() {
        // Android turns the service off and removes it from the setting; the observer updates isOn.
        HomeCaptureService.running?.disableSelf()
        refresh()
    }

    override fun leavingOnPurpose() {
        HomeCaptureService.running?.leftOnPurpose()
    }

    override fun openAccessibilitySettings() {
        leavingOnPurpose()
        try {
            app.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            // A TV without that page: the Come back card stays, nothing crashes.
        }
    }

    private fun refresh() {
        on.value = read()
    }

    private fun read(): Boolean = isServiceEnabled(
        Settings.Secure.getString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
        app.packageName,
        HomeCaptureService::class.java.name,
    )

    internal companion object {
        private val instances = java.util.concurrent.CopyOnWriteArrayList<AccessibilityHomeCapture>()

        /** The service connected or went away: re-read now rather than wait for the setting to change. */
        fun refreshAll() = instances.forEach { it.refresh() }
    }
}
