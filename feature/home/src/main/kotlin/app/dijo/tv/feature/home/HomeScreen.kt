@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package app.dijo.tv.feature.home

import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.focusGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalInspectionMode
import app.dijo.tv.core.designsystem.requestWhenAttached
import app.dijo.tv.core.designsystem.AmbientBackground
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.EaseInOut
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.model.HomeTheme
import app.dijo.tv.feature.home.dev.DevPanel
import app.dijo.tv.feature.home.dev.DevPanelState
import app.dijo.tv.feature.home.lofi.LofiBackground
import app.dijo.tv.feature.home.lofi.LofiReport
import java.time.LocalDateTime

/** How long the All apps sheet takes to slide in or out. */
private const val SHEET_MS = 220

/**
 * The home screen. Stateless: everything comes from [state], [allApps] (null while the drawer is
 * closed), [edit] (null outside Edit favorites) and [settings] (the Settings sheet, null while closed;
 * it comes from `:feature:settings` through the app), and every action goes out through [actions].
 * [developer] is the Developer mode panel's contents, null while Developer mode is off; [onLofiFrame]
 * hears about each Lo-fi frame drawn, for it.
 * [now], [use24Hour], [timeSeconds] and [previewFocus] are set only by screenshot tests; the app leaves them null.
 */
@Composable
@Suppress("LongParameterList")
fun HomeScreen(
    state: HomeUiState,
    modifier: Modifier = Modifier,
    allApps: AllAppsUiState? = null,
    edit: EditUiState? = null,
    settings: (@Composable () -> Unit)? = null,
    actions: HomeActions = HomeActions(),
    developer: (() -> DevPanelState)? = null,
    onLofiFrame: (LofiReport) -> Unit = {},
    now: LocalDateTime? = null,
    use24Hour: Boolean? = null,
    timeSeconds: Float? = null,
    previewFocus: PreviewFocus? = null,
) {
    val clock = now ?: rememberMinuteClock()
    val h24 = use24Hour ?: rememberUse24Hour()
    val drawerOpen = allApps != null
    val settingsOpen = settings != null
    val sheetOpen = drawerOpen || settingsOpen
    val allAppsButton = remember { FocusRequester() }
    val settingsButton = remember { FocusRequester() }
    val addFavorite = remember { FocusRequester() }
    val firstFavorite = remember { FocusRequester() }
    val hasFavorites = state.favorites.isNotEmpty()

    // Focus entering Home (the launcher's window getting focus) goes to the first favorite. Without
    // this Compose picks the top-most control, the All apps button, whatever the row asked for.
    Box(
        modifier
            .fillMaxSize()
            .wakeFade(enabled = timeSeconds == null && !LocalInspectionMode.current)
            .focusProperties { enter = { if (hasFavorites && edit == null && !sheetOpen) firstFavorite else FocusRequester.Default } }
            .focusGroup(),
    ) {
        when (state.theme) {
            HomeTheme.DEFAULT -> AmbientBackground(timeSeconds = timeSeconds)
            HomeTheme.LOFI -> LofiBackground(clock, state.place, state.weather?.condition, timeSeconds = timeSeconds?.toDouble(), onFrame = onLofiFrame)
            null -> Box(Modifier.fillMaxSize().background(DijoColors.Background))
        }
        // While the drawer is open, what is behind it stays visible under the scrim but out of focus order.
        if (edit != null) {
            EditFavorites(edit, actions, addFavorite, enabled = !drawerOpen, timeSeconds = timeSeconds, previewFocus = previewFocus)
        } else {
            HomeHeader(
                state, clock, h24, timeSeconds,
                onOpenAllApps = actions.openAllApps,
                allAppsFocus = allAppsButton,
                onOpenSettings = actions.openSettings,
                settingsFocus = settingsButton,
                enabled = !sheetOpen,
                previewFocus = previewFocus,
                onToggleMusic = actions.toggleMusic,
            )
            val favoritesLayout = FavoritesLayout.of(state.theme)
            FavoritesRow(
                state.favorites,
                onOpen = { actions.open(it.ref) },
                onHold = { actions.startEditing(it.ref) },
                enabled = !sheetOpen,
                previewFocusIndex = (previewFocus as? PreviewFocus.Favorite)?.index,
                first = firstFavorite,
                up = allAppsButton,
                layout = favoritesLayout,
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = favoritesLayout.bottom.cdp),
            )
        }

        // Over Home, in every mode, but under the scrim and sheets, as on the board.
        developer?.let { DevPanel(it, Modifier.align(Alignment.TopEnd).padding(top = 144.cdp, end = 40.cdp)) }

        AnimatedVisibility(sheetOpen, enter = fadeIn(tween(SHEET_MS)), exit = fadeOut(tween(SHEET_MS))) {
            Box(Modifier.fillMaxSize().background(DijoColors.Scrim))
        }
        // Keeps the last drawer contents so the sheet still has something to draw while sliding out.
        var shown by remember { mutableStateOf(allApps) }
        if (allApps != null) shown = allApps
        AnimatedVisibility(
            drawerOpen,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(tween(SHEET_MS, easing = EaseInOut)) { it },
            exit = slideOutHorizontally(tween(SHEET_MS, easing = EaseInOut)) { it },
        ) {
            shown?.let { AllAppsDrawer(it, actions, previewFocusKey = (previewFocus as? PreviewFocus.Drawer)?.key) }
        }
        var shownSettings by remember { mutableStateOf(settings) }
        if (settings != null) shownSettings = settings
        AnimatedVisibility(
            settingsOpen,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(tween(SHEET_MS, easing = EaseInOut)) { it },
            exit = slideOutHorizontally(tween(SHEET_MS, easing = EaseInOut)) { it },
        ) {
            shownSettings?.invoke()
        }
    }

    // Closing Settings puts focus back on the gear.
    var settingsWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(settingsOpen) {
        if (settingsWasOpen && !settingsOpen) settingsButton.requestWhenAttached()
        settingsWasOpen = settingsOpen
    }

    // Closing the drawer puts focus back on what opened it: the All apps button, or Add favorite.
    var wasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(drawerOpen) {
        if (wasOpen && !drawerOpen) (if (edit != null) addFavorite else allAppsButton).requestWhenAttached()
        wasOpen = drawerOpen
    }
}
