package net.openconnect_vpn.android.ui.direct

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import net.openconnect_vpn.android.data.DirectSites
import net.openconnect_vpn.android.data.ProfileSettings
import net.openconnect_vpn.android.data.RouteProbe

/** What a snackbar says, and the one thing it offers. */
data class SitesNotice(val text: String, val turnOn: Boolean = false)

/**
 * The sites of one profile: the list, and a test of each. Every edit is stored at once, and a
 * connected profile takes it after a short wait, so a run of edits rebuilds the tunnel once.
 */
class SitesViewModel(application: Application, private val uuid: String) : AndroidViewModel(application) {
    private val prefs =
        application.getSharedPreferences(ProfileManager.getPrefsName(uuid), Context.MODE_PRIVATE)

    private val mutableState = MutableStateFlow(SitesUiState(appIsDirect = appIsDirect(), supported = supported()).fromPrefs())
    val state: StateFlow<SitesUiState> = mutableState.asStateFlow()

    /** What each site stands at; rows read their own cell from it. */
    val board = ProbeBoard()

    private val mutableMessage = MutableStateFlow<SitesNotice?>(null)
    val message: StateFlow<SitesNotice?> = mutableMessage.asStateFlow()

    /** The connection writes what it found to the settings, and this follows them. */
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        mutableState.update { it.fromPrefs() }
    }

    private val connector = object : VPNConnector(application, false) {
        override fun onUpdate(service: OpenVpnService) {
            val connected = service.connectionState == OpenConnectManagementThread.STATE_CONNECTED &&
                service.profile?.uuidString == uuid
            mutableState.update { if (it.connected == connected) it else it.copy(connected = connected) }
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun supported() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private fun appIsDirect(): Boolean {
        val own = getApplication<Application>().packageName
        return prefs.getString("per_app_mode", "all") == "exclude" &&
            own in prefs.getStringSet("per_app_list", emptySet()).orEmpty()
    }

    /** What is stored, over what is only on the screen. */
    private fun SitesUiState.fromPrefs(): SitesUiState {
        val own = DirectSites.ownHosts(prefs)
        return copy(
            enabled = prefs.getBoolean(ProfileSettings.DIRECT_SITES, false),
            own = own,
            off = DirectSites.offHosts(prefs),
            addresses = DirectSites.remembered(prefs, own),
            lookedUpAt = DirectSites.lookedUpAt(prefs),
            routesFollowServer = prefs.getString(ProfileSettings.ROUTES, "auto") != "auto",
            covered = DirectSites.remembered(prefs, DirectSites.hosts(prefs)).values.flatten()
                .map(DirectDomains::block).distinct(),
        )
    }

    private fun string(id: Int, vararg args: Any) = getApplication<Application>().getString(id, *args)

    fun setInput(text: String) = mutableState.update { it.copy(input = text) }

    // ---- the list

    fun setEnabled(on: Boolean) {
        prefs.edit { putBoolean(ProfileSettings.DIRECT_SITES, on) }
        applySoon()
    }

    fun setSite(host: String, on: Boolean) {
        val off = DirectSites.offHosts(prefs)
        prefs.edit { putString(ProfileSettings.DIRECT_OFF, DirectDomains.formatHosts((if (on) off - host else off + host).toList())) }
        applySoon()
    }

    /** Adds what the box holds, one site or several. */
    fun add() {
        val hosts = mutableState.value.newHosts
        if (hosts.isEmpty()) return
        listHosts(hosts)
        mutableState.update { it.copy(input = "") }
        mutableMessage.value = SitesNotice(
            getApplication<Application>().resources.getQuantityString(R.plurals.sites_added, hosts.size, hosts.size),
        )
    }

    /** Lists a site that was only tried. */
    fun addToList(host: String) {
        listHosts(listOf(host))
        mutableMessage.value = SitesNotice(string(R.string.sites_added_one, host))
    }

    fun remove(host: String) {
        val own = DirectSites.ownHosts(prefs)
        prefs.edit {
            putString(ProfileSettings.DIRECT_LIST, DirectDomains.formatHosts(own - host))
            putString(ProfileSettings.DIRECT_OFF, DirectDomains.formatHosts((DirectSites.offHosts(prefs) - host).toList()))
        }
        applySoon()
    }

    /** Puts sites at the end of the list, and switches them on if they were off. */
    private fun listHosts(hosts: List<String>) {
        val own = DirectSites.ownHosts(prefs)
        prefs.edit {
            putString(ProfileSettings.DIRECT_LIST, DirectDomains.formatHosts(own + hosts.filter { it !in own }))
            putString(ProfileSettings.DIRECT_OFF, DirectDomains.formatHosts((DirectSites.offHosts(prefs) - hosts.toSet()).toList()))
        }
        applySoon()
    }

    // ---- the tests

    /** Tries every site of the list. */
    fun testAll() = test(mutableState.value.own)

    fun testInput() {
        val destination = mutableState.value.testTarget ?: return
        if (!mutableState.value.canTest) return
        if (destination !in mutableState.value.own) {
            mutableState.update { it.copy(tried = it.tried.withCustom(destination)) }
        }
        test(listOf(destination))
    }

    private fun tunnel(): List<ByteArray> {
        val ip = connector.service?.ipInfo ?: return emptyList()
        return RouteProbe.tunnelAddresses(ip.addr, ip.netmask6)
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

    /** Keeps the addresses of sites that went through the VPN, and lists the sites. It never turns the feature on. */
    fun addDirect(result: RouteProbe.Result) = addDirect(listOf(result))

    fun addDirect(results: List<RouteProbe.Result>) {
        val added = results.mapNotNull { result ->
            val host = result.suggestion ?: return@mapNotNull null
            val address = result.remoteIp?.let(DirectDomains::literal)?.let(DirectDomains::hostRoute) ?: return@mapNotNull null
            host to address
        }
        if (added.isEmpty()) return
        added.forEach { (host, address) -> DirectSites.addExtra(prefs, host, address) }
        listHosts(added.map { it.first }.distinct())
        val on = mutableState.value.enabled
        val (host, address) = added.first()
        mutableMessage.value = when {
            added.size > 1 -> {
                val message = if (on) R.plurals.route_test_added_many else R.plurals.route_test_added_many_off
                val resources = getApplication<Application>().resources
                SitesNotice(resources.getQuantityString(message, added.size, added.size), turnOn = !on)
            }
            on -> SitesNotice(string(R.string.route_test_added, host, address.display))
            else -> SitesNotice(string(R.string.route_test_added_off, host, address.display), turnOn = true)
        }
    }

    /** Turns Direct websites on, when the person said so in the snackbar. */
    fun turnOn() {
        setEnabled(true)
        mutableMessage.value = SitesNotice(string(R.string.route_test_turned_on))
    }

    // ---- the connection

    private var pending: Job? = null

    /** Edits the connection has not taken yet. */
    private var dirty = false

    private fun applyNow() {
        dirty = false
        connector.service?.takeIf { it.profile?.uuidString == uuid }?.applyDirectSites()
    }

    /**
     * Has the connection take the lists once edits stop coming, and once no test is running, so that
     * a new tunnel does not cut a connection that is being tried.
     */
    private fun applySoon() {
        dirty = true
        pending?.cancel()
        pending = viewModelScope.launch {
            delay(APPLY_DELAY_MS)
            while (board.running > 0) delay(APPLY_DELAY_MS)
            applyNow()
        }
    }

    fun messageShown() {
        mutableMessage.value = null
    }

    override fun onCleared() {
        // leaving the screen must not leave the connection without the last edits
        if (dirty) applyNow()
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
        connector.unbind()
    }

    private companion object {
        const val APPLY_DELAY_MS = 600L
    }
}
