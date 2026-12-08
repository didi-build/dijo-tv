package app.dijo.tv.data.weather

import app.dijo.tv.core.model.config.WeatherConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToLong

/** A point on the map. Only ever stored and sent rounded (see [rounded]). */
data class LatLon(val latitude: Double, val longitude: Double) {
    /** Two decimals: about 1 km. Enough for the weather, never a street. */
    fun rounded() = LatLon(latitude.round2(), longitude.round2())
}

private fun Double.round2() = (this * 100).roundToLong() / 100.0

/** Why the TV's location is not available. Each has its own fix in Settings. */
enum class LocationProblem { NO_PERMISSION, LOCATION_OFF, NO_FIX }

sealed interface LocationLookup {
    data class Found(val at: LatLon, val place: String? = null) : LocationLookup
    data class Failed(val problem: LocationProblem) : LocationLookup
}

/** Asks the TV where it is (`:system:location`, connected by the app). */
fun interface DeviceLocationSource {
    suspend fun lookup(): LocationLookup
}

/**
 * The "Use this TV's location" switch. [device] is the last location found (rounded), kept when a
 * later lookup fails, so the weather does not jump back to the config's place after one bad try.
 */
data class WeatherLocationState(
    val useDevice: Boolean = false,
    val device: LatLon? = null,
    /** The area's name for [device] ("High Park, Toronto"), when the TV could name it. */
    val place: String? = null,
    val locating: Boolean = false,
    val problem: LocationProblem? = null,
)

/**
 * Owns the switch and the TV's last location, saved across restarts. The weather follows
 * [effectiveWeather]: the TV's location when the switch is on and one is known, else the config's.
 */
class WeatherLocation(private val store: WeatherLocationStore, private val source: DeviceLocationSource) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow(store.read().let { WeatherLocationState(it.useDevice, it.device, it.place) })
    val state: StateFlow<WeatherLocationState> = _state.asStateFlow()

    /** The switch. Turning it on looks the TV up at once. */
    suspend fun setUseDevice(on: Boolean) {
        mutex.withLock {
            _state.update { it.copy(useDevice = on, problem = null) }
            save()
        }
        if (on) locate()
    }

    /** Looks the TV up again (app start, back from a settings page). Does nothing while the switch is off. */
    suspend fun locate() = mutex.withLock {
        if (!_state.value.useDevice) return@withLock
        _state.update { it.copy(locating = true) }
        when (val found = source.lookup()) {
            is LocationLookup.Found -> _state.update { it.copy(device = found.at.rounded(), place = found.place, locating = false, problem = null) }
            is LocationLookup.Failed -> _state.update { it.copy(locating = false, problem = found.problem) }
        }
        save()
    }

    private fun save() = _state.value.let { store.write(StoredLocation(it.useDevice, it.device, it.place)) }
}

/** What [WeatherLocationStore] keeps: the switch and the rounded location. */
data class StoredLocation(val useDevice: Boolean = false, val device: LatLon? = null, val place: String? = null)

/** The weather to fetch and show: the config's, with the TV's location in place of its own when on. */
fun effectiveWeather(config: WeatherConfig, location: WeatherLocationState): WeatherConfig {
    val device = location.device?.takeIf { location.useDevice } ?: return config
    val at = device.rounded()
    return config.copy(latitude = at.latitude, longitude = at.longitude, label = location.place ?: NEAR_THIS_TV)
}

const val NEAR_THIS_TV = "Near this TV"
