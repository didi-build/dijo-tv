package app.dijo.tv.data.update

import app.dijo.tv.core.model.UpdateStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant

/**
 * App updates as Settings and Home see them. The real engine (manifest check every 12 h, quiet
 * download, SHA-256 check, PackageInstaller) arrives in M5; screens depend only on this.
 */
interface Updates {
    val status: StateFlow<UpdateStatus>

    /** "Check for updates" in Settings. */
    suspend fun checkNow()

    /** "Install" in Settings, only offered in [UpdateStatus.ReadyToInstall]. */
    fun install()
}

/**
 * Until M5: there are no releases to find (the release pipeline is M6), so a check honestly reports
 * "up to date" and records when it ran. Nothing is downloaded or installed.
 */
class NoReleasesYet(private val clock: () -> Instant = Instant::now) : Updates {
    private val _status = MutableStateFlow<UpdateStatus>(UpdateStatus.UpToDate(lastChecked = null))
    override val status: StateFlow<UpdateStatus> = _status.asStateFlow()

    override suspend fun checkNow() {
        _status.value = UpdateStatus.UpToDate(lastChecked = clock())
    }

    override fun install() = Unit
}
