package app.dijo.tv.system.homecapture

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Home capture (ARCHITECTURE.md §6). When Home is pressed, dijo-tv comes to the front: straight
 * from the Home key when the TV lets the service see it (Google TV never shows), otherwise as soon
 * as Google TV's home window appears. Kojo turns it on once in Accessibility settings; Switch back
 * turns it off with [disableSelf].
 */
class HomeCaptureService : AccessibilityService() {
    private lateinit var trigger: HomeTrigger

    override fun onServiceConnected() {
        trigger = HomeTrigger(googleHomePackages(), packageName)
        running = this
        AccessibilityHomeCapture.refreshAll()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || !::trigger.isInitialized) return
        when (trigger.windowShown(event.packageName?.toString(), SystemClock.uptimeMillis())) {
            HomeTrigger.Shown.OPEN -> openDijo()
            HomeTrigger.Shown.WAIT -> {
                // Google TV's home behind a page dijo-tv opened: only a Home press if it stays.
                main.removeCallbacks(checkHomeStayed)
                main.postDelayed(checkHomeStayed, HomeTrigger.SETTLE_MS)
            }
            HomeTrigger.Shown.IGNORE -> Unit
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val checkHomeStayed = Runnable {
        if (::trigger.isInitialized && trigger.homeStayed(SystemClock.uptimeMillis())) openDijo()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME || !::trigger.isInitialized) return false
        val dijo = dijoIntent() ?: return false // Nothing to open: leave Home to Google TV.
        if (event.action == KeyEvent.ACTION_UP && trigger.homeKeyUp(SystemClock.uptimeMillis())) start(dijo)
        return true // Both down and up, so Google TV does not react to this press.
    }

    override fun onInterrupt() = Unit

    /** dijo-tv is opening another screen on purpose: Google TV's home showing behind it is not a Home press. */
    internal fun leftOnPurpose() {
        if (::trigger.isInitialized) trigger.leftOnPurpose()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (running === this) running = null
        AccessibilityHomeCapture.refreshAll()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        main.removeCallbacks(checkHomeStayed)
        if (running === this) running = null
        super.onDestroy()
    }

    private fun openDijo() {
        dijoIntent()?.let(::start)
    }

    private fun start(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: RuntimeException) {
            // dijo-tv mid-update or otherwise unavailable: Google TV stays, nothing crashes.
        }
    }

    /** dijo-tv's own TV launch intent, brought to the front rather than started afresh. */
    private fun dijoIntent(): Intent? =
        (packageManager.getLeanbackLaunchIntentForPackage(packageName) ?: packageManager.getLaunchIntentForPackage(packageName))
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)

    private fun googleHomePackages(): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val found = packageManager.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }
            .filter { it != packageName }
        return found.toSet() + HomeTrigger.KNOWN_HOMES
    }

    companion object {
        /** The connected service, so Switch back can turn it off. Null while it is off. */
        @Volatile
        internal var running: HomeCaptureService? = null
    }
}
