package app.dijo.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.dijo.tv.core.designsystem.DijoTheme
import app.dijo.tv.core.model.WeatherCondition
import app.dijo.tv.core.model.WeatherNow
import app.dijo.tv.data.favorites.DefaultFavorites
import app.dijo.tv.data.favorites.StoredFavorites
import app.dijo.tv.data.favorites.StoredRecentApps
import app.dijo.tv.data.favorites.homeStore
import app.dijo.tv.feature.home.HomeDependencies
import app.dijo.tv.feature.home.HomeRoute
import app.dijo.tv.feature.home.HomeUiState
import app.dijo.tv.system.tv.NotYetSupportedInputs
import app.dijo.tv.system.tv.PackageManagerTvApps

/**
 * Single Activity. Favorites, Recent and installed apps are real and saved on the TV; the header's weather is a fixed sample
 * until the data layer lands (M3).
 */
class MainActivity : ComponentActivity() {
    private val home by lazy {
        HomeDependencies(
            favorites = StoredFavorites(applicationContext.homeStore, DefaultFavorites.seed),
            recent = StoredRecentApps(applicationContext.homeStore),
            tvApps = PackageManagerTvApps(applicationContext),
            tvInputs = NotYetSupportedInputs,
            inputs = DefaultFavorites.inputs,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DijoTheme {
                HomeRoute(SampleState, home)
            }
        }
    }

    private companion object {
        val SampleState = HomeUiState(weather = WeatherNow(WeatherCondition.SNOW, -3, "Light snow"))
    }
}
