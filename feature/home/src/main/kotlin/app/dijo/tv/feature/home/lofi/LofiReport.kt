package app.dijo.tv.feature.home.lofi

/**
 * What the Lo-fi room tells Developer mode after drawing a frame: how long it took, when
 * ([atMillis], on the elapsed-realtime clock), the memory its images and caches take, and the light.
 */
data class LofiReport(
    val redrawMs: Long,
    val atMillis: Long,
    val imageBytes: Long,
    val cacheBytes: Long,
    val mix: PhaseMix,
)
