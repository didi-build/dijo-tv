package app.dijo.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.dijo.tv.core.designsystem.DijoTheme
import app.dijo.tv.core.model.WeatherCondition
import app.dijo.tv.core.model.WeatherNow
import app.dijo.tv.feature.home.HomeRoute
import app.dijo.tv.feature.home.HomeUiState
import kotlinx.coroutines.launch

/**
 * Single Activity. Favorites, Recent, installed apps and the config are real; the header's weather
 * is a fixed sample until M3 step 4.
 */
class MainActivity : ComponentActivity() {
    private val app get() = application as DijoApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DijoTheme {
                HomeRoute(SampleState, app.home)
            }
        }
        syncConfigWhileVisible()
    }

    /** Fetches the config on its schedule while Home is on screen (see [app.dijo.tv.data.config.ConfigSync]). */
    private fun syncConfigWhileVisible() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { app.configSync.run() }
        }
    }

    private companion object {
        val SampleState = HomeUiState(weather = WeatherNow(WeatherCondition.SNOW, -3, "Light snow"))
    }
}
