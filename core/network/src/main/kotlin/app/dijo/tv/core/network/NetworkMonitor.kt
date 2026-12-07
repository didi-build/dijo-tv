package app.dijo.tv.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant

/** What the TV is connected through, for Settings › Network ("Wi-Fi", "Ethernet"). */
enum class NetworkKind { WIFI, ETHERNET, OTHER, NONE }

/** Whether Android reports a validated internet connection. An interface so callers are tested with fakes. */
interface NetworkMonitor {
    val networkUp: StateFlow<Boolean>
    val kind: StateFlow<NetworkKind>

    /** When the connection was lost; null while connected, or if it was never up since the app started. */
    val offlineSince: StateFlow<Instant?>
}

/**
 * When the connection counts as lost: the moment it goes from up to down. Staying down keeps the
 * first time; coming back clears it. Pure, so the rule is tested without a network.
 */
fun offlineSinceAfter(previous: Instant?, wasUp: Boolean, isUp: Boolean, now: Instant): Instant? = when {
    isUp -> null
    wasUp -> now
    else -> previous
}

/**
 * Follows the default network through ConnectivityManager callbacks. Lives as long as the process
 * (one instance, held by the app), so the callback is never unregistered.
 */
class AndroidNetworkMonitor(context: Context, private val clock: () -> Instant = Instant::now) : NetworkMonitor {
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    private val initial = manager.activeNetwork?.let(manager::getNetworkCapabilities)
    private val up = MutableStateFlow(initial.isValidated())
    private val kindState = MutableStateFlow(initial.kind())
    private val offline = MutableStateFlow<Instant?>(null)
    override val networkUp: StateFlow<Boolean> = up.asStateFlow()
    override val kind: StateFlow<NetworkKind> = kindState.asStateFlow()
    override val offlineSince: StateFlow<Instant?> = offline.asStateFlow()

    init {
        manager.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    update(capabilities.isValidated(), capabilities.kind())
                }

                override fun onLost(network: Network) {
                    update(false, NetworkKind.NONE)
                }
            },
        )
    }

    private fun update(isUp: Boolean, kind: NetworkKind) {
        offline.value = offlineSinceAfter(offline.value, up.value, isUp, clock())
        kindState.value = kind
        up.value = isUp
    }

    private fun NetworkCapabilities?.isValidated(): Boolean =
        this != null &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    private fun NetworkCapabilities?.kind(): NetworkKind = when {
        this == null -> NetworkKind.NONE
        hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkKind.WIFI
        hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkKind.ETHERNET
        else -> NetworkKind.OTHER
    }
}
