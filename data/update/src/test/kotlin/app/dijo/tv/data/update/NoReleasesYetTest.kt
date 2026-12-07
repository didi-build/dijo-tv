package app.dijo.tv.data.update

import app.dijo.tv.core.model.UpdateStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/** The stand-in until M5 never claims an update exists; a check only records when it ran. */
class NoReleasesYetTest {
    @Test fun `starts unchecked, and a check records its time`() = runTest {
        val at = Instant.parse("2026-12-07T11:02:00Z")
        val updates = NoReleasesYet { at }
        assertEquals(UpdateStatus.UpToDate(null), updates.status.value)
        updates.checkNow()
        assertEquals(UpdateStatus.UpToDate(at), updates.status.value)
    }
}
