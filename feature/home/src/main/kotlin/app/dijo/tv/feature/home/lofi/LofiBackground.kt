package app.dijo.tv.feature.home.lofi

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.LifecycleStartEffect
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.model.WeatherCondition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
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
 *
 * While Home is out of view (an app is open, the screen is off) the room lets go of its images and
 * caches ([LiveRoom]), so the TV is less likely to close the launcher to make room for the app; only
 * the picture saved as Home left is kept. Coming back, that picture shows at once and the live room
 * wakes up over it again (without the fade from black, which is for a cold start).
 *
 * [timeSeconds] fixes the moving parts for screenshot tests, which draw at once. [onFrame] hears about
 * each frame drawn off the main thread, for Developer mode.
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
    val moment = remember(now, place, condition) { LofiMoment.at(now.atZone(ZoneId.systemDefault()), place, condition) }
    // Screenshot tests (the only callers that fix the time) and previews draw at once: they cannot wait.
    if (timeSeconds != null || LocalInspectionMode.current) {
        StillRoom(moment, timeSeconds ?: 0.0, modifier)
        return
    }
    val context = LocalContext.current
    val room = remember { LiveRoom() }
    val snapshots = remember(context) { RoomSnapshot(context.filesDir).also { RoomStart.opened() } }
    val sun = remember(now.toLocalDate(), place) { LofiMoment.sunTimes(now.atZone(ZoneId.systemDefault()), place) }
    val light: () -> PhaseMix = remember(sun) { { DayCycle.mix(Instant.now(), sun) } }
    val seconds = rememberSeconds()
    val latestLight by rememberUpdatedState(light)
    // Heard straight from the lifecycle: Compose stops recomposing while Home is out of view, so letting
    // go cannot wait for a recomposition.
    LifecycleStartEffect(room, snapshots) {
        room.visits.intValue++
        onStopOrDispose { room.letGo(snapshots, seconds(), latestLight()) }
    }
    val visit = room.visits.intValue
    if (visit > 0) key(visit) { RoomVisit(room, snapshots, moment, seconds, light, onFrame, modifier) }
}

/** The room for screenshot tests and previews: drawn at once, at [seconds], in the frame's own light. */
@Composable
private fun StillRoom(moment: LofiMoment, seconds: Double, modifier: Modifier) {
    val assets = LocalContext.current.assets
    val images = remember(assets) { LofiImages.load(assets) }
    BoxWithConstraints(modifier.fillMaxSize().background(DijoColors.Background)) {
        val size = with(LocalDensity.current) { IntSize(maxWidth.roundToPx(), maxHeight.roundToPx()) }
        val frame = remember(images, moment, size) { LofiFrame.build(images, moment.scene(images.manifest), size) }
        LofiView(images, frame, seconds = { seconds })
    }
}

/**
 * The live room's heavy parts: its images, its frame and the picture covering it. Kept here, not in
 * the composition, which Compose holds on to while Home is out of view; [letGo] lets go of them there
 * and then. Read while drawing, so the room redraws when they change.
 */
internal class LiveRoom {
    /** Counts Home coming into view; each one starts the room afresh. */
    val visits = mutableIntStateOf(0)

    // Plain fields, not snapshot state, whose old values Compose may keep; [changes] tells readers.
    private val changes = mutableIntStateOf(0)
    @Volatile private var heldImages: LofiImages? = null
    @Volatile private var heldFrame: LofiFrame? = null
    @Volatile private var heldCover: Cover? = null

    var images: LofiImages?
        get() = heldImages.also { changes.intValue }
        set(value) { heldImages = value; changes.intValue++ }
    var frame: LofiFrame?
        get() = heldFrame.also { changes.intValue }
        set(value) { heldFrame = value; changes.intValue++ }
    var cover: Cover?
        get() = heldCover.also { changes.intValue }
        set(value) { heldCover = value; changes.intValue++ }

    /**
     * Home went out of view: saves the room's picture, keeps that picture as the cover for coming back,
     * and lets go of the rest; then, the picture saved, asks for a garbage collection so the memory goes
     * back to the TV now, and notes what the app holds while away, for Developer mode ([RoomAway]).
     */
    fun letGo(snapshots: RoomSnapshot, t: Double, mix: PhaseMix) {
        val leaving = frame
        val decoded = images
        frame = null
        images = null
        cover = null
        if (leaving == null || decoded == null) {
            RoomAway.measureSoon()
            return
        }
        snapshots.save({ leaving.picture(decoded, t, mix) }) { drawn ->
            // Sent to the GPU now, while Home is away, so coming back does not wait for it.
            if (drawn != null) cover = Cover(drawn, builtIn = false).also { drawn.prepareToDraw() }
            RoomAway.measureSoon()
        }
    }
}

