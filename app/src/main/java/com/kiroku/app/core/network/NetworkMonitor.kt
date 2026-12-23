package com.kiroku.app.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

interface NetworkMonitor {
    /** Emits the current state as soon as it is collected, and then every change. */
    val isOnline: Flow<Boolean>
}

class AndroidNetworkMonitor(
    context: Context,
) : NetworkMonitor {
    private val connectivityManager =
        context.getSystemService(ConnectivityManager::class.java)

    override val isOnline: Flow<Boolean> =
        callbackFlow {
            // The platform documents that ConnectivityManager must not be queried
            // synchronously from inside these callbacks because its answer can be
            // stale. Tracking the networks reported by the callbacks themselves
            // avoids reporting "online" for a network that was just lost.
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    private val internetNetworks = mutableSetOf<Network>()

                    override fun onAvailable(network: Network) {
                        internetNetworks += network
                        trySend(true)
                    }

                    override fun onLost(network: Network) {
                        internetNetworks -= network
                        trySend(internetNetworks.isNotEmpty())
                    }
                }

            trySend(connectivityManager.isCurrentlyOnline())
            connectivityManager.registerNetworkCallback(
                NetworkRequest
                    .Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build(),
                callback,
            )
            awaitClose { connectivityManager.unregisterNetworkCallback(callback) }
        }.conflate()
            .distinctUntilChanged()

    private fun ConnectivityManager.isCurrentlyOnline(): Boolean = getNetworkCapabilities(activeNetwork)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}
