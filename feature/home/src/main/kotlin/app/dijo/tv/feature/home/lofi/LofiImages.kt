package app.dijo.tv.feature.home.lofi

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * The room's images, decoded from `assets/lofi/` when first asked for. The full-screen images of a
 * time of day (its room behind and in front of the dog, and its sunlight) are about 20 MB decoded, and
 * at most two times of day show at once, so [retainPhases] lets the ones not in use go.
 * Safe to use from any thread.
 */
class LofiImages(val manifest: LofiManifest, private val decode: (file: String) -> ImageBitmap) {
    private val decoded = HashMap<String, ImageBitmap>()

    operator fun get(layer: String): ImageBitmap {
        val file = if (layer == CLOUD) manifest.cloudSprite.file else manifest.layers[layer]?.file ?: error("no Lo-fi image $layer")
        return synchronized(decoded) { decoded.getOrPut(layer) { decode(file) } }
    }

    /** Lets the large per-phase images not in [inUse] be freed. Small images stay: they are drawn every frame. */
    fun retainPhases(inUse: Set<String>) = synchronized(decoded) {
        decoded.keys.removeAll { key -> LARGE.any { key.startsWith(it) } && key !in inUse }
    }

    /** Memory the decoded images take, 4 bytes a pixel, for Developer mode. */
    fun decodedBytes(): Long = synchronized(decoded) { decoded.values.sumOf { it.bytes() } }

    /** What is decoded now, for tests and the memory check. */
    internal fun decodedLayers(): Set<String> = synchronized(decoded) { decoded.keys.toSet() }

    companion object {
        /** An image's pixels in memory: 4 bytes each (ARGB_8888, what the room's images decode to). */
        internal fun ImageBitmap.bytes(): Long = width.toLong() * height * 4

        /** Reads the manifest only; images decode when first drawn. Blocking: call off the main thread. */
        fun load(assets: AssetManager): LofiImages {
            val manifest = LofiManifest.parse(assets.open("$DIR/manifest.json").use { it.readBytes().decodeToString() })
            return LofiImages(manifest) { file ->
                assets.open("$DIR/$file").use { input ->
                    BitmapFactory.decodeStream(input)?.asImageBitmap() ?: error("could not decode $file")
                }
            }
        }

        const val CLOUD = "cloud"
        private const val DIR = "lofi"
        private val LARGE = listOf("back_", "front_", "sunlight_", "sway_", "under_", "seg_")
    }
}
