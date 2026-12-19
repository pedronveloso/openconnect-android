package net.openconnect_vpn.android.ui.direct

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.core.OpenConnectManagementThread
import net.openconnect_vpn.android.core.OpenVpnService
import net.openconnect_vpn.android.core.ProfileManager
import net.openconnect_vpn.android.core.VPNConnector
import net.openconnect_vpn.android.data.DirectDomains
import net.openconnect_vpn.android.data.ProfileSettings
import net.openconnect_vpn.android.data.RouteProbe

@Immutable
data class RouteTestUiState(
    val connected: Boolean = false,
    /** This app is kept out of the VPN, so every test would say direct. */
    val appIsDirect: Boolean = false,
    val input: String = "",
    val results: List<RouteProbe.Result> = emptyList(),
    val testing: Boolean = false,
) {
    val canTest: Boolean get() = connected && !appIsDirect && !testing
    val inputInvalid: Boolean get() = input.isNotBlank() && RouteProbe.destination(input) == null
}

/** Tries sites against the running connection of one profile. */
class RouteTestViewModel(application: Application, private val uuid: String) : AndroidViewModel(application) {
    private val prefs =
        application.getSharedPreferences(ProfileManager.getPrefsName(uuid), Context.MODE_PRIVATE)

    private val mutableState = MutableStateFlow(RouteTestUiState(appIsDirect = appIsDirect()))
    val state: StateFlow<RouteTestUiState> = mutableState.asStateFlow()

    private val mutableMessage = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = mutableMessage.asStateFlow()

    private val connector = object : VPNConnector(application, false) {
        override fun onUpdate(service: OpenVpnService) {
            val connected = service.connectionState == OpenConnectManagementThread.STATE_CONNECTED &&
                service.profile?.uuidString == uuid
            mutableState.update { if (it.connected == connected) it else it.copy(connected = connected) }
        }
    }

    private fun appIsDirect(): Boolean {
        val own = getApplication<Application>().packageName
        return prefs.getString("per_app_mode", "all") == "exclude" &&
            own in prefs.getStringSet("per_app_list", emptySet()).orEmpty()
    }

    private fun tunnel(): List<ByteArray> {
        val ip = connector.service?.ipInfo ?: return emptyList()
        return RouteProbe.tunnelAddresses(ip.addr, ip.netmask6)
    }

    fun setInput(text: String) = mutableState.update { it.copy(input = text) }

    fun testPresets() = test(RouteProbe.presets.map { it.second })

    fun testInput() {
        val destination = RouteProbe.destination(mutableState.value.input) ?: return
        test(listOf(destination))
    }

    fun test(destinations: List<String>) {
        val current = mutableState.value
        val tunnel = tunnel()
        if (!current.canTest || tunnel.isEmpty()) return
        mutableState.update { it.copy(testing = true) }
        viewModelScope.launch {
            val results = withContext(Dispatchers.IO) {
                coroutineScope { destinations.map { async { RouteProbe.run(it, tunnel) } }.awaitAll() }
            }
            mutableState.update { state ->
                val tested = results.map { it.destination }.toSet()
                state.copy(testing = false, results = results + state.results.filter { it.destination !in tested })
            }
        }
    }

    /** Lists a site that went through the VPN as direct, and has the connection take it. */
    fun addDirect(result: RouteProbe.Result) {
        val host = result.suggestion ?: return
        val own = DirectDomains.parseHosts(prefs.getString(ProfileSettings.DIRECT_LIST, "").orEmpty())
        prefs.edit {
            putBoolean(ProfileSettings.DIRECT_SITES, true)
            if (host !in own) putString(ProfileSettings.DIRECT_LIST, DirectDomains.formatHosts(own + host))
        }
        connector.service?.takeIf { it.profile?.uuidString == uuid }?.applyDirectSites()
        mutableMessage.value = getApplication<Application>().getString(R.string.route_test_added, host)
    }

    fun messageShown() {
        mutableMessage.value = null
    }

    override fun onCleared() {
        connector.unbind()
    }
}
