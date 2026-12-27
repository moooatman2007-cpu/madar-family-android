package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide network signal. WorkManager remains the durable sync mechanism; this monitor
 * triggers an immediate refresh when the foreground app observes connectivity returning.
 */
object MadarNetworkMonitor {
    private val _isOnline = MutableStateFlow<Boolean?>(null)
    val isOnline: StateFlow<Boolean?> = _isOnline.asStateFlow()

    @Volatile
    private var initialized = false

    @Volatile
    private var connectivityManager: ConnectivityManager? = null

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            updateFromActiveNetwork()
        }

        override fun onLost(network: Network) {
            updateFromActiveNetwork()
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            updateFromActiveNetwork()
        }
    }

    /** Test seam for deterministic offline-to-online Compose regression coverage. */
    internal fun setOnlineForTest(value: Boolean?) {
        _isOnline.value = value
    }

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val manager = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE)
                as ConnectivityManager
            connectivityManager = manager
            appContext = context.applicationContext
            updateFromActiveNetwork()
            runCatching {
                manager.registerNetworkCallback(
                    NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build(),
                    callback,
                )
            }
            initialized = true
        }
    }

    private fun updateFromActiveNetwork() {
        val manager = connectivityManager ?: return
        val active = manager.activeNetwork
        val capabilities = active?.let(manager::getNetworkCapabilities)
        val online = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val wasOnline = _isOnline.value
        _isOnline.value = online
        if (online && wasOnline == false) {
            // WorkManager queues this with CONNECTED constraints; it survives process death.
            runCatching {
                appContext?.let(MadarOfflineSyncScheduler::requestImmediateRefresh)
            }
        }
    }

    @Volatile
    private var appContext: Context? = null
}
