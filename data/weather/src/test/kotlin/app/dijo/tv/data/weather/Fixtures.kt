package app.dijo.tv.data.weather

import app.dijo.tv.core.model.config.TemperatureUnits
import app.dijo.tv.core.model.config.WeatherConfig
import app.dijo.tv.core.network.FetchResult
import app.dijo.tv.core.network.HttpFetcher
import java.time.Instant

internal val HighPark = WeatherConfig(
    url = "https://api.open-meteo.com/v1/forecast",
    latitude = 43.66,
    longitude = -79.46,
    label = "High Park",
    units = TemperatureUnits.CELSIUS,
    refreshMinutes = 30,
)

/** A real Open-Meteo answer for "current" (trimmed of the units block). */
internal fun forecastBody(code: Int = 71, isDay: Int = 1, temperature: Double = -3.2) = """
    {"latitude":43.65,"longitude":-79.45,"timezone":"America/Toronto","elevation":98.0,
     "current":{"time":"2026-12-07T12:15","interval":900,"temperature_2m":$temperature,"weather_code":$code,"is_day":$isDay}}
""".trimIndent()

internal fun reading(at: Instant, code: Int = 71, config: WeatherConfig = HighPark, temperature: Double = -3.2) =
    WeatherReading(CurrentWeather(code, isDay = true, temperature), config.latitude, config.longitude, config.units.wire, at)

/** Answers from a script; counts calls and remembers the last URL. */
internal class ScriptedFetcher(var answer: FetchResult = FetchResult.Ok(forecastBody(), null)) : HttpFetcher {
    var calls = 0
    var lastUrl: String? = null
    override suspend fun get(url: String, etag: String?): FetchResult = answer.also { calls++; lastUrl = url }
}

internal class MemoryCache(var saved: WeatherReading? = null) : WeatherCache {
    override fun read() = saved
    override fun write(reading: WeatherReading) { saved = reading }
}
