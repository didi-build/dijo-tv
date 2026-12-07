package app.dijo.tv.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateManifestTest {
    private val sha = "a".repeat(64)

    private fun json(
        versionCode: String = "3",
        versionName: String = "\"1.1.0\"",
        apkUrl: String = "\"https://github.com/didi-build/dijo-tv/releases/download/v1.1.0/dijo-tv-1.1.0.apk\"",
        sha256: String = "\"$sha\"",
    ) = """{"versionCode": $versionCode, "versionName": $versionName, "apkUrl": $apkUrl, "sha256": $sha256, "notes": "Snow!", "extra": 1}"""

    @Test fun `reads the manifest CI writes, ignoring fields it does not know`() {
        val m = UpdateManifest.parse(json())!!
        assertEquals(3L, m.versionCode)
        assertEquals("1.1.0", m.versionName)
        assertEquals(sha, m.sha256)
        assertEquals("Snow!", m.notes)
    }

    @Test fun `upper-case checksums are accepted and stored lower-case`() {
        assertEquals(sha, UpdateManifest.parse(json(sha256 = "\"${sha.uppercase()}\""))!!.sha256)
    }

    @Test fun `files the app cannot trust are refused`() {
        assertNull(UpdateManifest.parse("not json"))
        assertNull(UpdateManifest.parse("""{"versionCode": 3}"""))
        assertNull(UpdateManifest.parse(json(versionCode = "0")))
        assertNull(UpdateManifest.parse(json(versionName = "\" \"")))
        assertNull(UpdateManifest.parse(json(apkUrl = "\"http://example.com/a.apk\"")))
        assertNull(UpdateManifest.parse(json(sha256 = "\"abc\"")))
        assertNull(UpdateManifest.parse(json(sha256 = "\"${"g".repeat(64)}\"")))
    }
}
