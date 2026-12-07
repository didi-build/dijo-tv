package app.dijo.tv.data.favorites

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Apps Kojo opened from dijo-tv, most recent first: the Recent section of All apps. */
interface RecentApps {
    val recent: StateFlow<List<String>>

    fun recordLaunch(packageName: String)
}

/** Kept in memory: Recent starts empty after a restart until persistence lands with Edit favorites. */
class InMemoryRecentApps(private val limit: Int = 12) : RecentApps {
    private val state = MutableStateFlow(emptyList<String>())
    override val recent: StateFlow<List<String>> = state.asStateFlow()

    override fun recordLaunch(packageName: String) = state.update { current ->
        (listOf(packageName) + current.filterNot { it == packageName }).take(limit)
    }
}
