package com.example.ads

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AdNetworkState(
    val isOnline: Boolean = true,
    val isValidated: Boolean = true,
    val isCaptivePortal: Boolean = false,
    val transport: String = "UNKNOWN"
) {
    val isUsableForAds: Boolean
        get() = isOnline && !isCaptivePortal
}

/**
 * Process-level ConnectivityManager monitor handling Wi-Fi, Cellular, VPN,
 * captive portals, and network switches without callback storms.
 */
class AdNetworkMonitor(context: Context) {
    private val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val _state = MutableStateFlow(evaluateCurrentNetwork())
    val state: StateFlow<AdNetworkState> = _state.asStateFlow()

    private var registered = false
    private val listeners = mutableSetOf<(AdNetworkState) -> Unit>()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { refresh() }
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) { refresh() }
        override fun onLost(network: Network) { refresh() }
        override fun onUnavailable() { refresh() }
    }

    fun register() {
        if (registered || cm == null) return
        try {
            cm.registerDefaultNetworkCallback(callback)
            registered = true
            refresh()
        } catch (_: Exception) {
        }
    }

    fun unregister() {
        if (!registered || cm == null) return
        try {
            cm.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        }
        registered = false
    }

    fun addUsableListener(listener: (AdNetworkState) -> Unit) {
        synchronized(listeners) { listeners.add(listener) }
    }

    fun removeUsableListener(listener: (AdNetworkState) -> Unit) {
        synchronized(listeners) { listeners.remove(listener) }
    }

    fun refresh(): AdNetworkState {
        val prev = _state.value
        val next = evaluateCurrentNetwork()
        if (next != prev) {
            _state.value = next
            AdDiagnostics.logNetworkChange(next)
            if (next.isUsableForAds && (!prev.isUsableForAds || prev.transport != next.transport)) {
                val snapshot = synchronized(listeners) { listeners.toList() }
                snapshot.forEach { it.invoke(next) }
            }
        }
        return next
    }

    internal fun evaluateCurrentNetwork(): AdNetworkState {
        val manager = cm ?: return AdNetworkState()
        val active = manager.activeNetwork ?: return AdNetworkState(
            isOnline = false,
            isValidated = false,
            isCaptivePortal = false,
            transport = "NONE"
        )
        val caps = manager.getNetworkCapabilities(active) ?: return AdNetworkState(
            isOnline = false,
            isValidated = false,
            isCaptivePortal = false,
            transport = "NONE"
        )
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val captivePortal = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELLULAR"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET"
            else -> "OTHER"
        }
        return AdNetworkState(
            isOnline = hasInternet,
            isValidated = validated,
            isCaptivePortal = captivePortal,
            transport = transport
        )
    }
}
