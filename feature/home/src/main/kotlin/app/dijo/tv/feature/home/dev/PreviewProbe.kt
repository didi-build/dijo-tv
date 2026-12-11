package app.dijo.tv.feature.home.dev

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import app.dijo.tv.system.tv.PreviewProbe
import app.dijo.tv.system.tv.READ_TV_LISTINGS
import app.dijo.tv.system.tv.TvPreviews
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Asked at most once per app run, so a "no" is not followed by the same question every time Home opens. */
private object PreviewAsk {
    var asked = false
}

/**
 * Developer mode's preview probe: asks the TV once for permission to read TV listings (the TV shows
 * its own question, and Kojo decides), then reads what [packages] share. Read again each time Home
 * comes back to the front, so an app opened in between and a permission just given both show.
 * Null until the first read finishes.
 */
@Composable
internal fun rememberPreviewProbe(previews: TvPreviews, packages: List<String>): State<PreviewProbe?> {
    var allowed by remember { mutableStateOf(previews.allowed()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> allowed = granted }
    LaunchedEffect(Unit) {
        if (!allowed && !PreviewAsk.asked) {
            PreviewAsk.asked = true
            ask.launch(READ_TV_LISTINGS)
        }
    }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    return produceState<PreviewProbe?>(null, allowed, packages, windowFocused) {
        if (windowFocused) value = withContext(Dispatchers.IO) { previews.probe(packages) }
    }
}
