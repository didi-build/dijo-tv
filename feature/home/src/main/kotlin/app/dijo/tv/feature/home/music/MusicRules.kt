package app.dijo.tv.feature.home.music

import app.dijo.tv.core.model.HomeTheme

/** Whether the theme music plays, and if not, why (Developer mode shows it). */
enum class MusicStatus {
    PLAYING,

    /** The music button is off (the default). */
    SWITCHED_OFF,

    /** This theme has no music (Default): no button either. */
    NO_MUSIC,

    /** Home is not on screen: an app or input is open, a phone is casting, or the screen is off. */
    AWAY,

    /** Something else is playing sound: the music never competes with it. */
    OTHER_SOUND,
}

/** The theme's music clip in the app's assets, or null for a theme without music. One clip per theme. */
fun HomeTheme.musicAsset(): String? = when (this) {
    HomeTheme.LOFI -> "music/lofi.ogg"
    HomeTheme.DEFAULT -> null
}

/**
 * The playback rules (decided Dec 9), in order: the theme must have music, the button must be on,
 * Home must be on screen (Settings or All apps open over it still counts), and nothing else may be
 * playing.
 */
fun musicStatus(themeHasMusic: Boolean, switchedOn: Boolean, onHome: Boolean, otherSound: Boolean): MusicStatus = when {
    !themeHasMusic -> MusicStatus.NO_MUSIC
    !switchedOn -> MusicStatus.SWITCHED_OFF
    !onHome -> MusicStatus.AWAY
    otherSound -> MusicStatus.OTHER_SOUND
    else -> MusicStatus.PLAYING
}

/**
 * Volume as a share of the TV's own: about an eighth, so it stays background and the remote still sets
 * it. (A third until Dec 11, when it was a bit loud on Kojo's TV; then a fifth, still too loud.)
 */
const val MUSIC_VOLUME = 0.12f

/** Fade in when the music starts; fade out when it stops (an app opens, the button goes off). None inside the loop. */
const val FADE_IN_MS = 3_000L
const val FADE_OUT_MS = 1_000L
