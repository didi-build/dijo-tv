package app.dijo.tv.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether Android reports a validated internet connection. An interface so callers are tested with fakes. */
interface NetworkMonitor {
    val networkUp: StateFlow<Boolean>
}

/**
 * Follows the default network through ConnectivityManager callbacks. Lives as long as the process
 * (one instance, held by the app), so the callback is never unregistered.
 */
class AndroidNetworkMonitor(context: Context) : NetworkMonitor {
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    private val state = MutableStateFlow(manager.activeNetwork?.let(manager::getNetworkCapabilities).isValidated())
    override val networkUp: StateFlow<Boolean> = state.asStateFlow()

    init {
        manager.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    state.value = capabilities.isValidated()
                }

                override fun onLost(network: Network) {
                    state.value = false
                }
            },
        )
    }

    private fun NetworkCapabilities?.isValidated(): Boolean =
        this != null &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
