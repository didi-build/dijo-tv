package app.dijo.tv.data.weather

import app.dijo.tv.core.model.config.WeatherConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.Locale

/** The three current values the header needs, as Open-Meteo reports them. */
data class CurrentWeather(val code: Int, val isDay: Boolean, val temperature: Double)

/**
 * The Open-Meteo forecast API (no key). Only "current" is asked for: one small response every
 * refresh, nothing hourly or daily.
 */
object OpenMeteo {
    fun url(config: WeatherConfig): String =
        config.url +
            "?latitude=" + config.latitude.plain() +
            "&longitude=" + config.longitude.plain() +
            "&current=temperature_2m,weather_code,is_day" +
            "&temperature_unit=" + config.units.wire +
            "&timezone=auto"

    /** Null when the body is not a forecast with all three current values (say, an error page). */
    fun parse(body: String): CurrentWeather? = try {
        json.decodeFromString<Response>(body).current?.let { c ->
            val code = c.weatherCode ?: return null
            val isDay = c.isDay ?: return null
            val temperature = c.temperature ?: return null
            CurrentWeather(code, isDay == 1, temperature)
        }
    } catch (e: SerializationException) { // Also covers malformed JSON.
        null
    }

    private val json = Json { ignoreUnknownKeys = true }

    private fun Double.plain() = String.format(Locale.ROOT, "%.4f", this).trimEnd('0').trimEnd('.')

    @Serializable
    private data class Response(val current: Current? = null)

    @Serializable
    private data class Current(
        @SerialName("weather_code") val weatherCode: Int? = null,
        @SerialName("is_day") val isDay: Int? = null,
        @SerialName("temperature_2m") val temperature: Double? = null,
    )
}
