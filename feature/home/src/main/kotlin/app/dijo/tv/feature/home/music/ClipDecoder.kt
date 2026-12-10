package app.dijo.tv.feature.home.music

import android.content.res.AssetManager
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteOrder
import kotlin.math.roundToLong

/** A clip decoded to 16-bit PCM: [samples] interleaved across [channels], at [sampleRate]. */
class PcmClip(val samples: ShortArray, val sampleRate: Int, val channels: Int)

/**
 * Decodes a theme's clip from the app's assets into memory once (Lo-fi's 12.5 s stereo clip is about
 * 2.2 MB), so it can be looped sample by sample. Trimmed to the length the file declares, so any
 * decoder padding at the end cannot put a gap in the loop. Slow work: call off the main thread.
 */
object ClipDecoder {
    fun decode(assets: AssetManager, asset: String): PcmClip {
        val extractor = MediaExtractor()
        assets.openFd(asset).use { extractor.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
        try {
            val track = (0 until extractor.trackCount).first { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(format, null, null, 0)
            codec.start()
            try {
                val out = ShortList()
                var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                while (true) {
                    if (!inputDone) {
                        val i = codec.dequeueInputBuffer(TIMEOUT_US)
                        if (i >= 0) {
                            val n = extractor.readSampleData(codec.getInputBuffer(i)!!, 0)
                            if (n < 0) {
                                codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(i, 0, n, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val o = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                    when {
                        o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> codec.outputFormat.let {
                            rate = it.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            channels = it.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        o >= 0 -> {
                            val buffer = codec.getOutputBuffer(o)!!.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            buffer.position(info.offset / 2)
                            buffer.limit((info.offset + info.size) / 2)
                            out.add(buffer)
                            codec.releaseOutputBuffer(o, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                        }
                    }
                }
                val declared = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else null
                val frames = declared?.let { (it * rate / 1_000_000.0).roundToLong().toInt() }
                return PcmClip(out.toArray(maxLength = frames?.times(channels)), rate, channels)
            } finally {
                codec.stop()
                codec.release()
            }
        } finally {
            extractor.release()
        }
    }

    private const val TIMEOUT_US = 10_000L
}

/** A growable array of samples, without boxing. */
private class ShortList {
    private var data = ShortArray(1 shl 16)
    private var size = 0

    fun add(from: java.nio.ShortBuffer) {
        val n = from.remaining()
        if (size + n > data.size) data = data.copyOf(maxOf(data.size * 2, size + n))
        from.get(data, size, n)
        size += n
    }

    fun toArray(maxLength: Int?): ShortArray = data.copyOf(if (maxLength != null) minOf(size, maxLength) else size)
}
