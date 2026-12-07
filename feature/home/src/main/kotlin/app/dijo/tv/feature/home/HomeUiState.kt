package app.dijo.tv.feature.home

import app.dijo.tv.core.model.WeatherNow

/** Everything the home screen draws. Built from data sources from M3 on; a sample until then. */
data class HomeUiState(
    val weather: WeatherNow?,
    /** "3 h ago" when the weather is stale, null when fresh. */
    val weatherStaleLabel: String? = null,
    val isOffline: Boolean = false,
    val updateReady: Boolean = false,
    val favorites: List<FavoriteTile> = emptyList(),
)
