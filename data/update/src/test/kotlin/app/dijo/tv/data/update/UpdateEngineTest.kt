package app.dijo.tv.data.update

import app.dijo.tv.core.model.UpdateStatus
import app.dijo.tv.core.network.FetchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant

/** The engine's paths with a fake manifest server, downloader and installer, on real files. */
class UpdateEngineTest {
    @get:Rule val tmp = TemporaryFolder()

    private val now = Instant.parse("2026-12-07T20:00:00Z")
    private val fetcher = ScriptedFetcher()
    private val downloader = FakeDownloader()
    private val installer = RecordingInstaller()
    private lateinit var dir: File

    /** Installed: versionCode 2. A new engine on the same folder is what an app restart looks like. */
    private fun engine(installed: Long = 2): UpdateEngine {
        if (!::dir.isInitialized) dir = tmp.newFolder()
        return UpdateEngine(installed, { "https://example.com/update.json" }, fetcher, downloader, UpdateFiles(dir), installer, { now }, Dispatchers.Unconfined)
    }

    @Test fun `before the first check, up to date with no date`() {
        assertEquals(UpdateStatus.UpToDate(null), engine().status.value)
    }

    @Test fun `no release yet (404) is up to date, and the date is kept across restarts`() = runTest {
        assertTrue(engine().check())
        assertEquals(UpdateStatus.UpToDate(now), engine().status.value)
    }

    @Test fun `the same or an older version is up to date, and nothing downloads`() = runTest {
        fetcher.answer = manifest(versionCode = 2)
        val e = engine()
        assertTrue(e.check())
        assertEquals(UpdateStatus.UpToDate(now), e.status.value)
        assertEquals(0, downloader.calls)
    }

    @Test fun `a newer version downloads, is verified, and waits for Install across restarts`() = runTest {
        fetcher.answer = manifest()
        val e = engine()
        assertTrue(e.check())
        assertEquals(listOf(0.5f, 1f), downloader.progress)
        assertEquals(UpdateStatus.ReadyToInstall("1.1.0"), e.status.value)
        assertEquals(UpdateStatus.ReadyToInstall("1.1.0"), engine().status.value)
        assertTrue(installer.installed.isEmpty())
    }

    @Test fun `checking again while ready does not download again`() = runTest {
        fetcher.answer = manifest()
        val e = engine()
        e.check()
        e.check()
        assertEquals(1, downloader.calls)
        assertEquals(UpdateStatus.ReadyToInstall("1.1.0"), e.status.value)
    }

    @Test fun `a newer release while one is ready replaces it`() = runTest {
        fetcher.answer = manifest()
        val e = engine()
        e.check()
        downloader.bytes = "dijo-tv 1.2.0".toByteArray()
        fetcher.answer = manifest(versionCode = 4, versionName = "1.2.0", sha = sha256(downloader.bytes))
        e.check()
        assertEquals(UpdateStatus.ReadyToInstall("1.2.0"), e.status.value)
        assertEquals(2, downloader.calls)
    }

    @Test fun `a download that does not match its checksum is thrown away and retried later`() = runTest {
        fetcher.answer = manifest(sha = "0".repeat(64))
        val e = engine()
        assertFalse(e.check())
        assertEquals(UpdateStatus.UpToDate(now), e.status.value)
        assertFalse(File(dir, "dijo-tv.apk").exists())
        assertFalse(File(dir, "dijo-tv.apk.part").exists())
    }

    @Test fun `a failed download is retried by the next check`() = runTest {
        fetcher.answer = manifest()
        downloader.error = "timeout"
        val e = engine()
        assertFalse(e.check())
        downloader.error = null
        assertTrue(e.check())
        assertEquals(UpdateStatus.ReadyToInstall("1.1.0"), e.status.value)
    }

    @Test fun `network failures and bad manifests keep the status and ask for a retry`() = runTest {
        val e = engine()
        fetcher.answer = FetchResult.Failed("timeout")
        assertFalse(e.check())
        fetcher.answer = FetchResult.Ok("{}", null)
        assertFalse(e.check())
        assertEquals(UpdateStatus.UpToDate(null), e.status.value)
    }

    @Test fun `install hands over the verified APK`() = runTest {
        fetcher.answer = manifest()
        val e = engine()
        e.check()
        e.install()
        assertArrayEquals(ApkBytes, installer.installed.single())
    }

    @Test fun `an APK changed after verification is never installed`() = runTest {
        fetcher.answer = manifest()
        val e = engine()
        e.check()
        File(dir, "dijo-tv.apk").writeText("tampered")
        e.install()
        assertTrue(installer.installed.isEmpty())
        assertEquals(UpdateStatus.UpToDate(now), e.status.value)
    }

    @Test fun `after the update is installed, the old download is cleared`() = runTest {
        fetcher.answer = manifest()
        engine().check()
        val updated = engine(installed = 3)
        assertEquals(UpdateStatus.UpToDate(now), updated.status.value)
        assertFalse(File(dir, "dijo-tv.apk").exists())
    }
}
