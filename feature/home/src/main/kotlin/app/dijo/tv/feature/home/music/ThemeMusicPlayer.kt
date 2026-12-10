package app.dijo.tv.feature.home.music

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.concurrent.thread

/**
 * Plays a theme's clip from the app's assets on a loop, at [MUSIC_VOLUME] of the TV's volume, with fades. It asks Android for audio focus, so it
 * stops when another app starts sound ([onOtherSound] true) and may start again when that app gives
 * the sound back after a short interruption ([onOtherSound] false). Main thread only.
 *
 * The loop has no gap: the clip is decoded into memory once and fed to an [AudioTrack] by a small
 * thread that wraps from its last sample straight to its first ([LoopFeed]). MediaPlayer's own
 * looping restarted the file and left a short silence at the join on Kojo's TV (Dec 10).
 */
class ThemeMusicPlayer(private val context: Context) {
    var onOtherSound: (Boolean) -> Unit = {}

    private val audio = context.getSystemService(AudioManager::class.java)
    private var track: AudioTrack? = null
    private var feeder: Thread? = null
    @Volatile private var feeding = false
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

    val isPlaying: Boolean get() = track?.playState == AudioTrack.PLAYSTATE_PLAYING

    /** Another app playing sound right now. Asked only while this one is silent: its own sound counts too. */
    fun otherSoundPlaying(): Boolean = !isPlaying && audio.isMusicActive

    /** Starts [asset] (or carries on) and fades up to [MUSIC_VOLUME]. Cancelling stops the fade where it is. */
    suspend fun play(asset: String) {
        val t = prepared(asset)
        if (!hasFocus) {
            if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                onOtherSound(true)
                return
            }
            hasFocus = true
        }
        if (!isPlaying) t.play()
        fadeTo(MUSIC_VOLUME, FADE_IN_MS)
    }

    /** Fades out over [fadeMs] (0: at once), pauses, and gives the sound back to the TV. */
    suspend fun stop(fadeMs: Long) {
        if (isPlaying) fadeTo(0f, fadeMs)
        if (isPlaying) track?.pause()
        setVolume(0f)
        if (hasFocus) {
            audio.abandonAudioFocusRequest(focus)
            hasFocus = false
        }
    }

    fun release() {
        stopFeeding()
        loaded = null
        if (hasFocus) audio.abandonAudioFocusRequest(focus)
        hasFocus = false
    }

    private suspend fun prepared(asset: String): AudioTrack {
        track?.takeIf { loaded == asset }?.let { return it }
        stopFeeding()
        val clip = withContext(Dispatchers.Default) { ClipDecoder.decode(context.assets, asset) }
        val channelMask = if (clip.channels == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
        val format = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(clip.sampleRate).setChannelMask(channelMask).build()
        val quarterSecond = clip.sampleRate * clip.channels * 2 / 4
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(maxOf(quarterSecond, AudioTrack.getMinBufferSize(clip.sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT)))
            .build()
        t.setVolume(0f)
        volume = 0f
        track = t
        loaded = asset
        feeding = true
        val feed = LoopFeed(clip.samples)
        // 50 ms at a time; while paused the track's buffer fills and the write simply waits.
        val chunk = ShortArray(clip.sampleRate * clip.channels / 20)
        feeder = thread(name = "theme-music", isDaemon = true) {
            while (feeding) {
                feed.fill(chunk)
                var at = 0
                while (feeding && at < chunk.size) {
                    val n = t.write(chunk, at, chunk.size - at, AudioTrack.WRITE_BLOCKING)
                    if (n < 0) feeding = false else at += n
                }
            }
        }
        return t
    }

    private fun stopFeeding() {
        feeding = false
        track?.run {
            pause()
            flush()
            stop() // wakes the feeder if it is waiting on a full buffer
        }
        feeder?.join(JOIN_MS)
        track?.release()
        track = null
        feeder = null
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
        track?.setVolume(v)
    }

    private companion object {
        const val STEP_MS = 50L
        const val JOIN_MS = 500L
    }
}
