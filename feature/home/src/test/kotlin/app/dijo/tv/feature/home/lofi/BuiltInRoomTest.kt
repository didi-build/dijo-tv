package app.dijo.tv.feature.home.lofi

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.IntSize
import app.cash.paparazzi.Paparazzi
import app.dijo.tv.feature.home.TV_1080P
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The first run's pictures of the room: one per time of day, picked by the clock's largest share,
 * shipped at 1080p and small. With `DIJO_RECORD_WAKE=1` the pictures are drawn again from the room
 * itself (clear sky, the clouds where the design drew them) into `src/main/assets/wake/`.
 */
class BuiltInRoomTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = TV_1080P)

    private val images by lazy { LofiImages.load(paparazzi.context.assets) }

    @Test fun `the time of day with the largest share is picked`() {
        assertEquals("dawn", BuiltInRoom.phaseFor(PhaseMix.DAWN))
        assertEquals("night", BuiltInRoom.phaseFor(PhaseMix.NIGHT))
        assertEquals("dusk", BuiltInRoom.phaseFor(PhaseMix(0f, 0.3f, 0.7f, 0f)))
        assertEquals("day", BuiltInRoom.phaseFor(PhaseMix(0.4f, 0.6f, 0f, 0f)))
    }

    @Test fun `each time of day has a small 1080p picture`() {
        for ((phase, mix) in BuiltInRoom.PHASES.zip(listOf(PhaseMix.DAWN, PhaseMix.DAY, PhaseMix.DUSK, PhaseMix.NIGHT))) {
            val picture = assertNotNull(BuiltInRoom.load(paparazzi.context.assets, mix), phase)
            assertEquals(1920 to 1080, picture.width to picture.height, phase)
            val bytes = paparazzi.context.assets.open(BuiltInRoom.path(phase)).use { it.readBytes().size }
            assertTrue(bytes < 300 * 1024, "$phase is $bytes bytes")
        }
    }

    @Test fun `record the pictures`() {
        assumeTrue(System.getenv("DIJO_RECORD_WAKE") == "1")
        val folder = File("src/main/assets/${BuiltInRoom.FOLDER}").apply { mkdirs() }
        for ((phase, mix) in BuiltInRoom.PHASES.zip(listOf(PhaseMix.DAWN, PhaseMix.DAY, PhaseMix.DUSK, PhaseMix.NIGHT))) {
            val frame = LofiFrame.build(images, LofiScene(images.manifest, mix, LofiWeather.CLEAR, MoonPhase(0.5)), IntSize(1920, 1080))
            val file = File(folder, "room_$phase.jpg")
            file.outputStream().use { frame.picture(images, 0.0, mix).asAndroidBitmap().compress(Bitmap.CompressFormat.JPEG, 88, it) }
            println("Built-in room, $phase: ${file.length() / 1024} KB")
        }
    }
}
