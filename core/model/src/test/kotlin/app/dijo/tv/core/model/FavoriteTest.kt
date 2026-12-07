package app.dijo.tv.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteTest {
    private val netflix = FavoriteRef.App("com.netflix.ninja")
    private val youtube = FavoriteRef.App("com.google.android.youtube.tv")

    @Test fun `toggle adds at the end and removes keeping order`() {
        assertEquals(listOf(netflix, youtube), listOf(netflix).toggled(youtube))
        assertEquals(listOf(youtube), listOf(netflix, youtube).toggled(netflix))
    }

    @Test fun `toggle matches an input by port, whatever its name`() {
        assertEquals(emptyList<FavoriteRef>(), listOf(FavoriteRef.Input(3, "PlayStation")).toggled(FavoriteRef.Input(3)))
    }

    @Test fun `codec round-trips apps, named and unnamed inputs, and the empty list`() {
        val refs = listOf(netflix, FavoriteRef.Input(3, "PlayStation: Pro"), FavoriteRef.Input(1), youtube)
        assertEquals(refs, FavoriteCodec.decode(FavoriteCodec.encode(refs)))
        assertEquals(emptyList<FavoriteRef>(), FavoriteCodec.decode(FavoriteCodec.encode(emptyList())))
    }

    @Test fun `codec skips lines it does not understand`() {
        assertEquals(listOf(netflix), FavoriteCodec.decode("channel:7\napp:com.netflix.ninja\ninput:x:Bad"))
    }
}
