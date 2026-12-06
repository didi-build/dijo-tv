package com.dijo.spike.system

import android.content.Context
import android.os.Process
import android.os.SystemClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Persistent log shown on screen. Survives process restarts and app updates (SharedPreferences),
 * so results can be read off the TV without a laptop.
 */
object SpikeLog {
    private const val PREFS = "spike_log"
    private const val MAX = 40

    fun add(context: Context, section: String, message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val line = "$time [v${BuildConfig.SPIKE_VERSION}] $section: $message"
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lines = (prefs.getString(section, "") ?: "").split("\n").filter { it.isNotBlank() }
        prefs.edit().putString(section, (listOf(line) + lines).take(MAX).joinToString("\n")).apply()
        android.util.Log.i("DijoSpike", line)
    }

    fun lines(context: Context, section: String): List<String> =
        (context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(section, "") ?: "")
            .split("\n").filter { it.isNotBlank() }

    fun clear(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()

    /** How long this process has been alive: small = cold start, large = it stayed warm. */
    fun processAgeText(): String {
        val ms = SystemClock.uptimeMillis() - Process.getStartUptimeMillis()
        return when {
            ms < 10_000 -> "process just started (${ms} ms): COLD"
            ms < 3_600_000 -> "process alive ${ms / 60_000} min: warm"
            else -> "process alive ${ms / 3_600_000} h: warm"
        }
    }
}

/** Settings for the Home-capture test, shared by the screen and the service. */
object CaptureSettings {
    private const val PREFS = "capture"
    const val MODE_WINDOW = "A"   // react when Google TV's home window appears
    const val MODE_KEY = "B"      // filter the Home key itself
    const val MODE_BOTH = "A+B"

    fun enabled(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("enabled", false)
    fun setEnabled(c: Context, v: Boolean) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled", v).apply()
    fun mode(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("mode", MODE_WINDOW) ?: MODE_WINDOW
    fun setMode(c: Context, v: String) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("mode", v).apply()
}

/** In-process handoff from the service to the screen, to time trigger -> screen drawn. */
object PendingTrigger {
    @Volatile var uptimeMs: Long = 0L
    @Volatile var source: String = ""
}
