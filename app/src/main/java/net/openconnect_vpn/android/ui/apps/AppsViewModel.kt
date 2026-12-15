package net.openconnect_vpn.android.ui.apps

import android.app.Application
import android.content.Context
import android.net.Uri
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
import net.openconnect_vpn.android.data.AppListFile
import net.openconnect_vpn.android.data.InstalledApps
import java.io.IOException
import java.io.InputStream

/** The split tunnel list of one profile. */
class AppsViewModel(
    application: Application,
    private val uuid: String,
    live: Boolean,
) : AndroidViewModel(application) {
    private val prefs =
        application.getSharedPreferences(ProfileManager.getPrefsName(uuid), Context.MODE_PRIVATE)

    private val mutableState = MutableStateFlow(load(live))
    val state: StateFlow<AppsUiState> = mutableState.asStateFlow()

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
            val apps = withContext(Dispatchers.IO) { InstalledApps.load(application) }
            mutableState.update { it.copy(apps = apps, loading = false) }
        }
    }

    private fun load(live: Boolean): AppsUiState {
        val mode = SplitMode.of(prefs.getString(PREF_MODE, null))
        val stored = prefs.getStringSet(PREF_LIST, null)?.toSet().orEmpty()
        return AppsUiState(
            mode = mode,
            stored = stored,
            pinned = if (mode == SplitMode.All) emptySet() else stored,
            live = live,
            originalMode = mode,
            original = stored,
        )
    }

    /** Changes the selection, saving at once unless there is a connection to apply it to. */
    private fun change(edit: (AppsUiState) -> AppsUiState) {
        mutableState.update(edit)
        if (!mutableState.value.live) save()
    }

    private fun save() {
        val current = mutableState.value
        prefs.edit {
            putString(PREF_MODE, current.mode.pref)
            putStringSet(PREF_LIST, current.stored)
        }
    }

    fun setMode(mode: SplitMode) = change { it.withMode(mode) }

    fun toggle(packageName: String) = change { it.toggle(packageName) }

    fun clearSelection() = change { it.clearSelection() }

    fun setQuery(query: String) = mutableState.update { it.copy(query = query) }

    fun setShowSystem(show: Boolean) = mutableState.update { it.copy(showSystem = show) }

    fun findChineseApps() {
        val review = mutableState.value.reviewChineseApps()
        if (review.apps.isEmpty()) {
            tell(R.string.apps_no_chinese)
        } else {
            mutableState.update { it.copy(review = review) }
        }
    }

    fun findLocalNetworkApps() = mutableState.update { state ->
        val review = state.reviewLocalNetworkApps()
        if (review.apps.isEmpty()) state else state.copy(review = review)
    }

    fun toggleReview(packageName: String) = mutableState.update { state ->
        val review = state.review ?: return@update state
        val ticked =
            if (packageName in review.ticked) review.ticked - packageName else review.ticked + packageName
        state.copy(review = review.copy(ticked = ticked))
    }

    fun dismissReview() = mutableState.update { it.copy(review = null) }

    fun confirmReview(replace: Boolean) {
        val ticked = mutableState.value.review?.ticked ?: return
        change {
            val next = if (replace) it.replaceSelection(ticked) else it.addToSelection(ticked)
            next.copy(review = null)
        }
    }

    fun import(from: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                try {
                    getApplication<Application>().contentResolver.openInputStream(from)
                        ?.use { it.readText(MAX_FILE_BYTES) }
                } catch (e: IOException) {
                    Log.w(TAG, "could not read the app list", e)
                    null
                } catch (e: SecurityException) {
                    Log.w(TAG, "could not read the app list", e)
                    null
                }
            }
            val packages = text?.let(AppListFile::parse)
            if (packages.isNullOrEmpty()) {
                tell(R.string.apps_import_nothing)
                return@launch
            }
            val review = mutableState.value.reviewImport(packages)
            if (review.apps.isEmpty()) {
                tell(R.string.apps_import_none_installed)
            } else {
                mutableState.update { it.copy(review = review) }
            }
        }
    }

    fun export(to: Uri) {
        val selected = mutableState.value.selected
        viewModelScope.launch {
            val written = withContext(Dispatchers.IO) {
                try {
                    getApplication<Application>().contentResolver.openOutputStream(to, "wt")
                        ?.use { it.write(AppListFile.format(selected).encodeToByteArray()) } != null
                } catch (e: IOException) {
                    Log.w(TAG, "could not write the app list", e)
                    false
                } catch (e: SecurityException) {
                    Log.w(TAG, "could not write the app list", e)
                    false
                }
            }
            tell(if (written) R.string.apps_exported else R.string.apps_export_failed)
        }
    }

    /** At most [limit] bytes, so that picking a huge file by mistake does no harm. */
    private fun InputStream.readText(limit: Int): String {
        val buffer = ByteArray(limit)
        var length = 0
        while (length < limit) {
            val read = read(buffer, length, limit - length)
            if (read < 0) break
            length += read
        }
        return buffer.decodeToString(0, length)
    }

    /** Saves and has the running connection take the new list, without a new login. */
    fun apply() {
        save()
        val service = connector?.service
        if (service?.profile?.uuidString == uuid) service.applyAppFilter()
    }

    fun messageShown() {
        mutableMessage.value = null
    }

    private fun tell(text: Int) {
        mutableMessage.value = getApplication<Application>().getString(text)
    }

    override fun onCleared() {
        connector?.unbind()
    }

    private companion object {
        const val TAG = "OpenConnect"
        const val PREF_MODE = "per_app_mode"
        const val PREF_LIST = "per_app_list"
        const val MAX_FILE_BYTES = 1 shl 20
    }
}
