package app.dijo.tv.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/** "Not connected · last online 3 hours ago" counts from the moment the connection dropped. */
class OfflineSinceTest {
    private val t1 = Instant.parse("2026-12-07T08:00:00Z")
    private val t2 = Instant.parse("2026-12-07T09:00:00Z")

    @Test fun `going down records the time, staying down keeps it`() {
        val dropped = offlineSinceAfter(previous = null, wasUp = true, isUp = false, now = t1)
        assertEquals(t1, dropped)
        assertEquals(t1, offlineSinceAfter(previous = dropped, wasUp = false, isUp = false, now = t2))
    }

    @Test fun `coming back clears it, and never having been up knows no time`() {
        assertNull(offlineSinceAfter(previous = t1, wasUp = false, isUp = true, now = t2))
        assertNull(offlineSinceAfter(previous = null, wasUp = false, isUp = false, now = t2))
    }
}
