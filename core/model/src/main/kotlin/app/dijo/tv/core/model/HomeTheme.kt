package app.dijo.tv.core.model

/** How Home looks behind the clock and favorites. Picked in Settings and saved on the TV (M8 step 4). */
enum class HomeTheme {
    /** The drifting orbs: built into the app and used until Kojo picks something else. */
    DEFAULT,

    /** The cozy room whose window follows the real time of day and weather. */
    LOFI,
}
