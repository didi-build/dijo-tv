package app.dijo.tv.feature.home.lofi

import androidx.compose.ui.unit.IntSize
import app.cash.paparazzi.Paparazzi
import app.dijo.tv.feature.home.TV_1080P
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Home going out of view: the live room lets go of its images and frame there and then (Compose does
 * not recompose while Home is hidden, so this cannot wait for it), saves its picture, and keeps only
 * that picture, to cover the room when Home comes back. Paparazzi provides Android's graphics.
 */
class LiveRoomTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = TV_1080P)
    @get:Rule val folder = TemporaryFolder()

    private fun waitFor(what: String, done: () -> Boolean) {
        val until = System.currentTimeMillis() + 20_000
        while (!done()) {
            check(System.currentTimeMillis() < until) { "timed out waiting for $what" }
            Thread.sleep(20)
        }
    }

    @Test fun `leaving Home lets go of the room and keeps the picture it saved`() {
        val images = LofiImages.load(paparazzi.context.assets)
        val room = LiveRoom()
        room.images = images
        room.frame = LofiFrame.build(images, LofiScene(images.manifest, PhaseMix.DUSK, LofiWeather.CLEAR, MoonPhase(0.5)), IntSize(1920, 1080))
        room.cover = Cover(room.frame!!.picture(images, 0.0, PhaseMix.DUSK), builtIn = true)
        val snapshots = RoomSnapshot(folder.root)

        room.letGo(snapshots, 12.0, PhaseMix.DUSK)
        assertNull(room.images, "images let go at once")
        assertNull(room.frame, "frame let go at once")

        waitFor("the picture to be saved") { room.cover != null }
        val cover = assertNotNull(room.cover)
        assertFalse(cover.builtIn, "the saved picture, not the built-in one")
        assertEquals(1920 to 1080, cover.image.width to cover.image.height)
        assertNotNull(snapshots.load(), "and written for a cold start")
        waitFor("the memory to be measured") { RoomAway.bytes != null }
    }

    @Test fun `leaving before the room was drawn keeps nothing and saves nothing`() {
        val room = LiveRoom()
        room.cover = null
        room.letGo(RoomSnapshot(folder.root), 0.0, PhaseMix.DAY)
        Thread.sleep(200)
        assertNull(room.cover)
        assertTrue(folder.root.listFiles().orEmpty().isEmpty())
    }
}
