package app.dijo.tv.feature.home.lofi

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.LifecycleStartEffect
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.model.WeatherCondition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Home's Lo-fi background: the room at [now] (the minute clock) in the TV's time zone, at [place],
 * in the weather [condition]. Images decode and frames are drawn off the main thread. Until the live
 * room is drawing steadily ([WakeHold]) the screen holds a still picture of the room: the one saved
 * when Home was last left ([RoomSnapshot]), or on the very first run the built-in one for the time of
 * day ([BuiltInRoom]); the live room then cross-fades in over it ("the room wakes up", locked Dec 10).
 * [timeSeconds] fixes the moving parts for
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
    val context = LocalContext.current
    val assets = context.assets
    val images by produceState(if (inPreview) LofiImages.load(assets) else null, assets) {
        if (value == null) value = withContext(Dispatchers.IO) { LofiImages.load(assets) }
    }
    val moment = remember(now, place, condition) { LofiMoment.at(now.atZone(ZoneId.systemDefault()), place, condition) }
    // Last time's picture of the room (or the built-in one), held until the live room is ready (never in previews).
    val snapshots = remember(context, inPreview) { if (inPreview) null else RoomSnapshot(context.filesDir).also { RoomStart.opened() } }
    val openedAt = remember { System.nanoTime() }
    val picture by produceState<Cover?>(null, snapshots) {
        if (snapshots == null) return@produceState
        value = withContext(Dispatchers.IO) {
            snapshots.load()?.let { Cover(it, builtIn = false) }
                ?: BuiltInRoom.load(assets, moment.mix)?.let { Cover(it, builtIn = true) }
        }?.also { RoomStart.pictureShown() }
    }
    BoxWithConstraints(modifier.fillMaxSize().background(DijoColors.Background)) {
        val size = with(LocalDensity.current) { IntSize(maxWidth.roundToPx(), maxHeight.roundToPx()) }
        val loaded = images
        val frame = if (loaded != null) rememberFrame(loaded, moment, size, drawNow = inPreview, onFrame) else null
        if (loaded != null && frame != null) {
            val seconds = rememberSeconds(timeSeconds)
            val sun = remember(now.toLocalDate(), place) { LofiMoment.sunTimes(now.atZone(ZoneId.systemDefault()), place) }
            val light = remember(sun, frame, inPreview) { if (inPreview) ({ frame.scene.mix }) else ({ DayCycle.mix(Instant.now(), sun) }) }
            LofiView(loaded, frame, seconds = seconds, light = light)
            if (snapshots != null) SaveWhenLeaving(snapshots) { frame.picture(loaded, seconds(), light()) }
        }
        // The picture holds until the live room underneath is drawing steadily, then fades out over it,
        // so Home never pops; softer from a built-in picture, which matches the live room less closely.
        val shown = picture
        val settled = rememberSettled(ready = frame != null && !inPreview, openedAt)
        val cover by animateFloatAsState(
            if (frame == null || (!inPreview && !settled)) 1f else 0f,
            tween(if (shown?.builtIn == true) BUILT_IN_FADE_MS else COVER_FADE_MS),
            label = "room picture",
        )
        if (shown != null && cover > 0f) {
            Image(shown.image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, alpha = cover)
        }
    }
}

/** Saves the room's picture each time Home goes out of view (an app opens, the screen turns off), drawn with the latest [draw]. */
@Composable
private fun SaveWhenLeaving(snapshots: RoomSnapshot, draw: () -> ImageBitmap) {
    val latest by rememberUpdatedState(draw)
    LifecycleStartEffect(snapshots) {
        onStopOrDispose { snapshots.save(latest) }
    }
}

private class Cover(val image: ImageBitmap, val builtIn: Boolean)

private const val COVER_FADE_MS = 900
private const val BUILT_IN_FADE_MS = 1500

/** True once the live room, drawing since [ready], has run steadily long enough to take over ([WakeHold]). */
@Composable
private fun rememberSettled(ready: Boolean, openedAtNanos: Long): Boolean {
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (!ready || settled) return@LaunchedEffect
        val hold = WakeHold(openedAtNanos)
        while (!withFrameNanos { hold.frame(it) }) Unit
        settled = true
    }
    return settled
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
