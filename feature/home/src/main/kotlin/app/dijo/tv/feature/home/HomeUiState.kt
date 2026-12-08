package app.dijo.tv.feature.home

import app.dijo.tv.core.model.WeatherNow

/** Everything the home screen draws. Built by [HomeRoute] from the data sources; set directly by screenshot tests. */
data class HomeUiState(
    val weather: WeatherNow?,
    /** "3 h ago" when the weather is stale, null when fresh. */
    val weatherStaleLabel: String? = null,
    val isOffline: Boolean = false,
    val updateReady: Boolean = false,
    val favorites: List<FavoriteTile> = emptyList(),
    /** The name phones show for this TV in their Cast menu; null hides the line. */
    val castName: String? = null,
)
