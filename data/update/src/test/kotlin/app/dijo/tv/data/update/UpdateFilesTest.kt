package app.dijo.tv.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Duration
import java.time.Instant

class UpdateFilesTest {
    @get:Rule val tmp = TemporaryFolder()

    private val now = Instant.parse("2026-12-07T20:00:00Z")

    @Test fun `the record survives a restart`() {
        val dir = tmp.newFolder()
        val record = UpdateRecord(now, ReadyApk(3, "1.1.0", "ab".repeat(32)))
        UpdateFiles(dir).write(record)
        assertEquals(record, UpdateFiles(dir).read())
    }

    @Test fun `nothing stored, or an unreadable file, reads as never checked`() {
        val dir = tmp.newFolder()
        assertEquals(UpdateRecord(null, null), UpdateFiles(dir).read())
        File(dir, "state.json").writeText("{broken")
        assertEquals(UpdateRecord(null, null), UpdateFiles(dir).read())
    }

    @Test fun `the installing mark counts once, and only when recent`() {
        val files = UpdateFiles(tmp.newFolder())
        files.markInstalling(now)
        assertTrue(files.takeInstalling(now + Duration.ofMinutes(2)))
        assertFalse(files.takeInstalling(now + Duration.ofMinutes(2)))
        files.markInstalling(now)
        assertFalse(files.takeInstalling(now + Duration.ofHours(3)))
    }

    @Test fun `sha256 of a file`() {
        val f = tmp.newFile().apply { writeText("abc") }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", f.sha256Hex())
    }
}
