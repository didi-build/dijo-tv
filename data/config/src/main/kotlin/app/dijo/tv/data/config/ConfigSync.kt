package app.dijo.tv.data.config

import app.dijo.tv.core.network.Backoff
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Duration
import kotlin.random.Random

/**
 * When the config is fetched (ARCHITECTURE.md 8.1 and 9.2), for as long as [run] is collected
 * (the app runs it while Home is on screen):
 * - on start, and whenever the network comes back, unless GitHub answered in the last 5 minutes;
 * - then every 30 minutes;
 * - after a failure to reach GitHub, sooner, with backoff (30 s, 1, 2, 5, 15 min, then 30 min);
 * - never while offline.
 */
class ConfigSync(
    private val repository: ConfigRepository,
    private val networkUp: Flow<Boolean>,
    private val random: Random = Random.Default,
) {
    suspend fun run() {
        networkUp.distinctUntilChanged().collectLatest { up ->
            if (!up) return@collectLatest // Offline: paused until the network returns.
            var failures = 0
            var result: RefreshResult? = repository.refreshIfOlderThan(STALE_AFTER)
            while (true) {
                failures = if (result is RefreshResult.Unreachable) failures + 1 else 0
                delay((if (failures == 0) EVERY else Backoff.delayAfter(failures, random)).toMillis())
                result = repository.refresh()
            }
        }
    }

    companion object {
        val STALE_AFTER: Duration = Duration.ofMinutes(5)
        val EVERY: Duration = Duration.ofMinutes(30)
    }
}
