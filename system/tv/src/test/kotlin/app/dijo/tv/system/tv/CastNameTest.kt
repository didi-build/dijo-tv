package app.dijo.tv.system.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CastNameTest {
    @Test fun `the device name is the Cast name, trimmed`() {
        assertEquals("Living Room TV", castName("  Living Room TV "))
    }

    @Test fun `unset or blank shows nothing`() {
        assertNull(castName(null))
        assertNull(castName("   "))
    }
}
