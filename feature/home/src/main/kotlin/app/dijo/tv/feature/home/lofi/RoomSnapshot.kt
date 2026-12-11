package app.dijo.tv.feature.home.lofi

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * A picture of the room as Home was last left, kept on the TV, so that after a cold start Home shows
 * the room at once and the live room fades in over it, instead of a plain background and a pop
 * ("seamless over effects", decided Dec 10). Saved when Home goes out of view, not every minute, so
 * it costs the TV's storage almost nothing: one JPEG of about 300 KB, rewritten in place.
 */
internal class RoomSnapshot(directory: File) {
    private val file = File(directory, FILE)

    /** The last picture, or null on the first run (or if it cannot be read). Decoding takes a few tens of ms. */
    fun load(): ImageBitmap? = runCatching { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull()

    /**
     * Draws the picture with [draw] and writes it, off the main thread. A half-written file is never left
     * behind. [then] hears the picture drawn (null if it could not be drawn or written), on that thread.
     */
    fun save(draw: () -> ImageBitmap, then: (ImageBitmap?) -> Unit = {}) {
        saving.launch { then(saveNow(draw)) }
    }

    /** [save], waiting for it to finish: the picture drawn, or null if it could not be drawn or written. */
    suspend fun saveNow(draw: () -> ImageBitmap): ImageBitmap? = lock.withLock {
        runCatching {
            val drawn = draw()
            val partial = File(file.parentFile, "$FILE.part")
            partial.outputStream().use { drawn.asAndroidBitmap().compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
            check(partial.renameTo(file))
            drawn
        }.getOrNull()
    }

    private companion object {
        const val FILE = "lofi-room.jpg"
        const val QUALITY = 88
        val lock = Mutex()

        /** Outlives Home's composition: a save that starts as Home leaves still finishes. */
        val saving = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
