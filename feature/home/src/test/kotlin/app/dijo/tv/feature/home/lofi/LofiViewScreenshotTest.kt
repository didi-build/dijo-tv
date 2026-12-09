package app.dijo.tv.feature.home.lofi

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import app.cash.paparazzi.Paparazzi
import app.dijo.tv.feature.home.TV_1080P
import org.junit.Rule
import org.junit.Test

/**
 * The room and its live sky at each time of day, at the moment the clouds sit where the design drew
 * them, to compare against the board renders (`KEEP_REFS` in `design/lofi/export/build.sh`).
 */
class LofiViewScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = TV_1080P, theme = "android:Theme.DeviceDefault.NoActionBar", maxPercentDifference = 0.1)

    private val images by lazy { LofiImages.load(paparazzi.context.assets) }

    private fun shot(mix: PhaseMix, look: LofiWeather = LofiWeather.CLEAR, moon: MoonPhase = MoonPhase(0.5), seconds: Double = 0.0) {
        val scene = LofiScene(images.manifest, mix, look, moon)
        paparazzi.snapshot {
            Box(Modifier.fillMaxSize()) { LofiView(images, scene, seconds = { seconds }) }
        }
    }

    @Test fun dawn() = shot(PhaseMix.DAWN)
    @Test fun day() = shot(PhaseMix.DAY)
    @Test fun dusk() = shot(PhaseMix.DUSK)
    @Test fun night() = shot(PhaseMix.NIGHT)
    @Test fun nightCrescentMoon() = shot(PhaseMix.NIGHT, moon = MoonPhase(0.85))
    @Test fun dayCloudsHaveDrifted() = shot(PhaseMix.DAY, seconds = 40.0)
    @Test fun dayHeavyRain() = shot(PhaseMix.DAY, LofiWeather.HEAVY_RAIN)
    @Test fun duskIntoNight() = shot(PhaseMix(0f, 0f, 0.5f, 0.5f))
}
