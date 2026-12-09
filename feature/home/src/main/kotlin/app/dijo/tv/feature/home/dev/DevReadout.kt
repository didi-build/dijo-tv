package app.dijo.tv.feature.home.dev

import android.os.Debug
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** What Developer mode measures itself, once a second, taken at [atMillis] (the elapsed-realtime clock). */
data class DevReadout(val frames: FrameSummary?, val memoryBytes: Long, val atMillis: Long = 0L)

/**
 * Times every frame while composed (only while Developer mode is on) and publishes a summary once a
 * second. Memory is the app's Java heap in use plus its native heap, where Android keeps bitmaps.
 */
@Composable
fun rememberDevReadout(): State<DevReadout> {
    val view = LocalView.current
    val stats = remember { FrameStats() }
    val readout = remember { mutableStateOf(DevReadout(null, usedMemory(), SystemClock.elapsedRealtime())) }
    LaunchedEffect(stats) {
        while (isActive) withFrameNanos(stats::record)
    }
    LaunchedEffect(stats) {
        while (isActive) {
            delay(1_000)
            val hz = view.display?.refreshRate?.takeIf { it > 0f } ?: DEFAULT_HZ
            readout.value = DevReadout(stats.summary((1e9 / hz).toLong()), usedMemory(), SystemClock.elapsedRealtime())
        }
    }
    return readout
}

private fun usedMemory(): Long = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() } + Debug.getNativeHeapAllocatedSize()

private const val DEFAULT_HZ = 60f
