package app.dijo.tv.feature.home.lofi

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** The room's images and manifest, decoded once from `assets/lofi/`. About 30 MB of bitmaps at 1080p. */
class LofiImages(val manifest: LofiManifest, private val images: Map<String, ImageBitmap>) {
    operator fun get(layer: String): ImageBitmap = images[layer] ?: error("no Lo-fi image $layer")

    companion object {
        /** Blocking: call off the main thread. */
        fun load(assets: AssetManager): LofiImages {
            val manifest = LofiManifest.parse(assets.open("$DIR/manifest.json").use { it.readBytes().decodeToString() })
            val files = manifest.layers.mapValues { it.value.file } + (CLOUD to manifest.cloudSprite.file)
            val images = files.mapValues { (_, file) ->
                assets.open("$DIR/$file").use { input ->
                    BitmapFactory.decodeStream(input)?.asImageBitmap() ?: error("could not decode $file")
                }
            }
            return LofiImages(manifest, images)
        }

        const val CLOUD = "cloud"
        private const val DIR = "lofi"
    }
}
