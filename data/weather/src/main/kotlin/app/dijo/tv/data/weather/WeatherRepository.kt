package app.dijo.tv.data.weather

import app.dijo.tv.core.model.config.WeatherConfig
import app.dijo.tv.core.network.FetchResult
import app.dijo.tv.core.network.HttpFetcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant

/** The last good reading, plus the last problem for Settings › Network. */
data class WeatherState(val reading: WeatherReading? = null, val lastError: String? = null)

/**
 * Cache first, then Open-Meteo (ARCHITECTURE.md 7.3). The cached reading is ready on construction, so
 * Home never waits on the network; a failed fetch keeps it ("last known good") and records why.
 */
class WeatherRepository(
    private val cache: WeatherCache,
    private val fetcher: HttpFetcher,
    private val clock: () -> Instant = Instant::now,
) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow(WeatherState(cache.read()))
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    /** Fetches now. True when a new reading was stored. */
    suspend fun refresh(config: WeatherConfig): Boolean = mutex.withLock {
        val error = when (val fetched = fetcher.get(OpenMeteo.url(config))) {
            is FetchResult.Failed -> "Could not reach Open-Meteo (${fetched.reason})"
            is FetchResult.NotModified -> "Open-Meteo answered 304 to a request without an ETag"
            is FetchResult.Ok -> {
                val current = OpenMeteo.parse(fetched.body)
                if (current == null) {
                    "Open-Meteo sent something that is not a forecast"
                } else {
                    val reading = WeatherReading(current, config.latitude, config.longitude, config.units.wire, clock())
                    cache.write(reading)
                    _state.value = WeatherState(reading)
                    return@withLock true
                }
            }
        }
        _state.update { it.copy(lastError = error) }
        false
    }

    /** How long until the next fetch is due: now if there is no reading for this location and unit yet. */
    fun dueIn(config: WeatherConfig): Duration {
        val reading = _state.value.reading?.takeIf { it.matches(config) } ?: return Duration.ZERO
        val age = Duration.between(reading.fetchedAt, clock())
        return (config.refresh - age).coerceIn(Duration.ZERO, config.refresh)
    }
}

/** The configured refresh interval. */
val WeatherConfig.refresh: Duration get() = Duration.ofMinutes(refreshMinutes.toLong())

internal fun WeatherReading.matches(config: WeatherConfig) =
    latitude == config.latitude && longitude == config.longitude && units == config.units.wire

private fun Duration.coerceIn(min: Duration, max: Duration): Duration = maxOf(min, minOf(max, this))
