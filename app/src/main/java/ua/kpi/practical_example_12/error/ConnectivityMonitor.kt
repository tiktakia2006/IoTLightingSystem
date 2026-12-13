package ua.kpi.practical_example_12.error

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import ua.kpi.practical_example_10.network.fake.FakeLightingServer

interface ConnectivityMonitor {
    val isOnline: StateFlow<Boolean>
}

class FixedConnectivityMonitor(initial: Boolean = true) : ConnectivityMonitor {
    private val state = MutableStateFlow(initial)
    override val isOnline: StateFlow<Boolean> = state.asStateFlow()

    fun set(value: Boolean) {
        state.value = value
    }
}

class AndroidConnectivityMonitor(context: Context) : ConnectivityMonitor {

    private val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java)
    private val state = MutableStateFlow(currentlyOnline())

    override val isOnline: StateFlow<Boolean> = state.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) {
            state.value = false
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            state.value = hasValidatedInternet(networkCapabilities)
        }
    }

    init {
        try {
            manager?.registerDefaultNetworkCallback(callback)
        } catch (e: RuntimeException) {
            state.value = true
        }
    }

    private fun currentlyOnline(): Boolean {
        val active = manager?.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(active) ?: return false
        return hasValidatedInternet(capabilities)
    }
}

fun hasValidatedInternet(capabilities: NetworkCapabilities): Boolean =
    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

class SimulatedConnectivity(
    device: ConnectivityMonitor,
    server: FakeLightingServer,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) : ConnectivityMonitor {
    override val isOnline: StateFlow<Boolean> = combine(device.isOnline, server.mode) { deviceOnline, mode ->
        effectiveOnline(deviceOnline, mode)
    }.stateIn(scope, SharingStarted.Eagerly, effectiveOnline(device.isOnline.value, server.mode.value))
}
