package app.dijo.tv.data.config

import app.dijo.tv.core.model.config.ConfigParser
import app.dijo.tv.core.network.OkHttpFetcher
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Duration
import java.time.Instant

/**
 * Cache-first startup, ETag and last-known-good, against a local HTTP server and real cache files
 * (the integration seam named in ARCHITECTURE.md section 12).
 */
class ConfigRepositoryTest {
    @get:Rule val folder = TemporaryFolder()
    private val server = MockWebServer().apply { start() }
    private val dir by lazy { folder.newFolder() }
    private var now = Instant.parse("2026-12-07T18:00:00Z")

    private val builtIn = File(checkNotNull(System.getProperty("dijo.configFile"))).readText()
    private fun edited(version: String) = builtIn.replace(Regex("\"configVersion\": \"[^\"]*\""), "\"configVersion\": \"$version\"")

    private fun repo() = ConfigRepository(builtIn, FileConfigCache(dir), OkHttpFetcher(), server.url("/config.json").toString()) { now }

    @After fun stop() = server.shutdown()

    @Test fun `first start with no cache uses the built-in config`() {
        val state = repo().state.value
        assertEquals(ConfigOrigin.BUILT_IN, state.origin)
        assertEquals((ConfigParser.parse(builtIn) as app.dijo.tv.core.model.config.ConfigResult.Valid).config, state.config)
    }

    @Test fun `a valid fetch is used, cached, and loaded first on the next start`() = runBlocking {
        server.enqueue(MockResponse().setBody(edited("from-github")).setHeader("ETag", "\"v2\""))
        val first = repo()
        assertEquals(RefreshResult.Updated, first.refresh())
        assertEquals("from-github", first.state.value.config.configVersion)
        assertEquals(ConfigOrigin.GITHUB, first.state.value.origin)

        val restarted = repo()
        assertEquals("from-github", restarted.state.value.config.configVersion)
        assertEquals(ConfigOrigin.CACHE, restarted.state.value.origin)
    }

    @Test fun `the cached ETag is sent, and 304 keeps the config and counts as success`() = runBlocking {
        server.enqueue(MockResponse().setBody(edited("v2")).setHeader("ETag", "\"v2\""))
        repo().refresh()
        server.takeRequest()

        server.enqueue(MockResponse().setResponseCode(304))
        val restarted = repo()
        assertEquals(RefreshResult.Updated, restarted.refresh())
        assertEquals("\"v2\"", server.takeRequest().getHeader("If-None-Match"))
        assertEquals("v2", restarted.state.value.config.configVersion)
        assertEquals(now, restarted.state.value.lastSuccess)
    }

    @Test fun `an invalid config on GitHub keeps the last good one and says why`() = runBlocking {
        server.enqueue(MockResponse().setBody(edited("good")))
        val repo = repo()
        repo.refresh()
        server.enqueue(MockResponse().setBody(builtIn.replace("\"hdmiPort\": 3", "\"hdmiPort\": 42")))
        assertTrue(repo.refresh() is RefreshResult.Rejected)
        assertEquals(true, repo.state.value.githubReachable) // GitHub answered; the file was the problem
        assertNotNull(repo.state.value.lastError)
        assertEquals("good", repo.state.value.config.configVersion)
        assertEquals("good", repo().state.value.config.configVersion) // the cache was not overwritten
    }

    @Test fun `a network failure keeps the config and records the error`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500))
        val repo = repo()
        assertEquals(RefreshResult.Unreachable("HTTP 500"), repo.refresh())
        assertEquals(ConfigOrigin.BUILT_IN, repo.state.value.origin)
        assertEquals("Could not reach GitHub (HTTP 500)", repo.state.value.lastError)
        assertEquals(false, repo.state.value.githubReachable)
    }

    @Test fun `a broken cache file falls back to the built-in config`() {
        FileConfigCache(dir).write(CachedConfig("{ not json", "\"x\""))
        assertEquals(ConfigOrigin.BUILT_IN, repo().state.value.origin)
    }

    @Test fun `refreshIfOlderThan skips a fetch while the last success is recent`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(304))
        val repo = repo()
        repo.refresh()
        now = now.plus(Duration.ofMinutes(4))
        repo.refreshIfOlderThan(Duration.ofMinutes(5))
        assertEquals(1, server.requestCount)
        now = now.plus(Duration.ofMinutes(2))
        server.enqueue(MockResponse().setResponseCode(304))
        repo.refreshIfOlderThan(Duration.ofMinutes(5))
        assertEquals(2, server.requestCount)
    }
}
