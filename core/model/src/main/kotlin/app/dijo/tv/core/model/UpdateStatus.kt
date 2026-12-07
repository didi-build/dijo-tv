package app.dijo.tv.core.model

import java.time.Instant

/** Where an app update stands, as the Settings footer and the gear's dot show it (ARCHITECTURE.md 10). */
sealed interface UpdateStatus {
    /** Nothing newer. [lastChecked] is null before the first check. */
    data class UpToDate(val lastChecked: Instant?) : UpdateStatus

    /** A newer version is downloading quietly; [progress] is 0..1. Nothing for Kojo to do. */
    data class Downloading(val version: String, val progress: Float) : UpdateStatus

    /** Downloaded and verified: the gear's dot pulses and Settings shows Install. */
    data class ReadyToInstall(val version: String) : UpdateStatus
}
