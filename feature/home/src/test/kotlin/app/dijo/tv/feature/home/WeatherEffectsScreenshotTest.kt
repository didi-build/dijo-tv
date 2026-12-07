package app.dijo.tv.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.Text
import app.cash.paparazzi.Paparazzi
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.DijoTheme
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.cssLineHeight
import app.dijo.tv.core.designsystem.dijoText
import app.dijo.tv.core.model.WeatherCondition
import app.dijo.tv.core.model.WeatherCondition.CLEAR_NIGHT
import app.dijo.tv.core.model.WeatherCondition.CLOUDY_NIGHT
import app.dijo.tv.core.model.WeatherCondition.PARTLY_CLOUDY_NIGHT
import app.dijo.tv.core.model.WeatherCondition.THUNDERSTORM
import com.android.resources.ScreenOrientation
import org.junit.Rule
import org.junit.Test

/**
 * All 15 weather looks side by side, each in a copy of the header's clock block at real size, to
 * compare against the canvas board "Weather effects". The storm is pinned to the moment its bolt
 * flickers; the rest share one moment.
 */
class WeatherEffectsScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        // 1.5 px per canvas px, as on the TV: 1280 canvas px wide, two 600 px tiles per row.
        deviceConfig = TV_1080P.copy(screenHeight = 3080, orientation = ScreenOrientation.PORTRAIT),
        theme = "android:Theme.DeviceDefault.NoActionBar",
        maxPercentDifference = 0.1,
    )

    @Test fun allLooks() = paparazzi.snapshot {
        DijoTheme {
            Column(
                Modifier.background(Color(0xFF070A12)).padding(horizontal = 30.cdp, vertical = 30.cdp),
                verticalArrangement = Arrangement.spacedBy(18.cdp),
            ) {
                WeatherCondition.entries.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(20.cdp)) {
                        pair.forEach { Look(it) }
                    }
                }
            }
        }
    }

    @Composable
    private fun Look(condition: WeatherCondition) {
        val night = condition in setOf(CLEAR_NIGHT, PARTLY_CLOUDY_NIGHT, CLOUDY_NIGHT)
        val time = if (condition == THUNDERSTORM) BOLT_DELAY + 0.886f * BOLT_PERIOD + 0.001f else 4f
        Column {
            Box(
                Modifier
                    .size(600.cdp, 200.cdp)
                    .clip(RoundedCornerShape(14.cdp))
                    .background(Color(0xFF0B0F1A))
                    .background(Brush.radialGradient(listOf(Color(0x6B6258C4), Color.Transparent), center = Offset(108f, 0f), radius = 700f))
                    .border(1.cdp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.cdp)),
            ) {
                // The same layering as HomeHeader: the effect behind the clock, 30 px left and 16 px up.
                Box(Modifier.offset(40.cdp, 30.cdp).width(460.cdp)) {
                    Box(Modifier.matchParentSize()) {
                        WeatherEffect(
                            condition,
                            Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).offset((-30).cdp, (-16).cdp),
                            timeSeconds = time,
                        )
                    }
                    Column {
                        Text(
                            if (night) "9:41" else "6:06",
                            style = dijoText(DijoText.Clock),
                            color = DijoColors.TextPrimary,
                            modifier = Modifier.cssLineHeight((88f * 0.95f).cdp),
                        )
                        Text(
                            "Sunday, December 6",
                            style = dijoText(DijoText.Date),
                            color = DijoColors.TextSecondary,
                            modifier = Modifier.padding(top = 10.cdp),
                        )
                    }
                }
            }
            Text(
                condition.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() },
                style = dijoText(DijoText.SectionTitle),
                color = DijoColors.SectionTitle,
                modifier = Modifier.padding(top = 8.cdp),
            )
        }
    }
}
