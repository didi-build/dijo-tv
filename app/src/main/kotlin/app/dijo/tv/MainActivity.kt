package app.dijo.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.dijo.tv.core.designsystem.DijoTheme
import app.dijo.tv.feature.home.HomeRoute
import app.dijo.tv.feature.settings.ComeBackRoute
import app.dijo.tv.feature.settings.SettingsRoute
import kotlinx.coroutines.launch

/** Single Activity. Everything Home shows comes from [DijoApp]'s data sources. */
class MainActivity : ComponentActivity() {
    private val app get() = application as DijoApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DijoTheme {
                HomeRoute(app.home, settings = { onClose -> SettingsRoute(app.settings, onClose) })
                ComeBackRoute(app.homeCapture)
            }
        }
        syncWhileVisible()
    }

    /**
     * Fetches the config and the weather on their schedules while Home is on screen
     * (see [app.dijo.tv.data.config.ConfigSync] and [app.dijo.tv.data.weather.WeatherSync]).
     */
    private fun syncWhileVisible() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { app.configSync.run() }
                launch { app.weatherSync.run() }
            }
        }
    }
}
