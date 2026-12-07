package app.dijo.tv.data.update

import app.dijo.tv.core.network.Backoff
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Duration
import java.time.Instant
import kotlin.random.Random

/**
 * When updates are checked, for as long as [run] is collected (the app runs it for the whole process,
 * so a download carries on while Kojo watches something):
 * - when the last successful check is older than the interval (at once if there was none);
 * - then every interval (12 h in Kojo's config);
 * - after a failure, sooner, with backoff (30 s, 1, 2, 5, 15 min, then 30 min);
 * - never while offline.
 */
class UpdateSync(
    private val checker: UpdateChecker,
    private val interval: Flow<Duration>,
    private val networkUp: Flow<Boolean>,
    private val clock: () -> Instant = Instant::now,
    private val random: Random = Random.Default,
) {
    suspend fun run() {
        combine(networkUp.distinctUntilChanged(), interval.distinctUntilChanged(), ::Pair).collectLatest { (up, every) ->
            if (!up) return@collectLatest // Offline: paused until the network returns.
            var failures = 0
            var wait = dueIn(every)
            while (true) {
                delay(wait.toMillis())
                val ok = checker.check()
                failures = if (ok) 0 else failures + 1
                wait = if (ok) every else Backoff.delayAfter(failures, random)
            }
        }
    }

    private fun dueIn(every: Duration): Duration {
        val last = checker.lastChecked ?: return Duration.ZERO
        val left = every - Duration.between(last, clock())
        return if (left.isNegative) Duration.ZERO else left
    }
}
