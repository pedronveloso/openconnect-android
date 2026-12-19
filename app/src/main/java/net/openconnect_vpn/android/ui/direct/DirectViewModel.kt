package net.openconnect_vpn.android.ui.direct

import android.app.Application
import android.content.Context
import android.os.Build
import android.util.Log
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
import net.openconnect_vpn.android.core.OpenVpnService
import net.openconnect_vpn.android.core.ProfileManager
import net.openconnect_vpn.android.core.VPNConnector
import net.openconnect_vpn.android.data.ChinaRoutes
import net.openconnect_vpn.android.data.DirectDomains
import net.openconnect_vpn.android.data.DirectSites
import net.openconnect_vpn.android.data.ProfileSettings
import java.io.IOException

/** The direct websites of one profile. */
class DirectViewModel(
    application: Application,
    private val uuid: String,
    live: Boolean,
) : AndroidViewModel(application) {
    private val prefs =
        application.getSharedPreferences(ProfileManager.getPrefsName(uuid), Context.MODE_PRIVATE)

    private val mutableState = MutableStateFlow(load(live))
    val state: StateFlow<DirectUiState> = mutableState.asStateFlow()

    private val mutableMessage = MutableStateFlow<String?>(null)

    /** Something to tell the user once. */
    val message: StateFlow<String?> = mutableMessage.asStateFlow()

    private val connector: VPNConnector? = if (live) {
        object : VPNConnector(application, false) {
            override fun onUpdate(service: OpenVpnService) = Unit
        }
    } else {
        null
    }

    init {
        viewModelScope.launch {
            val hosts = withContext(Dispatchers.IO) { DirectSites.bundledHosts(application) }
            mutableState.update { it.copy(bundledHosts = hosts) }
        }
    }

    private fun load(live: Boolean): DirectUiState {
        val saved = DirectUiState.Saved(
            enabled = prefs.getBoolean(ProfileSettings.DIRECT_SITES, false),
            bundled = prefs.getBoolean(ProfileSettings.DIRECT_BUNDLED, true),
            china = prefs.getBoolean(ProfileSettings.DIRECT_CHINA_RANGES, false),
            own = DirectDomains.parseHosts(prefs.getString(ProfileSettings.DIRECT_LIST, "").orEmpty()),
        )
        return DirectUiState(
            enabled = saved.enabled,
            bundled = saved.bundled,
            china = saved.china,
            own = saved.own,
            live = live,
            chinaUpdatedAt = ChinaRoutes.updatedAt(getApplication()),
            supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
            routesFollowServer = prefs.getString(ProfileSettings.ROUTES, "auto") != "auto",
            original = saved,
        )
    }

    private fun change(edit: (DirectUiState) -> DirectUiState) {
        mutableState.update(edit)
        if (!mutableState.value.live) save()
    }

    private fun save() {
        val current = mutableState.value
        prefs.edit {
            putBoolean(ProfileSettings.DIRECT_SITES, current.enabled)
            putBoolean(ProfileSettings.DIRECT_BUNDLED, current.bundled)
            putBoolean(ProfileSettings.DIRECT_CHINA_RANGES, current.china)
            putString(ProfileSettings.DIRECT_LIST, DirectDomains.formatHosts(current.own))
        }
    }

    fun setEnabled(on: Boolean) = change { it.copy(enabled = on) }

    fun setBundled(on: Boolean) = change { it.copy(bundled = on) }

    fun setChina(on: Boolean) = change { it.copy(china = on) }

    fun setInput(text: String) = mutableState.update { it.withInput(text) }

    fun add() = change { it.add() }

    fun remove(host: String) = change { it.remove(host) }

    fun refreshChina() {
        if (mutableState.value.refreshing) return
        mutableState.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            val app = getApplication<Application>()
            val failure = withContext(Dispatchers.IO) {
                try {
                    ChinaRoutes.refresh(app)
                    null
                } catch (e: IOException) {
                    Log.w(TAG, "could not refresh the China ranges", e)
                    e
                }
            }
            mutableState.update { it.copy(refreshing = false, chinaUpdatedAt = ChinaRoutes.updatedAt(app)) }
            mutableMessage.value = app.getString(
                if (failure == null) R.string.direct_china_refreshed else R.string.direct_china_refresh_failed,
            )
        }
    }

    /** Saves and has the running connection take the lists, without a new login. */
    fun apply() {
        save()
        val service = connector?.service
        if (service?.profile?.uuidString == uuid) service.applyDirectSites()
    }

    fun messageShown() {
        mutableMessage.value = null
    }

    override fun onCleared() {
        connector?.unbind()
    }

    private companion object {
        const val TAG = "OpenConnect"
    }
}
