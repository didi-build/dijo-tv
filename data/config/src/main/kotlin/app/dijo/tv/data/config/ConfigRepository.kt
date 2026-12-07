package app.dijo.tv.data.config

import app.dijo.tv.core.model.config.ConfigParser
import app.dijo.tv.core.model.config.ConfigResult
import app.dijo.tv.core.model.config.DijoConfig
import app.dijo.tv.core.network.FetchResult
import app.dijo.tv.core.network.HttpFetcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant

/** Where the config on screen came from. */
enum class ConfigOrigin { BUILT_IN, CACHE, GITHUB }

/**
 * The config the app is using, plus what Settings › Network shows: when GitHub last answered
 * and the last problem, if any. [config] is always a valid config.
 */
data class ConfigState(
    val config: DijoConfig,
    val origin: ConfigOrigin,
    val lastSuccess: Instant? = null,
    val lastError: String? = null,
    /** False after a fetch that could not reach GitHub; null before the first fetch. Feeds Limited. */
    val githubReachable: Boolean? = null,
)

/** How one fetch went. A rejected config still means GitHub was reachable. */
sealed interface RefreshResult {
    data object Updated : RefreshResult
    data class Unreachable(val reason: String) : RefreshResult
    data class Rejected(val errors: List<String>) : RefreshResult
}

/**
 * Cache first, then GitHub (ARCHITECTURE.md 8.1). The first value is ready on construction, from the
 * cache or else the built-in config, so Home never waits on the network. A fetched config replaces it
 * only if it is valid ("last known good"); anything else keeps it and records why.
 */
class ConfigRepository(
    builtInText: String,
    private val cache: ConfigCache,
    private val fetcher: HttpFetcher,
    private val url: String,
    private val clock: () -> Instant = Instant::now,
) {
    private val mutex = Mutex()
    private var etag: String?
    private val _state: MutableStateFlow<ConfigState>
    val state: StateFlow<ConfigState>

    init {
        val cached = cache.read()
        val fromCache = cached?.let { (ConfigParser.parse(it.text) as? ConfigResult.Valid)?.config }
        // A cache that no longer parses (say, after an app downgrade) is ignored, and so is its ETag.
        etag = if (fromCache != null) cached.etag else null
        val initial = fromCache?.let { ConfigState(it, ConfigOrigin.CACHE) }
            ?: ConfigState(parseBuiltIn(builtInText), ConfigOrigin.BUILT_IN)
        _state = MutableStateFlow(initial)
        state = _state.asStateFlow()
    }

    /** Fetches now ("Sync now", app start, network back). */
    suspend fun refresh(): RefreshResult = mutex.withLock {
        val result = when (val fetched = fetcher.get(url, etag)) {
            is FetchResult.NotModified -> RefreshResult.Updated
            is FetchResult.Failed -> RefreshResult.Unreachable(fetched.reason)
            is FetchResult.Ok -> when (val parsed = ConfigParser.parse(fetched.body)) {
                is ConfigResult.Invalid -> RefreshResult.Rejected(parsed.errors)
                is ConfigResult.Valid -> {
                    cache.write(CachedConfig(fetched.body, fetched.etag))
                    etag = fetched.etag
                    _state.update { it.copy(config = parsed.config, origin = ConfigOrigin.GITHUB) }
                    RefreshResult.Updated
                }
            }
        }
        _state.update {
            when (result) {
                RefreshResult.Updated -> it.copy(lastSuccess = clock(), lastError = null, githubReachable = true)
                is RefreshResult.Unreachable ->
                    it.copy(lastError = "Could not reach GitHub (${result.reason})", githubReachable = false)
                is RefreshResult.Rejected ->
                    it.copy(lastError = "The config on GitHub has problems: ${result.errors.joinToString("; ")}", githubReachable = true)
            }
        }
        result
    }

    /** Fetches only if GitHub has not answered for [maxAge] (on every return to Home); null when skipped. */
    suspend fun refreshIfOlderThan(maxAge: Duration): RefreshResult? {
        val last = _state.value.lastSuccess
        return if (last != null && Duration.between(last, clock()) < maxAge) null else refresh()
    }

    companion object {
        /** The file the TV fetches: tv-config/config.json on main. */
        const val GITHUB_URL = "https://raw.githubusercontent.com/didi-build/dijo-tv/main/tv-config/config.json"

        /** CI checks the built-in file, so this failing means a broken build, not a bad day. */
        private fun parseBuiltIn(text: String): DijoConfig = when (val r = ConfigParser.parse(text)) {
            is ConfigResult.Valid -> r.config
            is ConfigResult.Invalid -> error("The built-in config is invalid: ${r.errors}")
        }
    }
}
