package app.dijo.tv.data.weather

import app.dijo.tv.core.network.FetchResult
import app.dijo.tv.core.network.OkHttpFetcher
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Duration
import java.time.Instant

/** Cache first, last known good, and when the next fetch is due. */
class WeatherRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private var now = Instant.parse("2026-12-07T12:00:00Z")

    @Test fun `the cached reading is there before any fetch`() {
        val cached = reading(now.minusSeconds(600))
        assertEquals(cached, WeatherRepository(MemoryCache(cached), ScriptedFetcher()) { now }.state.value.reading)
    }

    @Test fun `a good answer is shown and cached`() = runTest {
        val cache = MemoryCache()
        val repo = WeatherRepository(cache, ScriptedFetcher()) { now }
        assertTrue(repo.refresh(HighPark))
        assertEquals(reading(now), repo.state.value.reading)
        assertEquals(reading(now), cache.saved)
    }

    @Test fun `a failure or a bad answer keeps the last reading and says why`() = runTest {
        val old = reading(now.minusSeconds(3600))
        val fetcher = ScriptedFetcher(FetchResult.Failed("timeout"))
        val repo = WeatherRepository(MemoryCache(old), fetcher) { now }
        assertFalse(repo.refresh(HighPark))
        assertEquals(old, repo.state.value.reading)
        assertEquals("Could not reach Open-Meteo (timeout)", repo.state.value.lastError)

        fetcher.answer = FetchResult.Ok("""{"error":true}""", null)
        assertFalse(repo.refresh(HighPark))
        assertEquals(old, repo.state.value.reading)

        fetcher.answer = FetchResult.Ok(forecastBody(), null)
        assertTrue(repo.refresh(HighPark))
        assertNull(repo.state.value.lastError)
    }

    @Test fun `the next fetch is due one refresh interval after the last reading for this place`() {
        val repo = WeatherRepository(MemoryCache(reading(now.minus(Duration.ofMinutes(10)))), ScriptedFetcher()) { now }
        assertEquals(Duration.ofMinutes(20), repo.dueIn(HighPark))
        assertEquals(Duration.ZERO, repo.dueIn(HighPark.copy(longitude = -79.0)))
        now += Duration.ofHours(5)
        assertEquals(Duration.ZERO, repo.dueIn(HighPark))
    }

    /** The real HTTP client against a local server: the request reaches Open-Meteo's path with our query. */
    @Test fun `fetches over HTTP and survives a restart through the file cache`() = runTest {
        val server = MockWebServer().apply { enqueue(MockResponse().setBody(forecastBody(code = 3, temperature = 1.6))); start() }
        val config = HighPark.copy(url = server.url("/v1/forecast").toString())
        val dir = tmp.newFolder("weather")
        assertTrue(WeatherRepository(FileWeatherCache(dir), OkHttpFetcher()) { now }.refresh(config))
        val request = server.takeRequest()
        assertEquals("/v1/forecast", request.requestUrl?.encodedPath)
        assertEquals("43.66", request.requestUrl?.queryParameter("latitude"))
        server.shutdown()

        val afterRestart = WeatherRepository(FileWeatherCache(dir), ScriptedFetcher()) { now }.state.value.reading
        assertEquals(3, afterRestart?.current?.code)
        assertEquals(now, afterRestart?.fetchedAt)
    }

    @Test fun `a cache file it cannot read means no weather, not a crash`() {
        val dir = tmp.newFolder("broken").apply { resolve("weather.json").writeText("{ not json") }
        assertNull(FileWeatherCache(dir).read())
    }
}
