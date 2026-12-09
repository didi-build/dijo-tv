package app.dijo.tv.core.designsystem

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/**
 * Manrope, bundled (variable weight 200-800) so text never depends on the network.
 * Variation settings are still marked experimental in Compose; this is their only use.
 */
@OptIn(ExperimentalTextApi::class)
val Manrope: FontFamily = FontFamily(
    listOf(300, 400, 500, 600, 700).map { w ->
        Font(
            resId = R.font.manrope,
            weight = FontWeight(w),
            variationSettings = FontVariation.Settings(FontVariation.weight(w)),
        )
    },
)

/** Text roles from the canvas, sizes in canvas pixels (see [cdp]). */
enum class DijoText(val canvasSize: Float, val weight: FontWeight, val letterSpacingPx: Float = 0f) {
    Clock(88f, FontWeight.Light, letterSpacingPx = -3f),
    Date(19f, FontWeight.Medium),
    EditTitle(44f, FontWeight.Medium, letterSpacingPx = -1f),
    EditSubtitle(19f, FontWeight.Normal),
    SheetTitle(30f, FontWeight.SemiBold),
    DialogTitle(28f, FontWeight.SemiBold),
    CardTitle(22f, FontWeight.SemiBold),
    LogoMark(22f, FontWeight.Bold),
    AboutTitle(20f, FontWeight.SemiBold),
    ActionTitle(18f, FontWeight.SemiBold),
    ButtonLarge(17f, FontWeight.SemiBold),
    SectionTitle(17f, FontWeight.SemiBold, letterSpacingPx = 0.2f),
    TileLabel(19f, FontWeight.SemiBold),
    TileLabelFocused(21f, FontWeight.Bold),
    TileLabelHeld(22f, FontWeight.Bold),
    Footer(16f, FontWeight.Normal),
    KeyChip(14f, FontWeight.Bold),
    Body(17f, FontWeight.Normal),
    Hint(15f, FontWeight.Normal),
    DrawerLabel(15f, FontWeight.SemiBold),
    DrawerLabelFocused(15f, FontWeight.Bold),
    Button(16f, FontWeight.SemiBold),
    Caption(14f, FontWeight.Normal),
    CaptionStrong(14f, FontWeight.SemiBold),
    RowTitle(17f, FontWeight.SemiBold),
    CardLabel(16f, FontWeight.SemiBold),
    CardLabelStrong(16f, FontWeight.Bold),
    TileDetail(13f, FontWeight.Normal),
    TileCaption(13f, FontWeight.Medium),
    RowOverline(13f, FontWeight.SemiBold, letterSpacingPx = 0.26f),
    ChipLabel(13f, FontWeight.Bold),
    StepNumber(15f, FontWeight.Bold),
    Overline(13f, FontWeight.Bold, letterSpacingPx = 1f),
    DevOverline(11f, FontWeight.Bold, letterSpacingPx = 0.88f),
    DevStatus(12f, FontWeight.SemiBold),
    DevLine(12f, FontWeight.Normal),
}

/** No extra font padding: browsers don't add it, so text sits where the canvas draws it. */
internal fun DijoText.baseStyle(): TextStyle = TextStyle(
    fontFamily = Manrope,
    fontWeight = weight,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)
