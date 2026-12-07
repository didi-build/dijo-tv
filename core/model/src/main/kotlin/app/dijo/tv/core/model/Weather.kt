package app.dijo.tv.core.model

/** The weather kinds the clock can show an effect for. */
enum class WeatherCondition { SUNNY, CLOUDY, RAIN, SNOW }

/** Current weather as the header shows it: "-3° Light snow". */
data class WeatherNow(
    val condition: WeatherCondition,
    val temperatureC: Int,
    val label: String,
)
