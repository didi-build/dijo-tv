package app.dijo.tv.feature.home.dev

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.dijoText

/** What the Developer mode panel shows, every row already worded. */
data class DevPanelState(
    /** "60 fps", or "–" before two frames were seen. */
    val fps: String,
    val smooth: Boolean,
    val slowest: String,
    val dropped: String,
    /** Average work per frame, app and GPU, against the frame time (added Dec 10, after the panel's board). */
    val work: String,
    val redraw: String,
    /** How long the room took to appear after the app last started, and when (added Dec 10). */
    val start: String,
    val memory: String,
    /** What the app held a moment after Home was last left, and when (added Dec 11). */
    val away: String,
    val light: String,
    /** Whether the theme music is playing, and why not (added Dec 9, after the panel's board). */
    val music: String,
    /** How the last Home press was caught, and the last windows Home capture saw (added Dec 11). */
    val homeButton: String = "–",
    val windows: String = "–",
    /** Whether apps share previews Home could show, then one row per favorite app (added Dec 11, a probe). */
    val previews: String = "–",
    val previewApps: List<Pair<String, String>> = emptyList(),
    /** What another app is playing (Spotify probe): "Spotify · playing · art · Song – Artist". */
    val playing: String = "–",
    val weather: String,
    val location: String,
    val app: String,
)

/**
 * Developer mode's panel on Home (canvas board "Home › Developer mode", locked Dec 9): a see-through
 * card of numbers, top right under the cast name. [state] is read here only, so the panel updating
 * every second redraws the panel and nothing else on Home.
 */
@Composable
fun DevPanel(state: () -> DevPanelState, modifier: Modifier = Modifier) {
    val s = state()
    val shape = RoundedCornerShape(12.cdp)
    Column(
        modifier
            .width(318.cdp)
            .clip(shape)
            .background(DijoColors.DevPanel)
            .border(1.cdp, DijoColors.Hairline, shape)
            .padding(start = 14.cdp, end = 14.cdp, top = 12.cdp, bottom = 13.cdp)
            .semantics { contentDescription = "Developer mode" },
    ) {
        Row(Modifier.padding(bottom = 6.cdp), verticalAlignment = Alignment.CenterVertically) {
            Text("DEVELOPER MODE", style = dijoText(DijoText.DevOverline), color = DijoColors.OverlineText, modifier = Modifier.weight(1f))
            val speed = if (s.smooth) DijoColors.Online else DijoColors.Struggling
            Box(Modifier.size(8.cdp).clip(CircleShape).background(speed))
            Text(s.fps, style = numbers(DijoText.DevStatus), color = speed, modifier = Modifier.padding(start = 6.cdp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.cdp)) {
            Line("Slowest frame", s.slowest)
            Line("Dropped", s.dropped)
            Line("Frame work", s.work)
            Line("Room redraw", s.redraw)
            Line("Cold start", s.start)
            Line("Memory", s.memory)
            Line("Memory away", s.away)
            Line("Light", s.light)
            Line("Music", s.music)
            Line("Home button", s.homeButton)
            Line("Windows", s.windows)
            Line("Previews", s.previews)
            s.previewApps.forEach { (app, shared) -> Line(app, shared) }
            Line("Playing", s.playing)
            Line("Weather", s.weather)
            Line("Location", s.location)
            Line("App", s.app)
        }
    }
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.height(18.cdp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = numbers(DijoText.DevLine), color = DijoColors.DevLabel, maxLines = 1, modifier = Modifier.width(102.cdp))
        Text(value, style = numbers(DijoText.DevLine), color = DijoColors.TextOnSurface, maxLines = 1)
    }
}

/** Digits all the same width, so numbers that change every second don't jiggle. */
@Composable
private fun numbers(role: DijoText): TextStyle = dijoText(role).copy(fontFeatureSettings = "tnum")
