package app.dijo.tv.data.weather

import app.dijo.tv.core.model.config.WeatherConfig
import app.dijo.tv.core.network.FetchResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

/** The fetch schedule on virtual time: on start, every 30 minutes, offline, failures, a new location. */
@OptIn(ExperimentalCoroutinesApi::class)
class WeatherSyncTest {
    private val minute = 60_000L

    private val noJitter = object : Random() {
        override fun nextBits(bitCount: Int) = 0
        override fun nextDouble(from: Double, until: Double) = 0.0
    }

    private class Setup(
        val fetcher: ScriptedFetcher,
        val network: MutableStateFlow<Boolean>,
        val config: MutableStateFlow<WeatherConfig>,
        val sync: WeatherSync,
    )

    private fun TestScope.setup(networkUp: Boolean = true, cachedMinutesAgo: Long? = null): Setup {
        val fetcher = ScriptedFetcher()
        val clock = { Instant.ofEpochMilli(testScheduler.currentTime) }
        val cached = cachedMinutesAgo?.let { reading(Instant.ofEpochMilli(testScheduler.currentTime - it * minute)) }
        val repo = WeatherRepository(MemoryCache(cached), fetcher, clock)
        val network = MutableStateFlow(networkUp)
        val config = MutableStateFlow(HighPark)
        return Setup(fetcher, network, config, WeatherSync(repo, config, network, noJitter))
    }

    @Test fun `with nothing cached, fetches at once, then every 30 minutes`() = runTest {
        val s = setup()
        val job = launch { s.sync.run() }
        runCurrent()
        assertEquals(1, s.fetcher.calls)
        advanceTimeBy(29 * minute); runCurrent()
        assertEquals(1, s.fetcher.calls)
        advanceTimeBy(1 * minute); runCurrent()
        assertEquals(2, s.fetcher.calls)
        job.cancel()
    }

    @Test fun `a reading from 10 minutes ago waits the remaining 20`() = runTest {
        val s = setup(cachedMinutesAgo = 10)
        val job = launch { s.sync.run() }
        advanceTimeBy(19 * minute); runCurrent()
        assertEquals(0, s.fetcher.calls)
        advanceTimeBy(1 * minute); runCurrent()
        assertEquals(1, s.fetcher.calls)
        job.cancel()
    }

    @Test fun `nothing is fetched while offline, and the network coming back fetches if due`() = runTest {
        val s = setup(networkUp = false)
        val job = launch { s.sync.run() }
        advanceTimeBy(120 * minute); runCurrent()
        assertEquals(0, s.fetcher.calls)
        s.network.value = true
        runCurrent()
        assertEquals(1, s.fetcher.calls)
        job.cancel()
    }

    @Test fun `failures retry with backoff, then the normal schedule resumes`() = runTest {
        val s = setup()
        s.fetcher.answer = FetchResult.Failed("timeout")
        val job = launch { s.sync.run() }
        runCurrent() // try 1 fails
        advanceTimeBy(30_000); runCurrent() // +30 s: try 2 fails
        advanceTimeBy(1 * minute); runCurrent() // +1 min: try 3 fails
        assertEquals(3, s.fetcher.calls)
        s.fetcher.answer = FetchResult.Ok(forecastBody(), null)
        advanceTimeBy(2 * minute); runCurrent() // +2 min: try 4 succeeds
        assertEquals(4, s.fetcher.calls)
        advanceTimeBy(29 * minute); runCurrent()
        assertEquals(4, s.fetcher.calls)
        advanceTimeBy(1 * minute); runCurrent()
        assertEquals(5, s.fetcher.calls)
        job.cancel()
    }

    @Test fun `a network blip shortly after a fetch does not refetch`() = runTest {
        val s = setup()
        val job = launch { s.sync.run() }
        runCurrent()
        s.network.value = false; runCurrent()
        advanceTimeBy(2 * minute)
        s.network.value = true; runCurrent()
        assertEquals(1, s.fetcher.calls)
        job.cancel()
    }

    @Test fun `a new location in the config fetches at once`() = runTest {
        val s = setup(cachedMinutesAgo = 5)
        val job = launch { s.sync.run() }
        runCurrent()
        assertEquals(0, s.fetcher.calls)
        s.config.value = HighPark.copy(latitude = 43.7)
        runCurrent()
        assertEquals(1, s.fetcher.calls)
        assert(s.fetcher.lastUrl!!.contains("latitude=43.7&"))
        job.cancel()
    }
}
