package app.dijo.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.dijo.tv.core.designsystem.DijoTheme
import app.dijo.tv.core.model.WeatherCondition
import app.dijo.tv.core.model.WeatherNow
import app.dijo.tv.feature.home.HomeScreen
import app.dijo.tv.feature.home.HomeUiState

/** Single Activity. Until the data layer lands (M3), the home screen draws a fixed sample state. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DijoTheme {
                HomeScreen(SampleState)
            }
        }
    }

    private companion object {
        val SampleState = HomeUiState(weather = WeatherNow(WeatherCondition.SNOW, -3, "Light snow"))
    }
}
