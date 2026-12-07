package app.dijo.tv.core.network

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The HTTP seam, against a real local server. */
class OkHttpFetcherTest {
    private val server = MockWebServer().apply { start() }
    private val fetcher = OkHttpFetcher()
    private val url get() = server.url("/config.json").toString()

    @After fun stop() = server.shutdown()

    @Test fun `returns the body and its ETag`() = runBlocking {
        server.enqueue(MockResponse().setBody("{}").setHeader("ETag", "\"abc\""))
        assertEquals(FetchResult.Ok("{}", "\"abc\""), fetcher.get(url))
    }

    @Test fun `sends the ETag and understands 304`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(304))
        assertEquals(FetchResult.NotModified, fetcher.get(url, etag = "\"abc\""))
        assertEquals("\"abc\"", server.takeRequest().getHeader("If-None-Match"))
    }

    @Test fun `an error status is a failure, not an exception`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404))
        assertEquals(FetchResult.Failed("HTTP 404", 404), fetcher.get(url))
    }

    @Test fun `no server is a failure, not an exception`() = runBlocking {
        val gone = url
        server.shutdown()
        assertTrue(fetcher.get(gone) is FetchResult.Failed)
    }
}
