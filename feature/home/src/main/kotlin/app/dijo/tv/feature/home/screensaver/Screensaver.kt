package app.dijo.tv.feature.home.screensaver

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.cssLineHeight
import app.dijo.tv.core.designsystem.dijoText
import app.dijo.tv.feature.home.HeaderText
import app.dijo.tv.feature.home.rememberMinuteClock
import app.dijo.tv.feature.home.rememberUse24Hour
import java.time.LocalDateTime

/**
 * The screensaver, probe version: the time and date on Home's dark background, and a small line
 * saying it is dijo-tv's, so it can't be mistaken for the TV's own screensaver. Nothing moves
 * except the clock, once a minute; the text shifts a few pixels each minute so nothing stays lit
 * in one place for hours. No network, no location. The real look is designed next.
 */
@Composable
fun Screensaver(now: LocalDateTime? = null, use24Hour: Boolean? = null) {
    val clock = now ?: rememberMinuteClock()
    val h24 = use24Hour ?: rememberUse24Hour()
    val drift = ScreensaverDrift.at(clock.minute)
    Box(Modifier.fillMaxSize().background(DijoColors.Background)) {
        Column(
            Modifier.align(Alignment.Center).offset(drift.x.cdp, drift.y.cdp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                HeaderText.clock(clock, h24),
                style = dijoText(DijoText.Clock),
                color = DijoColors.TextPrimary,
                modifier = Modifier.cssLineHeight((88f * 0.95f).cdp),
            )
            Text(
                HeaderText.date(clock),
                style = dijoText(DijoText.Date),
                color = DijoColors.TextSecondary,
                modifier = Modifier.padding(top = 10.cdp),
            )
        }
        Text(
            "dijo-tv screensaver · probe",
            style = dijoText(DijoText.Hint),
            color = DijoColors.TextFaint,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.cdp),
        )
    }
}

/** Where the clock sits for a given minute: a slow loop through nearby spots, canvas pixels from the centre. */
internal object ScreensaverDrift {
    data class Offset(val x: Int, val y: Int)

    private val spots = listOf(
        Offset(0, 0), Offset(24, -12), Offset(40, 8), Offset(16, 24), Offset(-16, 20),
        Offset(-36, 4), Offset(-28, -16), Offset(-8, -28), Offset(20, -28), Offset(36, -8),
    )

    fun at(minute: Int): Offset = spots[Math.floorMod(minute, spots.size)]
}
