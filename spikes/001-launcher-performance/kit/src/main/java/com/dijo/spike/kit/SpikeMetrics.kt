package com.dijo.spike.kit

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.metrics.performance.JankStats

/**
 * Self-measurement for the spike, shown in an on-screen overlay so no laptop or ADB is needed.
 *
 * - "cold": process start -> first frame drawn after the screen reports its content is ready.
 * - "create": activity re-created in a living process -> same end point.
 * - "warm": activity brought back from the background (onRestart) -> first frame after onResume.
 * - Jank: JankStats frames and janky frames since the screen was last resumed.
 *
 * End point = the UI thread finishing the first frame after "ready". The panel shows the frame
 * one or two vsyncs later, so these numbers slightly under-read; the slow-motion video is the
 * ground truth for perceived speed.
 */
class SpikeMetrics(private val activity: Activity, private val label: String) {
    private val prefs = activity.getSharedPreferences("spike_metrics", Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())
    private var t0 = 0L
    private var kind = "cold"
    private var measured = false
    private var frames = 0
    private var janky = 0
    private var last = "-"
    private var jankStats: JankStats? = null
    private lateinit var overlay: TextView

    private val refresh = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 500)
        }
    }

    fun onCreate() {
        val sinceProcessStart = SystemClock.uptimeMillis() - Process.getStartUptimeMillis()
        if (sinceProcessStart < 10_000) {
            t0 = Process.getStartUptimeMillis(); kind = "cold"
        } else {
            t0 = SystemClock.uptimeMillis(); kind = "create"
        }
        measured = false
    }

    /** Call right after setContent / setContentView. */
    fun attach() {
        overlay = TextView(activity).apply {
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.argb(170, 0, 0, 0))
            typeface = Typeface.MONOSPACE
            textSize = 11f
            setPadding(18, 10, 18, 10)
            isFocusable = false
        }
        val decor = activity.window.decorView as ViewGroup
        decor.addView(
            overlay,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END,
            ).apply { setMargins(0, 0, 24, 16) },
        )
        jankStats = JankStats.createAndTrack(activity.window) { frame ->
            frames++
            if (frame.isJank) janky++
        }
    }

    fun onRestart() {
        t0 = SystemClock.uptimeMillis(); kind = "warm"; measured = false
    }

    fun onResume() {
        frames = 0; janky = 0
        jankStats?.isTrackingEnabled = true
        handler.post(refresh)
        if (kind == "warm" && !measured) measureNextFrame()
    }

    fun onPause() {
        jankStats?.isTrackingEnabled = false
        handler.removeCallbacks(refresh)
    }

    /** The screen calls this once its real content (app cards, images) is in place. */
    fun contentReady() {
        if (kind != "warm" && !measured) measureNextFrame()
    }

    private fun measureNextFrame() {
        measured = true
        Choreographer.getInstance().postFrameCallback {
            // Runs after this frame's traversal (measure/layout/draw) finishes on the UI thread.
            handler.post { record(SystemClock.uptimeMillis() - t0) }
        }
    }

    private fun record(ms: Long) {
        last = "$kind $ms ms"
        Log.i("DijoSpike", "$label $last")
        val history = (prefs.getString("history", "") ?: "")
            .split(",").filter { it.isNotBlank() }
            .plus("$kind:$ms").takeLast(30)
        prefs.edit().putString("history", history.joinToString(",")).apply()
        render()
    }

    private fun median(kindName: String): String {
        val values = (prefs.getString("history", "") ?: "").split(",")
            .mapNotNull { e -> e.split(":").takeIf { it.size == 2 && it[0] == kindName }?.get(1)?.toLongOrNull() }
            .sorted()
        if (values.isEmpty()) return "$kindName -"
        return "$kindName ${values[values.size / 2]} (n=${values.size})"
    }

    private fun render() {
        if (!::overlay.isInitialized) return
        val pct = if (frames == 0) 0.0 else janky * 100.0 / frames
        val hz = activity.display?.refreshRate?.let { "%.0fHz".format(it) } ?: "?"
        overlay.text = buildString {
            appendLine(label)
            appendLine("last: $last")
            appendLine("median ms: ${median("cold")} · ${median("warm")}")
            append("since resume: $frames frames · $janky janky (${"%.1f".format(pct)}%) · $hz")
        }
    }
}
