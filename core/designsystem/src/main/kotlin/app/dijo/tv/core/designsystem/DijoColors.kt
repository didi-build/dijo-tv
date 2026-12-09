package app.dijo.tv.core.designsystem

import androidx.compose.ui.graphics.Color

/** Colors from the design canvas. Blue means one thing only: an update is ready to act on. */
object DijoColors {
    val Background = Color(0xFF0B0F1A)
    val Sheet = Color(0xFF121726)
    val Dialog = Color(0xFF161C2D)
    val ScrimBase = Color(0xFF05070E)
    val Scrim = ScrimBase.copy(alpha = 0.55f)

    val TextPrimary = Color(0xFFF2F4F8)
    val TextOnSurface = Color(0xFFE6EAF3)
    val TextSecondary = Color(0xFFC3CADB)
    val SectionTitle = Color(0xFFC9D0E0)
    val TextMuted = Color(0xFF9AA3B8)
    val TextFaint = Color(0xFF6F788D)

    val TileSurface = Color.White.copy(alpha = 0.07f)
    val TileSurfaceFocused = Color.White.copy(alpha = 0.16f)
    val CardSurface = Color.White.copy(alpha = 0.035f)
    val Hairline = Color.White.copy(alpha = 0.10f)
    val ButtonOutline = Color.White.copy(alpha = 0.14f)
    val FocusBorder = Color.White

    val UpdateBlue = Color(0xFF8EA8FF)
    val UpdateBlueSurface = Color(0xFF1E2A4D)
    val OnUpdateBlue = Color(0xFF0B1230)
    val UpdateBlueOutline = Color(0xFF8EA8FF).copy(alpha = 0.45f)
    val OnUpdateBlueSurface = Color(0xFFDCE5FF)
    val OnUpdateBlueSurfaceMuted = Color(0xFFAEBCE6)
    val Online = Color(0xFF5BD6A5)

    /** Developer mode: the panel behind its numbers, its labels, and the dot when frames are dropping. */
    val DevPanel = Color(0xBD05070E)
    val DevLabel = Color(0xFF8E97AC)
    val Struggling = Color(0xFFF2B24C)

    /** The music button's note while the music is off (its line is drawn brighter, in [TextOnSurface]). */
    val IconOff = Color(0xFF7D869B)

    val Idle = Color(0xFF8B93A8)

    /** Connected, but GitHub does not answer: not on the canvas, so a calm amber rather than an alarm. */
    val Limited = Color(0xFFE8C27A)

    val SettingsTile = Color.White.copy(alpha = 0.05f)
    val ProgressCard = Color.White.copy(alpha = 0.04f)
    val Divider = Color.White.copy(alpha = 0.08f)
    val RowDivider = Color.White.copy(alpha = 0.07f)
    val OverlineText = Color(0xFF7E879C)
    val DialogBody = Color(0xFFB4BCCD)
    val DialogNote = Color(0xFF8B93A8)
    val DialogOutline = Color.White.copy(alpha = 0.12f)
    val TipChip = Color.White.copy(alpha = 0.08f)
    val TipChipOutline = Color.White.copy(alpha = 0.12f)
    val LogoText = Color(0xFFF2EEFB)
    val LogoStart = Color(0xFF3B2E5C)
    val LogoEnd = Color(0xFF1E2A4D)

    val FavoriteStar = Color(0xFFFFD27A)
    val DrawerTile = Color.White.copy(alpha = 0.06f)
    val DrawerTileOutline = Color.White.copy(alpha = 0.08f)

    val TileSurfaceHeld = Color.White.copy(alpha = 0.20f)
    val BadgeSurface = Color(0xFF2A3046)
    val BadgeOutline = Color.White.copy(alpha = 0.35f)
    /** Remove, selected. */
    val Danger = Color(0xFFD9434B)
    val DashedOutline = Color.White.copy(alpha = 0.35f)
    val FooterSurface = Color(0xB80A0D18)
    val FooterText = Color(0xFFD7DCE8)
    val KeyChip = Color.White.copy(alpha = 0.14f)

    val InputTile = Color(0xFF20263A)

    /** Ambient background orbs; each drifts and shifts hue on its own. */
    val OrbViolet = Color(0xFF6258C4).copy(alpha = 0.52f)
    val OrbTeal = Color(0xFF2882A5).copy(alpha = 0.40f)
    val OrbPlum = Color(0xFF8C48A0).copy(alpha = 0.30f)
}
