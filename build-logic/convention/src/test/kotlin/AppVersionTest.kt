import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AppVersionTest {
    @Test
    fun `tag with or without v parses`() {
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("v1.2.3"))
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("1.2.3"))
    }

    @Test
    fun `version code encodes each part`() {
        assertEquals(1_002_003, AppVersion.parse("1.2.3").code)
    }

    @Test
    fun `version codes always increase with the version`() {
        val ordered = listOf("0.9.999", "1.0.0", "1.0.1", "1.1.0", "2.0.0").map { AppVersion.parse(it).code }
        assertTrue(ordered.zipWithNext().all { (a, b) -> a < b })
    }

    @Test
    fun `malformed versions are rejected`() {
        listOf("1.2", "1.2.3.4", "1.2.x", "1000.0.0", "").forEach {
            assertFailsWith<IllegalArgumentException>(it) { AppVersion.parse(it) }
        }
    }
}
