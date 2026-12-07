package app.dijo.tv.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoLogo
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.cssLineHeight
import app.dijo.tv.core.designsystem.dijoText
import app.dijo.tv.core.designsystem.dropShadow
import app.dijo.tv.core.designsystem.navigationSounds
import app.dijo.tv.core.designsystem.requestWhenAttached

/** Which dialog button screenshots draw as focused. */
enum class DialogFocus { FIRST, SECOND }

/**
 * "Switch back to Google TV?" (canvas board "Switch back · confirm"). Keep dijo-tv comes first and
 * takes focus ([keep]), so a stray OK never gives up the home screen.
 */
@Composable
fun SwitchBackDialog(
    onKeep: () -> Unit,
    onSwitchBack: () -> Unit,
    modifier: Modifier = Modifier,
    keep: FocusRequester = remember { FocusRequester() },
    previewFocus: DialogFocus? = null,
) {
    DialogCard(width = 620, modifier = modifier) {
        Text("Switch back to Google TV?", style = dijoText(DijoText.DialogTitle), color = DijoColors.TextPrimary)
        Text(
            "The Home button will open Google TV's home screen again. dijo-tv stays installed, " +
                "and your favorites are saved for when you come back.",
            style = dijoText(DijoText.Body),
            color = DijoColors.DialogBody,
            modifier = Modifier.cssLineHeight((17f * 1.55f).cdp),
        )
        Text(
            "To return later, open dijo-tv from your apps.",
            style = dijoText(DijoText.Hint),
            color = DijoColors.DialogNote,
            modifier = Modifier.cssLineHeight((15f * 1.5f).cdp),
        )
        DialogButtons(
            first = "Keep dijo-tv" to onKeep,
            second = "Switch back" to onSwitchBack,
            firstFocus = keep,
            previewFocus = previewFocus,
            modifier = Modifier.padding(top = 14.cdp),
        )
    }
}

/**
 * "Welcome back" (canvas board "Come back"): shown over Home when dijo-tv is opened from the apps
 * list while it isn't the home screen. Make it my home screen comes first and takes focus ([makeHome]).
 */
@Composable
fun ComeBackDialog(
    onMakeHome: () -> Unit,
    onLookAround: () -> Unit,
    modifier: Modifier = Modifier,
    makeHome: FocusRequester = remember { FocusRequester() },
    previewFocus: DialogFocus? = null,
) {
    DialogCard(width = 680, spacing = 16, modifier = modifier) {
        DijoLogo()
        Text("Welcome back", style = dijoText(DijoText.DialogTitle), color = DijoColors.TextPrimary)
        Text(
            "dijo-tv isn't your home screen right now. Turn it back on in two steps.",
            style = dijoText(DijoText.Body),
            color = DijoColors.DialogBody,
            modifier = Modifier.cssLineHeight((17f * 1.5f).cdp),
        )
        Column(Modifier.padding(vertical = 6.cdp), verticalArrangement = Arrangement.spacedBy(14.cdp)) {
            Step(1, "Press “Make it my home screen”", "Sony's Accessibility settings open")
            Step(2, "Turn on “dijo-tv home button”, then press Back", "You'll land right back here")
        }
        DialogButtons(
            first = "Make it my home screen" to onMakeHome,
            second = "Just look around" to onLookAround,
            firstFocus = makeHome,
            previewFocus = previewFocus,
            modifier = Modifier.padding(top = 6.cdp),
        )
    }
}

/**
 * Shows [content] in a window above everything, over our own full-screen scrim ([scrim] alpha),
 * centred. Back means [onDismiss]. The platform dim is off so the scrim matches the canvas, and
 * [initialFocus] is focused once the window is attached.
 */
@Composable
fun ScrimDialog(
    scrim: Float,
    onDismiss: () -> Unit,
    initialFocus: FocusRequester,
    content: @Composable () -> Unit,
) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        (LocalView.current.parent as? DialogWindowProvider)?.window?.setDimAmount(0f)
        LaunchedEffect(Unit) { initialFocus.requestWhenAttached() }
        DialogBackdrop(scrim, content)
    }
}

/** The scrim and centred card, without a window: what [ScrimDialog] draws, and what screenshots draw. */
@Composable
fun DialogBackdrop(scrim: Float, content: @Composable () -> Unit) {
    // A dialog is its own window, so it gets its own navigation sounds.
    Box(Modifier.fillMaxSize().background(DijoColors.ScrimBase.copy(alpha = scrim)).navigationSounds(), contentAlignment = Alignment.Center) {
        content()
    }
}

@Composable
private fun DialogCard(width: Int, modifier: Modifier = Modifier, spacing: Int = 14, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.cdp)
    Column(
        modifier
            .width(width.cdp)
            .dropShadow(24.cdp, 68.cdp, 0.cdp, 30.cdp, 0.6f)
            .clip(shape)
            .background(DijoColors.Dialog)
            .border(1.cdp, DijoColors.DialogOutline, shape)
            .padding(horizontal = 40.cdp, vertical = 36.cdp),
        verticalArrangement = Arrangement.spacedBy(spacing.cdp),
        content = content,
    )
}

@Composable
private fun DialogButtons(
    first: Pair<String, () -> Unit>,
    second: Pair<String, () -> Unit>,
    firstFocus: FocusRequester,
    previewFocus: DialogFocus?,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.cdp)) {
        DialogButton(first, previewFocus == DialogFocus.FIRST, Modifier.focusRequester(firstFocus))
        DialogButton(second, previewFocus == DialogFocus.SECOND)
    }
}

@Composable
private fun DialogButton(action: Pair<String, () -> Unit>, previewFocused: Boolean, modifier: Modifier = Modifier) {
    PillButton(
        action.first,
        icon = null,
        onClick = action.second,
        previewFocused = previewFocused,
        padStart = 28,
        padEnd = 28,
        height = 56,
        focusedFill = DijoColors.TileSurfaceFocused,
        textStyle = DijoText.ButtonLarge,
        shadow = true,
        modifier = modifier,
    )
}

@Composable
private fun Step(number: Int, title: String, detail: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.cdp)) {
        Box(
            Modifier
                .size(32.cdp)
                .clip(CircleShape)
                .background(DijoColors.TipChip)
                .border(1.cdp, DijoColors.ButtonOutline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$number", style = dijoText(DijoText.StepNumber), color = DijoColors.TextOnSurface)
        }
        Column(Modifier.padding(top = 4.cdp), verticalArrangement = Arrangement.spacedBy(2.cdp)) {
            Text(title, style = dijoText(DijoText.RowTitle), color = DijoColors.TextPrimary)
            Text(detail, style = dijoText(DijoText.Caption), color = DijoColors.TextMuted)
        }
    }
}
