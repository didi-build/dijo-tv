package app.dijo.tv.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Stroke icons copied path for path from the design canvas (24 x 24 viewport). */
object DijoIcons {
    /** The theme music button, on. Off draws it with a bold line through ([MusicOffIcon]). */
    val Music = stroke("music", 1.6f, "M9 18V5l12-2v13", "M3 18a3 3 0 1 0 6 0a3 3 0 1 0-6 0", "M15 16a3 3 0 1 0 6 0a3 3 0 1 0-6 0")
    val AllApps = stroke("all_apps", 1.6f, "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z")
    val Settings = stroke(
        "settings", 1.6f,
        "M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0z",
        "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 " +
            "1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06" +
            "a2 2 0 1 1-2.83-2.83l.06-.06A1.65 1.65 0 0 0 4.68 15a1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09" +
            "A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06A1.65 1.65 0 0 0 " +
            "9 4.68a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33" +
            "l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06A1.65 1.65 0 0 0 19.4 9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 " +
            "0 4h-.09a1.65 1.65 0 0 0-1.51 1z",
    )
    val Wifi = stroke("wifi", 1.7f, "M2 9a15 15 0 0 1 20 0M5 12.5a10 10 0 0 1 14 0M8.5 16a5 5 0 0 1 7 0M12 19.5h.01")
    val Tv = stroke("tv", 1.7f, "M3 5h18v12H3zM8 21h8M12 17v4")
    val Help = stroke(
        "help", 1.7f,
        "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z",
        "M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.6.3-1 .9-1 1.6v.6M12 17h.01",
    )
    val Terminal = stroke("terminal", 1.8f, "M4 19h16M7 15l3-3-3-3M12 15h5")
    val SwitchBack = stroke("switch_back", 1.8f, "M9 14l-5-5 5-5M4 9h11a5 5 0 0 1 0 10h-3")
    val Refresh = stroke("refresh", 1.8f, "M20 12a8 8 0 1 1-2.34-5.66M20 4v5h-5")
    val Download = stroke("download", 1.8f, "M12 3v12M7 10l5 5 5-5M5 21h14")
    val WifiOff = stroke(
        "wifi_off", 1.7f,
        "M2 9a15 15 0 0 1 6.5-3.6M22 9a15 15 0 0 0-9-3.9M5 12.5a10 10 0 0 1 3.6-2.2M19 12.5a10 10 0 0 0-2.4-1.6" +
            "M8.5 16a5 5 0 0 1 7 0M12 19.5h.01M3 3l18 18",
    )

    val Gamepad = stroke(
        "gamepad", 1.6f,
        "M6 11h4M8 9v4M15 12h.01M18 10h.01M7.5 6h9A4.5 4.5 0 0 1 21 10.5v3A4.5 4.5 0 0 1 16.5 18c-1.4 0-2.2-.8-3-1.6" +
            "l-.6-.6a1.3 1.3 0 0 0-1.8 0l-.6.6c-.8.8-1.6 1.6-3 1.6A4.5 4.5 0 0 1 3 13.5v-3A4.5 4.5 0 0 1 7.5 6z",
    )

    val Cast = stroke(
        "cast",
        1.7f,
        "M2 8V6a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-6",
        "M2 12a9 9 0 0 1 9 9M2 16a5 5 0 0 1 5 5M2 20h.01",
    )
    val Pin = stroke("pin", 1.8f, "M12 21s-7-6.2-7-11.5a7 7 0 0 1 14 0C19 14.8 12 21 12 21z", "M12 12.2a2.6 2.6 0 1 0 0-5.2 2.6 2.6 0 0 0 0 5.2z")
    val Trash = stroke("trash", 1.8f, "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3")
    val Plus = stroke("plus", 2f, "M12 5v14M5 12h14")
    val ChevronLeft = stroke("chevron_left", 2.4f, "M15 5l-7 7 7 7")
    val ChevronRight = stroke("chevron_right", 2.4f, "M9 5l7 7-7 7")
    val Check = stroke("check", 2.6f, "M5 12.5l4.5 4.5L19 7.5")

    private const val STAR = "M12 2.8l2.8 5.8 6.4.9-4.6 4.5 1.1 6.3L12 17.3l-5.7 3 1.1-6.3-4.6-4.5 6.4-.9z"

    /** "Not a favorite" in All apps: outline, tinted muted grey where used. */
    val Star = stroke("star", 1.6f, STAR)

    /** "Favorite" in All apps: filled, tinted [DijoColors.FavoriteStar] where used. */
    val StarFilled: ImageVector = ImageVector.Builder("star_filled", 24.dp, 24.dp, 24f, 24f)
        .addPath(pathData = addPathNodes(STAR), fill = SolidColor(Color.White))
        .build()

    private fun stroke(name: String, width: Float, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    fill = null,
                    stroke = SolidColor(Color.White),
                    strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
}
