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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration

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

    /**
     * Config fetch schedule (ARCHITECTURE.md 8.1): on start and on every return to Home if GitHub has
     * not answered for 5 minutes, then every 30 minutes while Home is on screen. Fetching on network
     * return and "Sync now" come with the connectivity state and Settings.
     */
    private fun syncConfigWhileVisible() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                app.config.refreshIfOlderThan(STALE_AFTER)
                while (true) {
                    delay(SYNC_EVERY.toMillis())
                    app.config.refresh()
                }
            }
        }
    }

    private companion object {
        val SampleState = HomeUiState(weather = WeatherNow(WeatherCondition.SNOW, -3, "Light snow"))
        val STALE_AFTER: Duration = Duration.ofMinutes(5)
        val SYNC_EVERY: Duration = Duration.ofMinutes(30)
    }
}
