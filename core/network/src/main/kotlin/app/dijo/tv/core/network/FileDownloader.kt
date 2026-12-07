package app.dijo.tv.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/** Large downloads (the update APK) streamed to a file. An interface so callers are tested with fakes. */
interface FileDownloader {
    /**
     * Downloads [url] into [into], replacing it, and reports progress 0..1 when the size is known.
     * Returns null on success, else why it failed; a failed download leaves no file behind.
     */
    suspend fun download(url: String, into: File, onProgress: (Float) -> Unit = {}): String?
}

class OkHttpFileDownloader(private val client: OkHttpClient = defaultClient()) : FileDownloader {
    override suspend fun download(url: String, into: File, onProgress: (Float) -> Unit): String? = withContext(Dispatchers.IO) {
        val request = try {
            Request.Builder().url(url).build()
        } catch (e: IllegalArgumentException) {
            return@withContext "Bad URL: $url"
        }
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body
                if (!response.isSuccessful || body == null) return@withContext "HTTP ${response.code}"
                val total = body.contentLength()
                into.parentFile?.mkdirs()
                into.outputStream().use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(BUFFER)
                        var done = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            done += n
                            if (total > 0) onProgress((done.toFloat() / total).coerceAtMost(1f))
                        }
                    }
                }
            }
            null
        } catch (e: IOException) {
            into.delete()
            e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")
        } catch (e: kotlinx.coroutines.CancellationException) {
            into.delete()
            throw e
        }
    }

    companion object {
        private const val BUFFER = 64 * 1024

        /** No overall time limit (an APK takes a while on slow Wi-Fi), but a stalled connection fails. */
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
