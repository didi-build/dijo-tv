package app.dijo.tv.system.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TvPreviewsTest {
    private val netflix = "com.netflix.ninja"
    private val youtube = "com.google.android.youtube.tv"

    @Test fun `previews and Continue watching are counted per app, in the order asked`() {
        val rows = listOf(
            PreviewRow(netflix, "https://img/1.jpg", "https://clip/1.mp4", watchNext = false),
            PreviewRow(netflix, "https://img/2.jpg", null, watchNext = false),
            PreviewRow(netflix, null, null, watchNext = true),
            PreviewRow("com.other.app", "https://x", null, watchNext = false),
        )
        val shared = countShared(rows, listOf(youtube, netflix)) { error("web pictures are never opened") }

        assertEquals(listOf(youtube, netflix), shared.keys.toList())
        assertEquals(Shared(previews = 2, watchNext = 1, withPicture = 2, withVideo = 1, picture = PictureAccess.WEB), shared[netflix])
        assertTrue(shared.getValue(youtube).isEmpty)
        assertEquals(PictureAccess.NONE, shared.getValue(youtube).picture)
    }

    @Test fun `only the first in-app picture is tried, and its result decides`() {
        val tried = mutableListOf<String>()
        val rows = listOf(
            PreviewRow(netflix, "content://netflix/poster/1", null, watchNext = false),
            PreviewRow(netflix, "content://netflix/poster/2", null, watchNext = false),
        )
        val opens = countShared(rows, listOf(netflix)) { tried += it; true }
        val blocked = countShared(rows, listOf(netflix)) { false }

        assertEquals(listOf("content://netflix/poster/1"), tried)
        assertEquals(PictureAccess.OPENS, opens.getValue(netflix).picture)
        assertEquals(PictureAccess.BLOCKED, blocked.getValue(netflix).picture)
    }

    @Test fun `a blank picture address counts as no picture`() {
        val rows = listOf(PreviewRow(netflix, "  ", "", watchNext = false))
        val shared = countShared(rows, listOf(netflix)) { true }.getValue(netflix)

        assertEquals(0, shared.withPicture)
        assertEquals(0, shared.withVideo)
        assertEquals(PictureAccess.NONE, shared.picture)
    }
}
