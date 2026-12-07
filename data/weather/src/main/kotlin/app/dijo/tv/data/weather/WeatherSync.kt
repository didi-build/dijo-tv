package app.dijo.tv.data.weather

import app.dijo.tv.core.model.config.WeatherConfig
import app.dijo.tv.core.network.Backoff
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.random.Random

/**
 * When the weather is fetched, for as long as [run] is collected (the app runs it while Home is on screen):
 * - when the last reading for this location is older than the refresh interval (at once if there is none);
 * - then every refresh interval (30 minutes in Kojo's config);
 * - after a failure, sooner, with backoff (30 s, 1, 2, 5, 15 min, then 30 min);
 * - never while offline; a new location in the config fetches at once.
 */
class WeatherSync(
    private val repository: WeatherRepository,
    private val config: Flow<WeatherConfig>,
    private val networkUp: Flow<Boolean>,
    private val random: Random = Random.Default,
) {
    suspend fun run() {
        combine(networkUp.distinctUntilChanged(), config.distinctUntilChanged(), ::Pair).collectLatest { (up, config) ->
            if (!up) return@collectLatest // Offline: paused until the network returns.
            var failures = 0
            var wait = repository.dueIn(config)
            while (true) {
                delay(wait.toMillis())
                val ok = repository.refresh(config)
                failures = if (ok) 0 else failures + 1
                wait = if (ok) config.refresh else Backoff.delayAfter(failures, random)
            }
        }
    }
}
