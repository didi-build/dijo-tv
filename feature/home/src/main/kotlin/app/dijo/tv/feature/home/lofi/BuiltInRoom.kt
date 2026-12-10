package app.dijo.tv.feature.home.lofi

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * The room's pictures for the very first run, before Home has ever been left and saved one
 * ([RoomSnapshot]): one per time of day, clear sky, 1080p, shipped in `assets/wake/` (not
 * `assets/lofi/`, which the scene export rewrites). Re-rendered from the room itself by
 * `BuiltInRoomTest` when the room changes (`DIJO_RECORD_WAKE=1`).
 */
internal object BuiltInRoom {
    const val FOLDER = "wake"
    val PHASES = listOf("dawn", "day", "dusk", "night")

    /** The time of day with the largest share of [mix]. */
    fun phaseFor(mix: PhaseMix): String =
        PHASES.zip(listOf(mix.dawn, mix.day, mix.dusk, mix.night)).maxBy { it.second }.first

    fun path(phase: String) = "$FOLDER/room_$phase.jpg"

    fun load(assets: AssetManager, mix: PhaseMix): ImageBitmap? = runCatching {
        assets.open(path(phaseFor(mix))).use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
    }.getOrNull()
}
