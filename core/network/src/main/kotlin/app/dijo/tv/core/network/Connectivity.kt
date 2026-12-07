package app.dijo.tv.core.network

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** ARCHITECTURE.md 9.1. Only [OFFLINE] shows on Home (the pill); [LIMITED] shows in Settings › Network. */
enum class Connectivity {
    /** A validated network, and the last call to GitHub worked (or none has failed yet). */
    ONLINE,

    /** The network is up but GitHub is unreachable or erroring. Apps and Cast are unaffected. */
    LIMITED,

    /** Android reports no validated network. */
    OFFLINE,
}

fun connectivityOf(networkUp: Boolean, githubReachable: Boolean): Connectivity = when {
    !networkUp -> Connectivity.OFFLINE
    !githubReachable -> Connectivity.LIMITED
    else -> Connectivity.ONLINE
}

/** Android's view of the network combined with the outcome of the last fetch. */
fun connectivityFlow(networkUp: Flow<Boolean>, githubReachable: Flow<Boolean>): Flow<Connectivity> =
    combine(networkUp, githubReachable, ::connectivityOf).distinctUntilChanged()
