package app.dijo.tv.feature.home.music

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import kotlinx.coroutines.delay

/**
 * Plays a theme's clip from the app's assets on a loop (MediaPlayer loops an OGG Vorbis file without
 * a gap), at [MUSIC_VOLUME] of the TV's volume, with fades. It asks Android for audio focus, so it
 * stops when another app starts sound ([onOtherSound] true) and may start again when that app gives
 * the sound back after a short interruption ([onOtherSound] false). Main thread only.
 */
class ThemeMusicPlayer(private val context: Context) {
    var onOtherSound: (Boolean) -> Unit = {}

    private val audio = context.getSystemService(AudioManager::class.java)
    private var player: MediaPlayer? = null
    private var loaded: String? = null
    private var volume = 0f
    private var hasFocus = false

    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
        )
        // Paused rather than ducked under a notification sound or an assistant: it is only background.
        .setWillPauseWhenDucked(true)
        .setOnAudioFocusChangeListener { change ->
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> onOtherSound(false)
                else -> onOtherSound(true)
            }
        }
        .build()

    val isPlaying: Boolean get() = player?.isPlaying == true

    /** Another app playing sound right now. Asked only while this one is silent: its own sound counts too. */
    fun otherSoundPlaying(): Boolean = !isPlaying && audio.isMusicActive

    /** Starts [asset] (or carries on) and fades up to [MUSIC_VOLUME]. Cancelling stops the fade where it is. */
    suspend fun play(asset: String) {
        val p = prepared(asset)
        if (!hasFocus) {
            if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                onOtherSound(true)
                return
            }
            hasFocus = true
        }
        if (!p.isPlaying) p.start()
        fadeTo(MUSIC_VOLUME, FADE_IN_MS)
    }

    /** Fades out over [fadeMs] (0: at once), pauses, and gives the sound back to the TV. */
    suspend fun stop(fadeMs: Long) {
        if (isPlaying) fadeTo(0f, fadeMs)
        player?.takeIf { it.isPlaying }?.pause()
        setVolume(0f)
        if (hasFocus) {
            audio.abandonAudioFocusRequest(focus)
            hasFocus = false
        }
    }

    fun release() {
        player?.release()
        player = null
        loaded = null
        if (hasFocus) audio.abandonAudioFocusRequest(focus)
        hasFocus = false
    }

    private fun prepared(asset: String): MediaPlayer {
        player?.takeIf { loaded == asset }?.let { return it }
        player?.release()
        val p = MediaPlayer()
        p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        context.assets.openFd(asset).use { p.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
        p.isLooping = true
        p.prepare() // a 150 KB clip from the APK: quick enough here
        player = p
        loaded = asset
        volume = 0f
        p.setVolume(0f, 0f)
        return p
    }

    private suspend fun fadeTo(target: Float, ms: Long) {
        val start = volume
        val steps = (ms / STEP_MS).toInt().coerceAtLeast(1)
        for (i in 1..steps) {
            setVolume(start + (target - start) * i / steps)
            delay(STEP_MS)
        }
        setVolume(target)
    }

    private fun setVolume(v: Float) {
        volume = v
        player?.setVolume(v, v)
    }

    private companion object {
        const val STEP_MS = 50L
    }
}
