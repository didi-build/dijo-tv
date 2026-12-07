package app.dijo.tv.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** The result of one conditional GET. Never throws: every failure is a [Failed] with a reason. */
sealed interface FetchResult {
    data class Ok(val body: String, val etag: String?) : FetchResult
    /** The server's copy matches [etag] sent with the request (HTTP 304). */
    data object NotModified : FetchResult
    /** [httpCode] is set when the server answered with an error status, null for network failures. */
    data class Failed(val reason: String, val httpCode: Int? = null) : FetchResult
}

/** Small text downloads (config, weather) with ETag support. An interface so callers are tested with fakes. */
interface HttpFetcher {
    suspend fun get(url: String, etag: String? = null): FetchResult
}

class OkHttpFetcher(private val client: OkHttpClient = defaultClient()) : HttpFetcher {
    override suspend fun get(url: String, etag: String?): FetchResult = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).apply { etag?.let { header("If-None-Match", it) } }.build()
        try {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == HTTP_NOT_MODIFIED -> FetchResult.NotModified
                    response.isSuccessful -> FetchResult.Ok(response.body?.string().orEmpty(), response.header("ETag"))
                    else -> FetchResult.Failed("HTTP ${response.code}", response.code)
                }
            }
        } catch (e: IOException) {
            FetchResult.Failed(e.javaClass.simpleName + (e.message?.let { ": $it" } ?: ""))
        } catch (e: IllegalArgumentException) {
            FetchResult.Failed("Bad URL: $url")
        }
    }

    companion object {
        private const val HTTP_NOT_MODIFIED = 304

        /**
         * Short timeouts (ARCHITECTURE.md 9.3): the TV shows cached data meanwhile, so a slow network
         * should fail fast and retry.
         */
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
