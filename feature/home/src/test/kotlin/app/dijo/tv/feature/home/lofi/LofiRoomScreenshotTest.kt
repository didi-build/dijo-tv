package app.dijo.tv.feature.home.lofi

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import app.cash.paparazzi.Paparazzi
import app.dijo.tv.feature.home.TV_1080P
import org.junit.Rule
import org.junit.Test

/**
 * The room at each time of day in clear weather, over the design's own sky render (the live sky comes
 * later), to compare against the board renders. Plus two weathers that change the room's light.
 */
class LofiRoomScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = TV_1080P, theme = "android:Theme.DeviceDefault.NoActionBar", maxPercentDifference = 0.1)

    private val images by lazy { LofiImages.load(paparazzi.context.assets) }

    private fun shot(phase: String, mix: PhaseMix, look: LofiWeather = LofiWeather.CLEAR) {
        val sky = javaClass.classLoader!!.getResourceAsStream("lofi/sky_$phase.webp")!!.use { BitmapFactory.decodeStream(it).asImageBitmap() }
        val plan = RoomPlan.of(LofiScene(images.manifest, mix, look, MoonPhase(0.5)), images.manifest)
        paparazzi.snapshot {
            Box(Modifier.fillMaxSize()) {
                LofiRoom(images, plan, sky = { drawImage(sky, dstSize = IntSize(size.width.toInt(), size.height.toInt())) })
            }
        }
    }

    @Test fun dawn() = shot("dawn", PhaseMix.DAWN)
    @Test fun day() = shot("day", PhaseMix.DAY)
    @Test fun dusk() = shot("dusk", PhaseMix.DUSK)
    @Test fun night() = shot("night", PhaseMix.NIGHT)
    @Test fun dayHeavyRain() = shot("day", PhaseMix.DAY, LofiWeather.HEAVY_RAIN)
    @Test fun duskIntoNight() = shot("night", PhaseMix(0f, 0f, 0.5f, 0.5f))
}
