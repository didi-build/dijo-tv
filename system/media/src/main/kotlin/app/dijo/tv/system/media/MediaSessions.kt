package app.dijo.tv.system.media

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

/** What other apps are playing, and simple control over them. */
interface MediaSessions {
    /** Whether the TV owner has given dijo-tv notification access, without which nothing is shared. */
    fun allowed(): Boolean

    fun read(): NowPlaying

    /** Sends play or pause to the first session from [packagePrefix]. False when there is none. */
    fun play(packagePrefix: String, play: Boolean): Boolean

    /** Opens the TV's notification access settings. False when this TV has no such page. */
    fun openAccessSettings(): Boolean

    /** Opens Spotify on [playlistId]. False when no app opens Spotify links. */
    fun openSpotifyPlaylist(playlistId: String): Boolean

    /** The adb command that gives notification access when the TV's settings have no page for it. */
    val grantCommand: String
}

sealed interface NowPlaying {
    data object NotAllowed : NowPlaying
    data class Failed(val reason: String) : NowPlaying
    data class Read(val sessions: List<Session>) : NowPlaying
}

enum class PlayState { PLAYING, PAUSED, STOPPED, BUFFERING, OTHER }

data class Session(
    val packageName: String,
    val state: PlayState,
    val title: String?,
    val artist: String?,
    val hasArt: Boolean,
)

/** Spotify's apps (TV and phone) all start with this. */
const val SPOTIFY = "com.spotify"

/** The probe's test playlist (Spotify's "Today's Top Hits"); the real default is picked later. */
const val TEST_PLAYLIST = "37i9dQZF1DXcBWIGoYBM5M"

/** What OK on the Spotify probe does next, given what dijo-tv can see. */
enum class ProbeStep { ALLOW, OPEN_PLAYLIST, PLAY, PAUSE }

fun probeStep(now: NowPlaying): ProbeStep {
    val spotify = (now as? NowPlaying.Read)?.sessions?.firstOrNull { it.packageName.startsWith(SPOTIFY) }
    return when {
        now !is NowPlaying.Read -> ProbeStep.ALLOW
        spotify == null -> ProbeStep.OPEN_PLAYLIST
        spotify.state == PlayState.PLAYING || spotify.state == PlayState.BUFFERING -> ProbeStep.PAUSE
        else -> ProbeStep.PLAY
    }
}

class AndroidMediaSessions(private val context: Context) : MediaSessions {
    private val listener = ComponentName(context, NowPlayingListener::class.java)

    override val grantCommand: String =
        "adb shell cmd notification allow_listener ${listener.flattenToString()}"

    override fun allowed(): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    override fun read(): NowPlaying {
        if (!allowed()) return NowPlaying.NotAllowed
        return try {
            NowPlaying.Read(controllers().map(::session))
        } catch (e: SecurityException) {
            NowPlaying.Failed(e.javaClass.simpleName)
        }
    }

    override fun play(packagePrefix: String, play: Boolean): Boolean {
        if (!allowed()) return false
        val controller = try {
            controllers().firstOrNull { it.packageName.startsWith(packagePrefix) }
        } catch (_: SecurityException) {
            null
        } ?: return false
        if (play) controller.transportControls.play() else controller.transportControls.pause()
        return true
    }

    override fun openAccessSettings(): Boolean =
        start(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))

    override fun openSpotifyPlaylist(playlistId: String): Boolean =
        start(Intent(Intent.ACTION_VIEW, Uri.parse("spotify:playlist:$playlistId"))) ||
            start(Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/playlist/$playlistId")).setPackage(SPOTIFY_TV))

    private fun controllers(): List<MediaController> =
        context.getSystemService(MediaSessionManager::class.java).getActiveSessions(listener)

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    private fun session(c: MediaController): Session {
        val m = c.metadata
        return Session(
            packageName = c.packageName,
            state = when (c.playbackState?.state) {
                PlaybackState.STATE_PLAYING -> PlayState.PLAYING
                PlaybackState.STATE_PAUSED -> PlayState.PAUSED
                PlaybackState.STATE_STOPPED, PlaybackState.STATE_NONE, null -> PlayState.STOPPED
                PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING -> PlayState.BUFFERING
                else -> PlayState.OTHER
            },
            title = m?.text(MediaMetadata.METADATA_KEY_TITLE) ?: m?.text(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            artist = m?.text(MediaMetadata.METADATA_KEY_ARTIST) ?: m?.text(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE),
            hasArt = m != null && (
                ART_BITMAPS.any { m.getBitmap(it) != null } || ART_URIS.any { !m.getString(it).isNullOrBlank() }
                ),
        )
    }

    private fun MediaMetadata.text(key: String): String? = getString(key)?.takeIf { it.isNotBlank() }

    private companion object {
        const val SPOTIFY_TV = "com.spotify.tv.android"
        val ART_BITMAPS = listOf(MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val ART_URIS = listOf(MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
    }
}
