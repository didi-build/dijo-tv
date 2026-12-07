package app.dijo.tv.feature.home

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.dijo.tv.core.designsystem.DijoTheme
import app.dijo.tv.core.model.WeatherCondition
import app.dijo.tv.core.model.WeatherNow
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime

/**
 * Screenshots of the home screen on a 1080p TV, compared against the committed images in CI.
 * Record new images with `./gradlew :feature:home:recordPaparazziDebug` after an intended change.
 */
class HomeScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = TV_1080P,
        theme = "android:Theme.DeviceDefault.NoActionBar",
        maxPercentDifference = 0.1,
    )

    private val now = LocalDateTime.of(2026, 12, 6, 18, 6)

    private fun snap(state: HomeUiState, timeSeconds: Float = 4f) = paparazzi.snapshot {
        DijoTheme { HomeScreen(state, now = now, use24Hour = false, timeSeconds = timeSeconds) }
    }

    @Test fun snow() = snap(HomeUiState(WeatherNow(WeatherCondition.SNOW, -3, "Light snow")))
    @Test fun rain() = snap(HomeUiState(WeatherNow(WeatherCondition.RAIN, 7, "Rain")))
    @Test fun sunny() = snap(HomeUiState(WeatherNow(WeatherCondition.SUNNY, 12, "Sunny")))
    @Test fun cloudy() = snap(HomeUiState(WeatherNow(WeatherCondition.CLOUDY, 4, "Cloudy")))

    @Test fun offline() = snap(
        HomeUiState(WeatherNow(WeatherCondition.SNOW, -3, "Light snow"), weatherStaleLabel = "3 h ago", isOffline = true),
    )

    @Test fun updateReady() = snap(
        HomeUiState(WeatherNow(WeatherCondition.SNOW, -3, "Light snow"), updateReady = true),
        timeSeconds = 0.6f,
    )

    /** The background half a minute in, to see the orbs have moved and shifted hue. */
    @Test fun backgroundLater() = snap(HomeUiState(WeatherNow(WeatherCondition.SNOW, -3, "Light snow")), timeSeconds = 30f)

    private companion object {
        val TV_1080P = DeviceConfig.PIXEL_5.copy(
            screenWidth = 1920,
            screenHeight = 1080,
            xdpi = 320,
            ydpi = 320,
            density = Density.XHIGH,
            orientation = ScreenOrientation.LANDSCAPE,
            softButtons = false,
        )
    }
}
