package net.openconnect_vpn.android.ui.profile

import android.app.Application
import android.net.Uri
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.core.ProfileManager
import net.openconnect_vpn.android.data.ProfileSettings
import net.openconnect_vpn.android.data.ProfileServer
import net.openconnect_vpn.android.data.ProfileServers

class ProfileViewModel(application: Application, private val uuid: String) : AndroidViewModel(application) {
    private val profile = ProfileManager.get(uuid)

    private val mutableState = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = mutableState.asStateFlow()

    private val mutableMessage = MutableStateFlow<String?>(null)

    /** Something to tell the user once. */
    val message: StateFlow<String?> = mutableMessage.asStateFlow()

    /** False when there is no such profile to edit. */
    val exists: Boolean get() = profile != null

    init {
        profile?.let {
            ProfileSettings.applyDefaults(it.mPrefs)
            refresh()
        }
    }

    fun refresh() {
        val all = profile?.mPrefs?.all ?: return
        mutableState.value = ProfileUiState(
            text = ProfileSettings.textDefaults.keys.associateWith { all[it] as? String ?: "" } +
                (ProfileSettings.NAME to (all[ProfileSettings.NAME] as? String).orEmpty()),
            switches = all.entries.mapNotNull { (key, value) -> (value as? Boolean)?.let { key to it } }.toMap(),
            appMode = all["per_app_mode"] as? String ?: "all",
            appCount = (all["per_app_list"] as? Set<*>)?.size ?: 0,
            server = ProfileServers.read(profile.mPrefs),
        )
    }

    fun setText(key: String, value: String) {
        profile?.mPrefs?.edit { putString(key, value) }
        refresh()
    }

    fun setServer(server: ProfileServer) {
        val prefs = profile?.mPrefs ?: return
        ProfileServers.save(prefs, server)
        refresh()
    }

    fun setSwitch(key: String, on: Boolean) {
        profile?.mPrefs?.edit { putBoolean(key, on) }
        refresh()
    }

    /** Copies a certificate or script into the app's own files. */
    fun importFile(key: String, from: Uri) {
        val target = profile ?: return
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) { ProfileManager.storeFilePref(target, key, from) }
            if (stored == null) {
                mutableMessage.value = getApplication<Application>().getString(R.string.file_import_failed)
            }
            setText(key, stored.orEmpty())
        }
    }

    fun removeFile(key: String) {
        val target = profile ?: return
        ProfileManager.deleteFilePref(target, key)
        setText(key, "")
    }

    /** Empties every saved login and accepted certificate. */
    fun forgetSaved() {
        val prefs = profile?.mPrefs ?: return
        ProfileServers.forgetSaved(prefs)
        mutableMessage.value = getApplication<Application>().getString(R.string.forgot_saved)
    }

    fun delete() {
        ProfileManager.delete(uuid)
    }

    fun messageShown() {
        mutableMessage.value = null
    }
}
