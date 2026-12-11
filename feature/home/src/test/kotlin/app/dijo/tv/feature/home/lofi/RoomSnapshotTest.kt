package app.dijo.tv.feature.home.lofi

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.IntSize
import app.cash.paparazzi.Paparazzi
import app.dijo.tv.feature.home.TV_1080P
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The saved picture of the room that covers a cold start: what is written reads back the same size,
 * close in colour (it is a JPEG), and a first run has none. Paparazzi provides Android's graphics.
 */
class RoomSnapshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = TV_1080P)
    @get:Rule val folder = TemporaryFolder()

    private val images by lazy { LofiImages.load(paparazzi.context.assets) }

    @Test fun `a first run has no picture`() {
        assertNull(RoomSnapshot(folder.root).load())
    }

    @Test fun `the room is saved and read back`() = runBlocking {
        val frame = LofiFrame.build(images, LofiScene(images.manifest, PhaseMix.DUSK, LofiWeather.CLEAR, MoonPhase(0.5)), IntSize(1920, 1080))
        val drawn = frame.picture(images, 0.0, PhaseMix.DUSK)
        val snapshots = RoomSnapshot(folder.root)
        assertNotNull(snapshots.saveNow { drawn })
        val read = snapshots.load() ?: error("nothing read back")
        assertEquals(1920 to 1080, read.width to read.height)
        val a = drawn.asAndroidBitmap().getPixel(960, 700)
        val b = read.asAndroidBitmap().getPixel(960, 700)
        for (shift in listOf(16, 8, 0)) {
            val d = kotlin.math.abs(((a shr shift) and 0xFF) - ((b shr shift) and 0xFF))
            assertTrue(d < 12, "colour channel off by $d")
        }
        assertTrue(folder.root.listFiles().orEmpty().none { it.name.endsWith(".part") }, "no half-written file left")
        val size = folder.root.listFiles().orEmpty().single().length()
        println("Room picture at 1080p: ${size / 1024} KB")
        assertTrue(size < 600 * 1024, "picture is $size bytes")
    }
}
