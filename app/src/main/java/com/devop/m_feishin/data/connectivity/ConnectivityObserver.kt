package com.devop.m_feishin.data.connectivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Emits whether the device currently has a usable internet connection.
 * Backed by [ConnectivityManager]'s default-network callback; emits the current
 * state immediately on collection, then on every change.
 */
@Singleton
class ConnectivityObserver @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)

    val isOnline: Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(true) }
            override fun onLost(network: Network) { trySend(isCurrentlyOnline()) }
            override fun onUnavailable() { trySend(false) }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }
        }
        trySend(isCurrentlyOnline())
        cm?.registerDefaultNetworkCallback(callback)
        awaitClose { cm?.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    private fun isCurrentlyOnline(): Boolean {
        val network = cm?.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * Coarse network classification used to tune buffering/prefetch aggressiveness.
     * Emits on every capability change. "Metered" covers cellular and explicitly
     * metered Wi-Fi — connections where prefetching aggressively wastes user data.
     */
    val networkStatus: Flow<NetworkStatus> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(statusFrom(caps))
            }
            override fun onAvailable(network: Network) { trySend(currentStatus()) }
            override fun onLost(network: Network) { trySend(currentStatus()) }
            override fun onUnavailable() { trySend(NetworkStatus.OFFLINE) }
        }
        trySend(currentStatus())
        cm?.registerDefaultNetworkCallback(callback)
        awaitClose { cm?.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    private fun currentStatus(): NetworkStatus {
        val network = cm?.activeNetwork ?: return NetworkStatus.OFFLINE
        val caps = cm.getNetworkCapabilities(network) ?: return NetworkStatus.OFFLINE
        return statusFrom(caps)
    }

    private fun statusFrom(caps: NetworkCapabilities): NetworkStatus {
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return NetworkStatus.OFFLINE
        val cellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        val unmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        return NetworkStatus(online = true, metered = cellular || !unmetered, cellular = cellular)
    }
}

/** Coarse classification of the active network for adaptive playback policy. */
data class NetworkStatus(
    val online: Boolean,
    val metered: Boolean,
    val cellular: Boolean,
) {
    companion object {
        val OFFLINE = NetworkStatus(online = false, metered = false, cellular = false)
    }
}
