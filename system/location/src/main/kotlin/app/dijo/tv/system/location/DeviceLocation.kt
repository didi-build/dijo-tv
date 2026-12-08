package app.dijo.tv.system.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** What asking the TV for its location gave. */
sealed interface DeviceFix {
    data class Found(val latitude: Double, val longitude: Double) : DeviceFix
    data object NoPermission : DeviceFix
    /** Location is turned off for the whole TV (Settings › Privacy › Location). */
    data object LocationOff : DeviceFix
    data object NoFix : DeviceFix
}

/**
 * The TV's approximate location from Android's location services (Wi-Fi based on Google TV).
 * A recent known location is used as is; otherwise one fresh fix is asked for, with a time limit.
 */
class AndroidDeviceLocation(context: Context, private val timeoutMs: Long = 20_000) {
    private val app = context.applicationContext

    fun hasPermission(): Boolean =
        app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    // Every call below runs only after hasPermission() is checked; a revoke mid-call is caught.
    @SuppressLint("MissingPermission")
    suspend fun approximate(): DeviceFix {
        if (!hasPermission()) return DeviceFix.NoPermission
        val manager = app.getSystemService(LocationManager::class.java) ?: return DeviceFix.NoFix
        if (!manager.isLocationEnabled) return DeviceFix.LocationOff
        val providers = PROVIDERS.filter { it in manager.allProviders }
        return try {
            val known = providers.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.elapsedRealtimeNanos }
            val fix = known?.takeIf { it.ageMs() <= RECENT_MS }
                ?: providers.firstNotNullOfOrNull { fresh(manager, it) }
                ?: known
            fix?.let { DeviceFix.Found(it.latitude, it.longitude) } ?: DeviceFix.NoFix
        } catch (e: SecurityException) { // Permission taken away while looking.
            DeviceFix.NoPermission
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fresh(manager: LocationManager, provider: String): Location? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            manager.getCurrentLocation(provider, signal, app.mainExecutor) { cont.resume(it) }
            cont.invokeOnCancellation { signal.cancel() }
        }
    }

    private fun Location.ageMs() = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000

    private companion object {
        /** Fused (Google's, best) first, then plain network location. A TV has no GPS. */
        val PROVIDERS = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
        const val RECENT_MS = 6 * 60 * 60 * 1000L
    }
}
