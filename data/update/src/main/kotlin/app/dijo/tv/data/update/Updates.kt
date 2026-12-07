package app.dijo.tv.data.update

import app.dijo.tv.core.model.UpdateStatus
import kotlinx.coroutines.flow.StateFlow

/** App updates as Settings and Home see them (ARCHITECTURE.md 10). The engine is [UpdateEngine]. */
interface Updates {
    val status: StateFlow<UpdateStatus>

    /** "Check for updates" in Settings. */
    suspend fun checkNow()

    /** "Install" in Settings, only offered in [UpdateStatus.ReadyToInstall]. */
    suspend fun install()
}
