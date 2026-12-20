package net.openconnect_vpn.android.ui.direct

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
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
    /** Sites tried from the box, newest first. */
    val custom: List<String> = emptyList(),
) {
    val canTest: Boolean get() = connected && !appIsDirect
    val inputInvalid: Boolean get() = input.isNotBlank() && RouteProbe.destination(input) == null
}

/** Tries sites against the running connection of one profile. */
class RouteTestViewModel(application: Application, private val uuid: String) : AndroidViewModel(application) {
    private val prefs =
        application.getSharedPreferences(ProfileManager.getPrefsName(uuid), Context.MODE_PRIVATE)

    private val mutableState = MutableStateFlow(RouteTestUiState(appIsDirect = appIsDirect()))
    val state: StateFlow<RouteTestUiState> = mutableState.asStateFlow()

    /** What each site stands at; rows read their own cell from it. */
    val board = ProbeBoard()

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
        if (!mutableState.value.canTest) return
        mutableState.update { it.copy(custom = it.custom.withCustom(destination)) }
        test(listOf(destination))
    }

    /** Tries each site on its own, so a result shows as soon as it is in. */
    fun test(destinations: List<String>) {
        val tunnel = tunnel()
        if (!mutableState.value.canTest || tunnel.isEmpty()) return
        // a site already being tried is left to finish
        val sites = destinations.distinct().filterNot(board::isTesting)
        board.start(sites)
        sites.forEach { site ->
            viewModelScope.launch {
                val result = withContext(Dispatchers.IO) { RouteProbe.run(site, tunnel) }
                board.finish(result)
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
