package app.dijo.tv.core.network

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The download seam, against a real local server. */
class OkHttpFileDownloaderTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = MockWebServer().apply { start() }
    private val downloader = OkHttpFileDownloader()
    private val url get() = server.url("/dijo-tv.apk").toString()

    @After fun stop() = server.shutdown()

    @Test fun `writes the file and reports progress up to 1`() = runBlocking {
        val bytes = ByteArray(300_000) { (it % 251).toByte() }
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)))
        val file = tmp.root.resolve("updates/a.apk")
        val progress = mutableListOf<Float>()
        assertNull(downloader.download(url, file) { progress += it })
        assertArrayEquals(bytes, file.readBytes())
        assertEquals(1f, progress.last())
        assertEquals(progress.sorted(), progress)
    }

    @Test fun `an error status is a reason, and no file is left`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500))
        val file = tmp.root.resolve("a.apk")
        assertEquals("HTTP 500", downloader.download(url, file))
        assertFalse(file.exists())
    }

    @Test fun `no server is a reason, not an exception`() = runBlocking {
        val gone = url
        server.shutdown()
        assertNotNull(downloader.download(gone, tmp.root.resolve("a.apk")))
    }
}
