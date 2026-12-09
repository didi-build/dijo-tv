package app.dijo.tv.feature.home.lofi

import app.dijo.tv.core.model.WeatherCondition

/**
 * The 12 weather looks of the Lo-fi room (canvas boards "Lo-fi weather · LOCKED"). The header's 15
 * conditions fold into 12 because the room already shows day and night. [key] names the look in the
 * manifest.
 */
enum class LofiWeather(val key: String) {
    CLEAR("clear"),
    PARTLY_CLOUDY("partly"),
    CLOUDY("cloudy"),
    FOG("fog"),
    DRIZZLE("drizzle"),
    RAIN("rain"),
    HEAVY_RAIN("heavyrain"),
    THUNDERSTORM("storm"),
    SLEET("sleet"),
    FLURRIES("flurries"),
    SNOW("snow"),
    HEAVY_SNOW("heavysnow"),
    ;

    companion object {
        /** No weather yet (or too old to show): the room is drawn clear. */
        fun of(condition: WeatherCondition?): LofiWeather = when (condition) {
            null, WeatherCondition.CLEAR_DAY, WeatherCondition.CLEAR_NIGHT -> CLEAR
            WeatherCondition.PARTLY_CLOUDY_DAY, WeatherCondition.PARTLY_CLOUDY_NIGHT -> PARTLY_CLOUDY
            WeatherCondition.CLOUDY, WeatherCondition.CLOUDY_NIGHT -> CLOUDY
            WeatherCondition.FOG -> FOG
            WeatherCondition.DRIZZLE -> DRIZZLE
            WeatherCondition.RAIN -> RAIN
            WeatherCondition.HEAVY_RAIN -> HEAVY_RAIN
            WeatherCondition.THUNDERSTORM -> THUNDERSTORM
            WeatherCondition.SLEET -> SLEET
            WeatherCondition.FLURRIES -> FLURRIES
            WeatherCondition.SNOW -> SNOW
            WeatherCondition.HEAVY_SNOW -> HEAVY_SNOW
        }
    }
}
