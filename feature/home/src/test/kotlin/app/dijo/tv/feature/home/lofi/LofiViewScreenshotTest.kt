package app.dijo.tv.feature.home.lofi

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import app.cash.paparazzi.Paparazzi
import app.dijo.tv.feature.home.TV_1080P
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertTrue

/**
 * The room and its live sky at each time of day, at the moment the clouds sit where the design drew
 * them, to compare against the board renders (`KEEP_REFS` in `design/lofi/export/build.sh`).
 */
class LofiViewScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = TV_1080P, theme = "android:Theme.DeviceDefault.NoActionBar", maxPercentDifference = 0.1)

    private val images by lazy { LofiImages.load(paparazzi.context.assets) }

    private fun shot(mix: PhaseMix, look: LofiWeather = LofiWeather.CLEAR, moon: MoonPhase = MoonPhase(0.5), seconds: Double = 0.0, light: PhaseMix = mix) {
        val frame = LofiFrame.build(images, LofiScene(images.manifest, mix, look, moon), IntSize(1920, 1080))
        paparazzi.snapshot {
            Box(Modifier.fillMaxSize()) { LofiView(images, frame, seconds = { seconds }, light = { light }) }
        }
    }

    /** Only the times of day on screen keep their large images decoded. */
    @Test fun onlyTheTimesOfDayInUseStayDecoded() {
        LofiFrame.build(images, LofiScene(images.manifest, PhaseMix(0.5f, 0.5f, 0f, 0f), LofiWeather.CLEAR, MoonPhase(0.5)), IntSize(1920, 1080))
        val both = images.decodedLayers()
        assertTrue("back_dawn" in both && "back_day" in both && "front_dawn" in both && "front_day" in both, "$both")
        LofiFrame.build(images, LofiScene(images.manifest, PhaseMix.DAY, LofiWeather.CLEAR, MoonPhase(0.5)), IntSize(1920, 1080))
        val day = images.decodedLayers()
        assertTrue("back_day" in day && "back_dawn" !in day && "front_dawn" !in day && "sunlight_dawn" !in day, "$day")
    }

    /**
     * What Developer mode reports at 1080p, held to the budget since the room became one image (Dec 10):
     * one time of day about 47 MB, a cross-fade about 64 MB (images and caches together; before, 65 and 85).
     * The swaying curtains and plants (Dec 11) add about 12 MB of their own images: 59 and 76 MB.
     */
    @Test fun memoryReportedForDeveloperMode() {
        val mb = 1024.0 * 1024.0
        fun total(mix: PhaseMix): Double {
            val frame = LofiFrame.build(images, LofiScene(images.manifest, mix, LofiWeather.CLEAR, MoonPhase(0.5)), IntSize(1920, 1080))
            val caches = frame.cacheBytes() / mb
            val decoded = images.decodedBytes() / mb
            println("Lo-fi memory at 1080p, $mix: images ${"%.1f".format(decoded)} MB, caches ${"%.1f".format(caches)} MB")
            return decoded + caches
        }
        val one = total(PhaseMix.DUSK)
        val fade = total(PhaseMix(0f, 0f, 0.5f, 0.5f))
        assertTrue(one in 45.0..65.0, "one time of day: $one MB")
        assertTrue(fade in 60.0..82.0 && fade > one, "cross-fade: $fade MB")
    }

    /** A frame drawn for midday, shown later in the afternoon: only the sun has moved on, down its path towards dusk. */
    @Test fun sunMovesOnBetweenFrames() = shot(PhaseMix.DAY, light = PhaseMix(0f, 0.6f, 0.4f, 0f))

    @Test fun dawn() = shot(PhaseMix.DAWN)
    @Test fun day() = shot(PhaseMix.DAY)
    @Test fun dusk() = shot(PhaseMix.DUSK)
    @Test fun night() = shot(PhaseMix.NIGHT)
    @Test fun nightCrescentMoon() = shot(PhaseMix.NIGHT, moon = MoonPhase(0.85))
    @Test fun dayCloudsHaveDrifted() = shot(PhaseMix.DAY, seconds = 40.0)

    /** Mid-breath, with steam rising (2 s in: breath held, three wisps up). */
    @Test fun duskBreathingAndSteam() = shot(PhaseMix.DUSK, seconds = 2.0)
    @Test fun duskIntoNight() = shot(PhaseMix(0f, 0f, 0.5f, 0.5f))

    // Weather, at the same moments as the design references (every weather animation at its start)
    @Test fun dayPartlyCloudy() = shot(PhaseMix.DAY, LofiWeather.PARTLY_CLOUDY)
    @Test fun duskCloudy() = shot(PhaseMix.DUSK, LofiWeather.CLOUDY)
    @Test fun dayFog() = shot(PhaseMix.DAY, LofiWeather.FOG)
    @Test fun dayRain() = shot(PhaseMix.DAY, LofiWeather.RAIN)
    @Test fun dawnSleet() = shot(PhaseMix.DAWN, LofiWeather.SLEET)
    @Test fun dayHeavySnow() = shot(PhaseMix.DAY, LofiWeather.HEAVY_SNOW)
    @Test fun nightHeavySnow() = shot(PhaseMix.NIGHT, LofiWeather.HEAVY_SNOW)

    /** The moment the bolt flickers on (2 s delay + 88.6% of its 9 s loop). */
    @Test fun nightStormLightning() = shot(PhaseMix.NIGHT, LofiWeather.THUNDERSTORM, seconds = 9.974)
}
