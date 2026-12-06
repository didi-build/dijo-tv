package com.dijo.spike.system

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Spike 002. Two ways to take over the Home button, selectable on screen:
 *  A: when the Google TV home window comes to the front, bring our screen forward.
 *  B: catch the Home key event itself and open our screen (Google TV never shows, if allowed).
 * It also logs every Home key and home-window event it sees, even when capture is off,
 * so we learn what the TV actually delivers.
 */
class HomeCaptureService : AccessibilityService() {
    private var homePackages: Set<String> = emptySet()
    private var lastLaunch = 0L

    override fun onServiceConnected() {
        homePackages = detectHomePackages()
        SpikeLog.add(this, "home", "service connected; Google TV home package(s): ${homePackages.joinToString()}; ${SpikeLog.processAgeText()}")
    }

    private fun detectHomePackages(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val found = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }
            .filter { it != packageName }
        return (found + KNOWN_HOMES).toSet()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in homePackages) return
        val mode = CaptureSettings.mode(this)
        val active = CaptureSettings.enabled(this) && (mode == CaptureSettings.MODE_WINDOW || mode == CaptureSettings.MODE_BOTH)
        SpikeLog.add(this, "events", "home window shown: $pkg (capture ${if (active) "A acting" else "off"})")
        if (active) launchOurScreen(event.eventTime, "A: home window")
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME) return false
        val mode = CaptureSettings.mode(this)
        val active = CaptureSettings.enabled(this) && (mode == CaptureSettings.MODE_KEY || mode == CaptureSettings.MODE_BOTH)
        if (event.action == KeyEvent.ACTION_DOWN) {
            SpikeLog.add(this, "events", "HOME key seen by service (capture ${if (active) "B acting" else "off"})")
        }
        if (!active) return false
        if (event.action == KeyEvent.ACTION_UP) launchOurScreen(event.eventTime, "B: home key")
        return true // consume both down and up so Google TV does not react
    }

    private fun launchOurScreen(triggerUptime: Long, source: String) {
        val now = SystemClock.uptimeMillis()
        if (now - lastLaunch < 400) return // A+B fire together; act once
        lastLaunch = now
        PendingTrigger.uptimeMs = triggerUptime
        PendingTrigger.source = source
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
        )
    }

    override fun onInterrupt() {}

    companion object {
        private val KNOWN_HOMES = setOf(
            "com.google.android.apps.tv.launcherx",
            "com.google.android.tvlauncher",
        )
    }
}
