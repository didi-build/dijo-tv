package app.dijo.tv.feature.home.lofi

import java.io.File

/** The real exported manifest; unit tests run with the module directory as the working directory. */
internal object LofiTestData {
    val assets = File("src/main/assets/lofi")
    val manifest: LofiManifest by lazy { LofiManifest.parse(File(assets, "manifest.json").readText()) }
}
