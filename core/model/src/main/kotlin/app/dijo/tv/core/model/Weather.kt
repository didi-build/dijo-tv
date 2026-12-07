package app.dijo.tv.core.model

/**
 * The 15 looks the clock's weather effect can take (canvas board "Weather effects").
 * Rain, snow, fog and storms look the same by day and night; sky conditions have a night version.
 */
enum class WeatherCondition {
    CLEAR_DAY,
    CLEAR_NIGHT,
    PARTLY_CLOUDY_DAY,
    PARTLY_CLOUDY_NIGHT,
    CLOUDY,
    CLOUDY_NIGHT,
    FOG,
    DRIZZLE,
    RAIN,
    HEAVY_RAIN,
    SLEET,
    FLURRIES,
    SNOW,
    HEAVY_SNOW,
    THUNDERSTORM,
}

/** Current weather as the header shows it: "-3° Light snow". [temperature] is in the configured units. */
data class WeatherNow(
    val condition: WeatherCondition,
    val temperature: Int,
    val label: String,
)

/** What the header shows for one weather code: the effect and the words. */
data class WeatherLook(val condition: WeatherCondition, val label: String)

/**
 * Open-Meteo (WMO) weather codes to looks. v1 decides from the code and day or night only; combined
 * factors such as wind are a later idea (CONTEXT.md backlog).
 */
object WeatherCodes {
    /** Null for a code Open-Meteo does not document: the header then shows no weather rather than a guess. */
    fun lookOf(code: Int, isDay: Boolean): WeatherLook? {
        fun sky(day: WeatherCondition, night: WeatherCondition) = if (isDay) day else night
        val (condition, label) = when (code) {
            0 -> sky(WeatherCondition.CLEAR_DAY, WeatherCondition.CLEAR_NIGHT) to (if (isDay) "Sunny" else "Clear")
            1 -> sky(WeatherCondition.CLEAR_DAY, WeatherCondition.CLEAR_NIGHT) to (if (isDay) "Mainly sunny" else "Mainly clear")
            2 -> sky(WeatherCondition.PARTLY_CLOUDY_DAY, WeatherCondition.PARTLY_CLOUDY_NIGHT) to "Partly cloudy"
            3 -> sky(WeatherCondition.CLOUDY, WeatherCondition.CLOUDY_NIGHT) to "Cloudy"
            45 -> WeatherCondition.FOG to "Fog"
            48 -> WeatherCondition.FOG to "Freezing fog"
            51 -> WeatherCondition.DRIZZLE to "Light drizzle"
            53 -> WeatherCondition.DRIZZLE to "Drizzle"
            55 -> WeatherCondition.DRIZZLE to "Heavy drizzle"
            56, 57 -> WeatherCondition.SLEET to "Freezing drizzle"
            61 -> WeatherCondition.RAIN to "Light rain"
            63 -> WeatherCondition.RAIN to "Rain"
            65 -> WeatherCondition.HEAVY_RAIN to "Heavy rain"
            66, 67 -> WeatherCondition.SLEET to "Freezing rain"
            71 -> WeatherCondition.FLURRIES to "Light snow"
            73 -> WeatherCondition.SNOW to "Snow"
            75 -> WeatherCondition.HEAVY_SNOW to "Heavy snow"
            77 -> WeatherCondition.FLURRIES to "Snow grains"
            80 -> WeatherCondition.RAIN to "Light showers"
            81 -> WeatherCondition.RAIN to "Showers"
            82 -> WeatherCondition.HEAVY_RAIN to "Heavy showers"
            85 -> WeatherCondition.FLURRIES to "Snow showers"
            86 -> WeatherCondition.HEAVY_SNOW to "Heavy snow showers"
            95 -> WeatherCondition.THUNDERSTORM to "Thunderstorm"
            96, 99 -> WeatherCondition.THUNDERSTORM to "Thunderstorm, hail"
            else -> return null
        }
        return WeatherLook(condition, label)
    }
}
