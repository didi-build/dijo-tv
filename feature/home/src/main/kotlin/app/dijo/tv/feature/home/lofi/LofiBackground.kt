package app.dijo.tv.feature.home.lofi

import android.os.SystemClock
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntSize
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.model.WeatherCondition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Home's Lo-fi background: the room at [now] (the minute clock) in the TV's time zone, at [place],
 * in the weather [condition]. Images decode and frames are drawn off the main thread; until the first
 * frame is ready the screen shows Home's plain background. [timeSeconds] fixes the moving parts for
 * screenshot tests. [onFrame] hears about each frame drawn off the main thread, for Developer mode.
 */
@Composable
fun LofiBackground(
    now: LocalDateTime,
    place: LatLon?,
    condition: WeatherCondition?,
    modifier: Modifier = Modifier,
    timeSeconds: Double? = null,
    onFrame: (LofiReport) -> Unit = {},
) {
    // Screenshot tests (the only callers that fix the time) and previews draw at once: they cannot wait.
    val inPreview = timeSeconds != null || LocalInspectionMode.current
    val assets = LocalContext.current.assets
    val images by produceState(if (inPreview) LofiImages.load(assets) else null, assets) {
        if (value == null) value = withContext(Dispatchers.IO) { LofiImages.load(assets) }
    }
    val moment = remember(now, place, condition) { LofiMoment.at(now.atZone(ZoneId.systemDefault()), place, condition) }
    BoxWithConstraints(modifier.fillMaxSize().background(DijoColors.Background)) {
        val loaded = images ?: return@BoxWithConstraints
        val size = with(LocalDensity.current) { IntSize(maxWidth.roundToPx(), maxHeight.roundToPx()) }
        val frame = rememberFrame(loaded, moment, size, drawNow = inPreview, onFrame) ?: return@BoxWithConstraints
        val seconds = rememberSeconds(timeSeconds)
        val sun = remember(now.toLocalDate(), place) { LofiMoment.sunTimes(now.atZone(ZoneId.systemDefault()), place) }
        val light = remember(sun, frame, inPreview) { if (inPreview) ({ frame.scene.mix }) else ({ DayCycle.mix(Instant.now(), sun) }) }
        LofiView(loaded, frame, seconds = seconds, light = light)
    }
}

/**
 * The frame for [moment], drawn off the main thread; the previous one stays up until it is ready.
 * Each one drawn there is timed and reported to [onFrame].
 */
@Composable
private fun rememberFrame(images: LofiImages, moment: LofiMoment, size: IntSize, drawNow: Boolean, onFrame: (LofiReport) -> Unit): LofiFrame? {
    if (drawNow) return remember(images, moment, size) { LofiFrame.build(images, moment.scene(images.manifest), size) }
    var frame by remember(images) { mutableStateOf<LofiFrame?>(null) }
    val tell by rememberUpdatedState(onFrame)
    LaunchedEffect(images, moment, size) {
        val (built, report) = withContext(Dispatchers.Default) {
            val start = SystemClock.elapsedRealtimeNanos()
            val built = LofiFrame.build(images, moment.scene(images.manifest), size)
            val end = SystemClock.elapsedRealtimeNanos()
            built to LofiReport((end - start) / 1_000_000, end / 1_000_000, images.decodedBytes(), built.cacheBytes(), moment.mix)
        }
        frame = built
        RoomStart.shown()
        tell(report)
    }
    return frame
}

/**
 * Seconds since local midnight, advanced every frame, so the clouds are where they would be at this
 * time of day rather than starting over each time Home opens. Read only while drawing.
 */
@Composable
private fun rememberSeconds(fixed: Double?): () -> Double {
    if (fixed != null) return remember(fixed) { { fixed } }
    val state = remember { mutableDoubleStateOf(secondsSinceMidnight()) }
    LaunchedEffect(Unit) {
        val start = secondsSinceMidnight()
        val first = withInfiniteAnimationFrameMillis { it }
        while (true) withInfiniteAnimationFrameMillis { ms -> state.doubleValue = start + (ms - first) / 1000.0 }
    }
    return remember { { state.doubleValue } }
}

private fun secondsSinceMidnight(): Double = LocalDateTime.now().toLocalTime().toNanoOfDay() / 1e9
