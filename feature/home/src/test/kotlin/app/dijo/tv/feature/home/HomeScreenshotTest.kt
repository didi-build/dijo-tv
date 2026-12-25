package app.dijo.tv.feature.home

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
import app.dijo.tv.core.model.HomeTheme
import app.dijo.tv.feature.home.dev.DevPanelState
import app.dijo.tv.feature.home.lofi.LatLon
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
        at: LocalDateTime = now,
        developer: DevPanelState? = null,
    ) = paparazzi.snapshot {
        val withRow = if (state.favorites.isEmpty()) state.copy(favorites = CanvasFavorites) else state
        DijoTheme {
            HomeScreen(
                withRow,
                allApps = allApps,
                edit = edit,
                now = at,
                use24Hour = false,
                timeSeconds = timeSeconds,
                previewFocus = focus,
                developer = developer?.let { d -> { d } },
            )
        }
    }

    private val snow = HomeUiState(WeatherNow(WeatherCondition.SNOW, -3, "Light snow"), castName = "Living Room TV")

    /** The All apps drawer as on the canvas: Spotify focused, stars on Kojo's favorites. */
    @Test fun allApps() = snap(snow, focus = PreviewFocus.Drawer("All apps:app:spotify"), allApps = CanvasAllApps)

    /** Edit favorites as on the canvas: YouTube picked up, every other tile mid-jiggle. */
    @Test fun editHeld() = snap(snow, focus = PreviewFocus.Favorite(1), edit = EditUiState(CanvasFavorites, held = 1))

    /** Dijo Games focused: its Remove tip shows underneath. */
    @Test fun editTileFocused() = snap(snow, focus = PreviewFocus.Favorite(2), edit = EditUiState(CanvasFavorites))

    /** Down from Dijo Games: its Remove tip selected. */
    @Test fun editRemoveFocused() = snap(snow, focus = PreviewFocus.EditRemove(2), edit = EditUiState(CanvasFavorites))

    /** Right from All apps: the gear focused. */
    @Test fun settingsButtonFocused() = snap(snow, focus = PreviewFocus.SettingsButton)

    /** Up from the favorites row: the All apps button focused. */
    @Test fun allAppsButtonFocused() = snap(snow, focus = PreviewFocus.AllAppsButton)

    @Test fun snow() = snap(HomeUiState(WeatherNow(WeatherCondition.SNOW, -3, "Light snow")))
    @Test fun rain() = snap(HomeUiState(WeatherNow(WeatherCondition.RAIN, 7, "Rain")))
    @Test fun sunny() = snap(HomeUiState(WeatherNow(WeatherCondition.CLEAR_DAY, 12, "Sunny")))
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
    /** Lo-fi on a December evening after sunset, snowing. Times are read in UTC (see [utc]). */
    @Test fun lofiEveningSnow() = snap(lofi.copy(weather = WeatherNow(WeatherCondition.SNOW, -3, "Light snow")))

    /** Lo-fi in the morning, the dawn light still fading into day. */
    @Test fun lofiMorning() = snap(lofi, at = LocalDateTime.of(2026, 12, 6, 8, 40))

    /** Developer mode over Lo-fi, as the board locked Dec 9 ("Smooth"). */
    @Test fun lofiDeveloperMode() = snap(lofi, developer = boardSmooth)

    /** Developer mode over Default with frames dropping, as the board's "Struggling". */
    @Test fun developerModeStruggling() = snap(
        snow,
        developer = boardSmooth.copy(
            fps = "41 fps", smooth = false, slowest = "68 ms", dropped = "57 in the last 10 s",
            work = "9.2 app \u00B7 18.4 GPU / 16.7 ms", start = "\u2013",
            redraw = "\u2013", memory = "24 MB", light = "\u2013", app = "1.1.0 \u00B7 Default theme", music = "None for this theme",
        ),
    )

    /** The music button, as the board locked Dec 9: left of All apps, a bold line through it when off. */
    @Test fun lofiMusicOffFocused() = snap(lofi.copy(music = false), focus = PreviewFocus.MusicButton)
    @Test fun lofiMusicOnFocused() = snap(lofi.copy(music = true), focus = PreviewFocus.MusicButton)
    @Test fun lofiMusicOff() = snap(lofi.copy(music = false))

    /** More than six favorites in Lo-fi: the seventh runs off the right edge, and the row scrolls to it. */
    @Test fun lofiEightFavorites() = snap(
        lofi.copy(favorites = CanvasFavorites + listOf(app("com.disney.disneyplus", "Disney+"), app("com.plexapp.android", "Plex"))),
    )

    private val boardSmooth = DevPanelState(
        fps = "60 fps", smooth = true, slowest = "22 ms", dropped = "0 in the last 10 s",
        work = "3.4 app \u00B7 6.1 GPU / 16.7 ms",
        redraw = "96 ms \u00B7 2 min ago", start = "0.3 s, live 2.4 s \u00B7 14 min ago", memory = "71 MB (images 38 \u00B7 caches 33)", away = "48 MB \u00B7 3 min ago", light = "Dusk 70% \u00B7 Night 30%",
        weather = "Light snow \u00B7 12 min old", location = "TV \u00B7 High Park, Toronto", app = "1.1.0 \u00B7 Lo-fi theme",
        music = "Playing",
        previews = "2 of 3 apps share",
        previewApps = listOf("Netflix" to "12 prev \u00B7 3 next \u00B7 web pic \u00B7 2 clip", "YouTube" to "20 prev \u00B7 web pic", "Crave" to "nothing shared"),
        playing = "Spotify \u00B7 playing \u00B7 art \u00B7 Espresso \u2013 Sabrina Carpenter",
    )

    private val lofi = HomeUiState(WeatherNow(WeatherCondition.CLEAR_DAY, 2, "Sunny"), castName = "Living Room TV", theme = HomeTheme.LOFI, place = LatLon(51.5, -0.13))

    @get:Rule
    val utc = UtcTimeZone()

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
    }
}
