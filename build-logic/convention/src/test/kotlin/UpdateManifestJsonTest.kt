import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class UpdateManifestJsonTest {
    private val sha = "ab".repeat(32)
    private val url = "https://github.com/didi-build/dijo-tv/releases/download/v1.2.3/dijo-tv-1.2.3.apk"

    @Test fun `writes the fields the app reads, with the version code the APK carries`() {
        assertEquals(
            """
            {
              "versionCode": 1002003,
              "versionName": "1.2.3",
              "apkUrl": "$url",
              "sha256": "$sha"
            }

            """.trimIndent(),
            UpdateManifestJson.render(AppVersion.parse("1.2.3"), url, sha),
        )
    }

    @Test fun `refuses what the app would refuse`() {
        assertFailsWith<IllegalArgumentException> { UpdateManifestJson.render(AppVersion.parse("1.0.0"), "http://x/a.apk", sha) }
        assertFailsWith<IllegalArgumentException> { UpdateManifestJson.render(AppVersion.parse("1.0.0"), url, sha.uppercase()) }
    }

    @Test fun `sha256 of a file`() {
        val f = File.createTempFile("apk", ".apk").apply { writeText("abc"); deleteOnExit() }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", UpdateManifestJson.sha256(f))
    }
}
