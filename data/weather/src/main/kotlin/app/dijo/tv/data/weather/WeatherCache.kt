package app.dijo.tv.data.weather

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant

/**
 * One successful fetch, with where and when it was for. The location and units are kept so a reading
 * for an old location or the other unit is never shown after the config changes.
 */
data class WeatherReading(
    val current: CurrentWeather,
    val latitude: Double,
    val longitude: Double,
    val units: String,
    val fetchedAt: Instant,
)

interface WeatherCache {
    fun read(): WeatherReading?
    fun write(reading: WeatherReading)
}

/** One small JSON file in the app's private storage, replaced atomically. */
class FileWeatherCache(private val dir: File) : WeatherCache {
    private val file get() = File(dir, "weather.json")

    override fun read(): WeatherReading? {
        if (!file.exists()) return null
        return try {
            json.decodeFromString<Stored>(file.readText()).toReading()
        } catch (e: SerializationException) { // A file from another app version: start without weather.
            null
        }
    }

    override fun write(reading: WeatherReading) {
        dir.mkdirs()
        val tmp = File(dir, "weather.json.tmp")
        tmp.writeText(json.encodeToString(Stored.serializer(), Stored.from(reading)))
        check(tmp.renameTo(file)) { "Could not replace weather.json" }
    }

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Stored(
        val code: Int,
        val isDay: Boolean,
        val temperature: Double,
        val latitude: Double,
        val longitude: Double,
        val units: String,
        val fetchedAtEpochMs: Long,
    ) {
        fun toReading() = WeatherReading(
            CurrentWeather(code, isDay, temperature), latitude, longitude, units, Instant.ofEpochMilli(fetchedAtEpochMs),
        )

        companion object {
            fun from(r: WeatherReading) = Stored(
                r.current.code, r.current.isDay, r.current.temperature, r.latitude, r.longitude, r.units, r.fetchedAt.toEpochMilli(),
            )
        }
    }
}