/** One stretch of Home in view: the cover, then the live room waking up under it. */
@Composable
private fun RoomVisit(
    room: LiveRoom,
    snapshots: RoomSnapshot,
    moment: LofiMoment,
    seconds: () -> Double,
    light: () -> PhaseMix,
    onFrame: (LofiReport) -> Unit,
    modifier: Modifier,
) {
    val assets = LocalContext.current.assets
    val openedAt = remember { System.nanoTime() }
    LaunchedEffect(Unit) {
        if (room.cover == null) {
            room.cover = withContext(Dispatchers.IO) {
                (snapshots.load()?.let { Cover(it, builtIn = false) } ?: BuiltInRoom.load(assets, moment.mix)?.let { Cover(it, builtIn = true) })
                    ?.also { it.image.prepareToDraw() }
            }
        }
        if (room.cover != null) RoomStart.pictureShown()
    }
    LaunchedEffect(Unit) { room.images = withContext(RoomWork.dispatcher) { LofiImages.load(assets) } }
    BoxWithConstraints(modifier.fillMaxSize().background(DijoColors.Background)) {
        val size = with(LocalDensity.current) { IntSize(maxWidth.roundToPx(), maxHeight.roundToPx()) }
        BuildFrames(room, moment, size, onFrame)
        // The picture holds until the live room underneath is drawing steadily, then fades out over it,
        // so Home never pops; softer from a built-in picture, which matches the live room less closely.
        val settled = rememberSettled(ready = room.frame != null, openedAt)
        val fade by animateFloatAsState(
            if (settled) 0f else 1f,
            tween(if (room.cover?.builtIn == true) BUILT_IN_FADE_MS else COVER_FADE_MS),
            label = "room picture",
        )
        Box(
            Modifier.fillMaxSize().drawBehind {
                val frame = room.frame
                val images = room.images
                if (frame != null && images != null) drawRoom(images, frame, seconds(), light())
                // Until there is a live room the picture shows fully, whatever the fade says.
                val alpha = if (frame == null) 1f else fade
                val picture = room.cover?.image
                if (picture != null && alpha > 0f) {
                    drawImage(picture, dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()), alpha = alpha)
                }
            },
        )
    }
}

internal class Cover(val image: ImageBitmap, val builtIn: Boolean)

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
 * Draws the frame for [moment] off the main thread ([RoomWork]), once the images are in, and again each time the
 * moment or size changes; the previous frame stays up until the next is ready. Each is timed and
 * reported to [onFrame]. Only small values are kept in the composition: the frame goes into [room].
 */
@Composable
private fun BuildFrames(room: LiveRoom, moment: LofiMoment, size: IntSize, onFrame: (LofiReport) -> Unit) {
    val tell by rememberUpdatedState(onFrame)
    LaunchedEffect(moment, size) {
        val images = snapshotFlow { room.images }.filterNotNull().first()
        val (built, report) = withContext(RoomWork.dispatcher) {
            val start = SystemClock.elapsedRealtimeNanos()
            val built = LofiFrame.build(images, moment.scene(images.manifest), size)
            val end = SystemClock.elapsedRealtimeNanos()
            built.prepareToDraw(images)
            built to LofiReport((end - start) / 1_000_000, end / 1_000_000, images.decodedBytes(), built.cacheBytes(), moment.mix)
        }
        if (room.images !== images) return@LaunchedEffect // Home went out of view meanwhile
        room.frame = built
        RoomStart.shown()
        tell(report)
    }
}

/**
 * Seconds since local midnight, advanced every frame, so the clouds are where they would be at this
 * time of day rather than starting over each time Home opens. Read only while drawing.
 */
@Composable
private fun rememberSeconds(): () -> Double {
    val state = remember { mutableDoubleStateOf(secondsSinceMidnight()) }
    LaunchedEffect(Unit) {
        val start = secondsSinceMidnight()
        val first = withInfiniteAnimationFrameMillis { it }
        while (true) withInfiniteAnimationFrameMillis { ms -> state.doubleValue = start + (ms - first) / 1000.0 }
    }
    return remember { { state.doubleValue } }
}

private fun secondsSinceMidnight(): Double = LocalDateTime.now().toLocalTime().toNanoOfDay() / 1e9
