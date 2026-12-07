package app.dijo.tv.feature.home

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.dijo.tv.core.designsystem.DijoTheme
import app.dijo.tv.core.model.FavoriteRef
import app.dijo.tv.system.tv.TvApp
import app.dijo.tv.core.model.WeatherCondition
import app.dijo.tv.core.model.WeatherNow
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime

/**
 * Screenshots of the home screen on a 1080p TV, compared against the committed images in CI.
 * Record new images with `./gradlew :feature:home:recordPaparazziDebug` after an intended change.
 */
class HomeScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = TV_1080P,
        theme = "android:Theme.DeviceDefault.NoActionBar",
        maxPercentDifference = 0.1,
    )

    private val now = LocalDateTime.of(2026, 12, 6, 18, 6)

    /** Every snapshot shows Netflix focused, as on the canvas, unless [focus] says otherwise. */
    private fun snap(
        state: HomeUiState,
        timeSeconds: Float = 4f,
        focus: PreviewFocus = PreviewFocus.Favorite(0),
        allApps: AllAppsUiState? = null,
        edit: EditUiState? = null,
    ) = paparazzi.snapshot {
        val withRow = if (state.favorites.isEmpty()) state.copy(favorites = CanvasFavorites) else state
        DijoTheme {
            HomeScreen(
                withRow,
                allApps = allApps,
                edit = edit,
                now = now,
                use24Hour = false,
                timeSeconds = timeSeconds,
                previewFocus = focus,
            )
        }
    }

    private val snow = HomeUiState(WeatherNow(WeatherCondition.SNOW, -3, "Light snow"))

    /** The All apps drawer as on the canvas: Spotify focused, stars on Kojo's favorites. */
    @Test fun allApps() = snap(snow, focus = PreviewFocus.Drawer("All apps:app:spotify"), allApps = CanvasAllApps)

    /** Edit favorites as on the canvas: YouTube picked up, every other tile mid-jiggle. */
    @Test fun editHeld() = snap(snow, focus = PreviewFocus.Favorite(1), edit = EditUiState(CanvasFavorites, held = 1))

    /** Up from Crave: its remove badge focused. */
    @Test fun editRemoveFocused() = snap(snow, focus = PreviewFocus.EditRemove(4), edit = EditUiState(CanvasFavorites))

    /** Up from the favorites row: the All apps button focused. */
    @Test fun allAppsButtonFocused() = snap(snow, focus = PreviewFocus.AllAppsButton)

    @Test fun snow() = snap(HomeUiState(WeatherNow(WeatherCondition.SNOW, -3, "Light snow")))
    @Test fun rain() = snap(HomeUiState(WeatherNow(WeatherCondition.RAIN, 7, "Rain")))
    @Test fun sunny() = snap(HomeUiState(WeatherNow(WeatherCondition.SUNNY, 12, "Sunny")))
    @Test fun cloudy() = snap(HomeUiState(WeatherNow(WeatherCondition.CLOUDY, 4, "Cloudy")))

    @Test fun offline() = snap(
        HomeUiState(WeatherNow(WeatherCondition.SNOW, -3, "Light snow"), weatherStaleLabel = "3 h ago", isOffline = true),
    )

    @Test fun updateReady() = snap(
        HomeUiState(WeatherNow(WeatherCondition.SNOW, -3, "Light snow"), updateReady = true),
        timeSeconds = 0.6f,
    )

    /** The background half a minute in, to see the orbs have moved and shifted hue. */
    @Test fun backgroundLater() = snap(HomeUiState(WeatherNow(WeatherCondition.SNOW, -3, "Light snow")), timeSeconds = 30f)

    /** Real banners fill the tile; these stand-ins check the crop, corners and focus border on top. */
    @Test fun withBanners() = snap(
        HomeUiState(
            WeatherNow(WeatherCondition.SNOW, -3, "Light snow"),
            favorites = CanvasFavorites.mapIndexed { i, tile ->
                if (tile is FavoriteTile.App && i != 2) tile.copy(banner = fakeBanner(BannerColors[i % BannerColors.size])) else tile
            },
        ),
        focus = PreviewFocus.Favorite(1),
    )

    /** The PlayStation input focused: its own surface color under the white border. */
    @Test fun inputFocused() = snap(HomeUiState(WeatherNow(WeatherCondition.SNOW, -3, "Light snow")), focus = PreviewFocus.Favorite(3))

    private companion object {
        /** The drawer's contents on the canvas. */
        val CanvasAllApps: AllAppsUiState = run {
            val names = listOf(
                "Bell", "Crave", "Dijo Games", "Disney+", "Google Play Store", "Netflix",
                "Paramount+", "Prime Video", "Spotify", "Tubi", "YouTube",
            )
            val installed = names.map { TvApp(it.lowercase().filter(Char::isLetter), it, banner = null, icon = null) }
            val favorites = listOf("youtube", "crave", "dijogames", "netflix", "primevideo").map { FavoriteRef.App(it) } +
                FavoriteRef.Input(3)
            allAppsState(
                installed,
                recentPackages = listOf("tubi", "paramount", "youtube"),
                inputs = listOf(FavoriteRef.Input(3, "PlayStation"), FavoriteRef.Input(1, "Laptop")),
                favorites = favorites,
            )
        }

        /** The row as drawn on the canvas: labels only (the canvas has no banners), PlayStation on HDMI 3. */
        val CanvasFavorites: List<FavoriteTile> = listOf(
            app("com.netflix.ninja", "Netflix"),
            app("com.google.android.youtube.tv", "YouTube"),
            app("app.dijo.games", "Dijo Games"),
            FavoriteTile.Input(FavoriteRef.Input(3, "PlayStation"), "PlayStation", "HDMI 3"),
            app("ca.bellmedia.cravetv", "Crave"),
            app("com.amazon.amazonvideo.livingroom", "Prime Video"),
        )

        val BannerColors = listOf(0xFF7A1F2B, 0xFF2B2F3A, 0xFF3B2E5C, 0xFF20263A, 0xFF1F4E6B, 0xFF16384F).map { it.toInt() }

        fun app(pkg: String, label: String) = FavoriteTile.App(FavoriteRef.App(pkg), label, banner = null, icon = null)

        /** A 320 x 180 banner: a diagonal two-tone fill with a pale bar where a logo would be. */
        fun fakeBanner(color: Int): ImageBitmap {
            val bmp = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(color)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = 0x22FFFFFF
            c.drawCircle(560f, 40f, 260f, paint)
            paint.color = 0xCCFFFFFF.toInt()
            c.drawRoundRect(RectF(200f, 150f, 440f, 210f), 30f, 30f, paint)
            return bmp.asImageBitmap()
        }

        val TV_1080P = DeviceConfig.PIXEL_5.copy(
            screenWidth = 1920,
            screenHeight = 1080,
            xdpi = 320,
            ydpi = 320,
            density = Density.XHIGH,
            orientation = ScreenOrientation.LANDSCAPE,
            softButtons = false,
        )
    }
}
