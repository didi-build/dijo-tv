package app.dijo.tv.core.designsystem

/** Corner radii and sizes from the canvas, in canvas pixels (see [cdp]). */
object DijoMetrics {
    const val TILE_RADIUS = 14
    const val CARD_RADIUS = 18
    const val DIALOG_RADIUS = 24
    const val ROUND_BUTTON = 56

    const val TILE_WIDTH = 220
    const val TILE_HEIGHT = 124
    const val TILE_WIDTH_FOCUSED = 236
    const val TILE_HEIGHT_FOCUSED = 133

    const val TILE_WIDTH_HELD = 248
    const val TILE_HEIGHT_HELD = 140

    const val SCREEN_PADDING_H = 64
    const val FAVORITES_BOTTOM = 56
    const val SHEET_WIDTH = 580

    /** Focus: 3 px white border and the tile grows from 220 to 236 wide. */
    const val FOCUS_BORDER = 3
    const val FOCUS_SCALE = TILE_WIDTH_FOCUSED.toFloat() / TILE_WIDTH
}
