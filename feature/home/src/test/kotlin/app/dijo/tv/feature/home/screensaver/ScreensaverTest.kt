package app.dijo.tv.feature.home.screensaver

import app.cash.paparazzi.Paparazzi
import app.dijo.tv.core.designsystem.DijoTheme
import app.dijo.tv.feature.home.TV_1080P
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime
import kotlin.math.abs

/** The screensaver probe: a screenshot, and the clock's slow drift. */
class ScreensaverTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = TV_1080P,
        theme = "android:Theme.DeviceDefault.NoActionBar",
        maxPercentDifference = 0.1,
    )

    @Test fun probe() = paparazzi.snapshot {
        DijoTheme { Screensaver(now = LocalDateTime.of(2026, 12, 6, 18, 6), use24Hour = false) }
    }

    @Test fun driftStartsCentredAndRepeatsEveryTenMinutes() {
        assertEquals(ScreensaverDrift.Offset(0, 0), ScreensaverDrift.at(0))
        assertEquals(ScreensaverDrift.at(3), ScreensaverDrift.at(13))
        assertEquals(ScreensaverDrift.at(59), ScreensaverDrift.at(9))
    }

    @Test fun driftStaysNearTheCentreAndMovesEveryMinute() {
        val spots = (0 until 10).map(ScreensaverDrift::at)
        assertTrue(spots.all { abs(it.x) <= 40 && abs(it.y) <= 40 })
        assertTrue(spots.zipWithNext().all { (a, b) -> a != b })
    }
}
