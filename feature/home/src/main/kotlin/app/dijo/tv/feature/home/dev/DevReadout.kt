package app.dijo.tv.feature.home.dev

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * What Developer mode measures itself, once a second, taken at [atMillis] (the elapsed-realtime
 * clock). [work] is the average time spent making a frame; [budgetMs] the screen's frame time.
 */
data class DevReadout(
    val frames: FrameSummary?,
    val memoryBytes: Long,
    val atMillis: Long = 0L,
    val work: WorkSummary? = null,
    val budgetMs: Float = 1000f / DEFAULT_HZ,
)

/**
 * Times every frame while composed (only while Developer mode is on) and publishes a summary once a
 * second. Memory is the app's Java heap in use plus its native heap, where Android keeps bitmaps.
 */
@Composable
fun rememberDevReadout(): State<DevReadout> {
    val view = LocalView.current
    val stats = remember { FrameStats() }
    val work = remember { FrameWork() }
    DisposableEffect(view) {
        val window = view.context.activity()?.window
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            work.record(SystemClock.elapsedRealtimeNanos(), metrics.appNanos(), metrics.getMetric(FrameMetrics.GPU_DURATION).coerceAtLeast(0))
        }
        window?.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
        onDispose { window?.removeOnFrameMetricsAvailableListener(listener) }
    }
    val readout = remember { mutableStateOf(DevReadout(null, usedMemory(), SystemClock.elapsedRealtime())) }
    LaunchedEffect(stats) {
        while (isActive) withFrameNanos(stats::record)
    }
    LaunchedEffect(stats) {
        while (isActive) {
            delay(1_000)
            val hz = view.display?.refreshRate?.takeIf { it > 0f } ?: DEFAULT_HZ
            readout.value = DevReadout(stats.summary((1e9 / hz).toLong()), usedMemory(), SystemClock.elapsedRealtime(), work.summary(), 1000f / hz)
        }
    }
    return readout
}

/** Time on the app's own threads for one frame: the UI thread's stages, then the render thread's. */
private fun FrameMetrics.appNanos(): Long {
    var sum = 0L
    for (stage in APP_STAGES) sum += getMetric(stage).coerceAtLeast(0)
    return sum
}

private val APP_STAGES = intArrayOf(
    FrameMetrics.INPUT_HANDLING_DURATION, FrameMetrics.ANIMATION_DURATION, FrameMetrics.LAYOUT_MEASURE_DURATION,
    FrameMetrics.DRAW_DURATION, FrameMetrics.SYNC_DURATION, FrameMetrics.COMMAND_ISSUE_DURATION, FrameMetrics.SWAP_BUFFERS_DURATION,
)

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

private fun usedMemory(): Long = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() } + Debug.getNativeHeapAllocatedSize()

private const val DEFAULT_HZ = 60f
