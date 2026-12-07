package app.dijo.tv.data.config

import app.dijo.tv.core.network.FetchResult
import app.dijo.tv.core.network.HttpFetcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.time.Instant
import kotlin.random.Random

/** The fetch schedule, on virtual time: what is fetched when, online, offline and while GitHub fails. */
@OptIn(ExperimentalCoroutinesApi::class)
class ConfigSyncTest {
    private val builtIn = File(checkNotNull(System.getProperty("dijo.configFile"))).readText()

    /** Answers from a script; counts calls. */
    private class ScriptedFetcher(var answer: FetchResult = FetchResult.NotModified) : HttpFetcher {
        var calls = 0
        override suspend fun get(url: String, etag: String?): FetchResult = answer.also { calls++ }
    }

    private class MemoryCache : ConfigCache {
        var saved: CachedConfig? = null
        override fun read() = saved
        override fun write(config: CachedConfig) { saved = config }
    }

    private val noJitter = object : Random() {
        override fun nextBits(bitCount: Int) = 0
        override fun nextDouble(from: Double, until: Double) = 0.0
    }

    private fun TestScope.setup(networkUp: Boolean = true): Triple<ScriptedFetcher, MutableStateFlow<Boolean>, ConfigSync> {
        val fetcher = ScriptedFetcher()
        // Virtual time drives the repository's clock too, so "5 minutes ago" means virtual minutes.
        val repo = ConfigRepository(builtIn, MemoryCache(), fetcher, "https://example.invalid/config.json") {
            Instant.ofEpochMilli(testScheduler.currentTime)
        }
        val network = MutableStateFlow(networkUp)
        return Triple(fetcher, network, ConfigSync(repo, network, noJitter))
    }

    private val minute = 60_000L

    @Test fun `fetches on start, then every 30 minutes`() = runTest {
        val (fetcher, _, sync) = setup()
        val job = launch { sync.run() }
        runCurrent()
        assertEquals(1, fetcher.calls)
        advanceTimeBy(29 * minute); runCurrent()
        assertEquals(1, fetcher.calls)
        advanceTimeBy(1 * minute); runCurrent()
        assertEquals(2, fetcher.calls)
        job.cancel()
    }

    @Test fun `nothing is fetched while offline, and the network coming back fetches at once`() = runTest {
        val (fetcher, network, sync) = setup(networkUp = false)
        val job = launch { sync.run() }
        advanceTimeBy(120 * minute); runCurrent()
        assertEquals(0, fetcher.calls)
        network.value = true
        runCurrent()
        assertEquals(1, fetcher.calls)
        job.cancel()
    }

    @Test fun `GitHub failing retries with backoff, then returns to the normal schedule`() = runTest {
        val (fetcher, _, sync) = setup()
        fetcher.answer = FetchResult.Failed("timeout")
        val job = launch { sync.run() }
        runCurrent() // try 1 fails
        advanceTimeBy(30_000); runCurrent() // +30 s: try 2 fails
        advanceTimeBy(1 * minute); runCurrent() // +1 min: try 3 fails
        assertEquals(3, fetcher.calls)
        fetcher.answer = FetchResult.NotModified
        advanceTimeBy(2 * minute); runCurrent() // +2 min: try 4 succeeds
        assertEquals(4, fetcher.calls)
        advanceTimeBy(29 * minute); runCurrent()
        assertEquals(4, fetcher.calls) // back on the 30-minute schedule
        advanceTimeBy(1 * minute); runCurrent()
        assertEquals(5, fetcher.calls)
        job.cancel()
    }

    @Test fun `a network blip shortly after a success does not refetch`() = runTest {
        val (fetcher, network, sync) = setup()
        val job = launch { sync.run() }
        runCurrent()
        network.value = false; runCurrent()
        advanceTimeBy(2 * minute)
        network.value = true; runCurrent()
        assertEquals(1, fetcher.calls)
        job.cancel()
    }
}
