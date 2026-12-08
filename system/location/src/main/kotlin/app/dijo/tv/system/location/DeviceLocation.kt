package app.dijo.tv.system.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/** What asking the TV for its location gave. */
sealed interface DeviceFix {
    /** [place] names the area ("High Park, Toronto"); null when the TV cannot name it. */
    data class Found(val latitude: Double, val longitude: Double, val place: String? = null) : DeviceFix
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
            fix?.let { DeviceFix.Found(it.latitude, it.longitude, placeName(rounded(it.latitude), rounded(it.longitude))) } ?: DeviceFix.NoFix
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

    /** The area's name from Android's Geocoder, asked with the rounded location only. */
    private suspend fun placeName(latitude: Double, longitude: Double): String? {
        if (!Geocoder.isPresent()) return null
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                Geocoder(app, Locale.getDefault()).getFromLocation(
                    latitude,
                    longitude,
                    1,
                    object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            val a = addresses.firstOrNull()
                            cont.resume(a?.let { placeLabel(it.subLocality, it.locality, it.adminArea) })
                        }

                        override fun onError(errorMessage: String?) = cont.resume(null)
                    },
                )
            }
        }
    }

    private fun rounded(degrees: Double) = Math.round(degrees * 100) / 100.0

    private fun Location.ageMs() = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000

    private companion object {
        /** Fused (Google's, best) first, then plain network location. A TV has no GPS. */
        val PROVIDERS = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
        const val RECENT_MS = 6 * 60 * 60 * 1000L
    }
}

/**
 * "High Park, Toronto": the neighbourhood and the city when both are known and differ, else whichever
 * is known, else the province. Never a street or number.
 */
fun placeLabel(neighbourhood: String?, city: String?, region: String?): String? {
    val n = neighbourhood?.trim()?.takeIf { it.isNotEmpty() }
    val c = city?.trim()?.takeIf { it.isNotEmpty() }
    return when {
        n != null && c != null -> if (n.equals(c, ignoreCase = true)) c else "$n, $c"
        n != null -> n
        c != null -> c
        else -> region?.trim()?.takeIf { it.isNotEmpty() }
    }
}
