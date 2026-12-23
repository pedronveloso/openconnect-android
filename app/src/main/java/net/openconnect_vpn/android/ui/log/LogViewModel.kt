package net.openconnect_vpn.android.ui.log

import android.annotation.SuppressLint
import android.app.Application
import android.preference.PreferenceManager
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import net.openconnect_vpn.android.core.OpenVpnService
import net.openconnect_vpn.android.core.VPNConnector
import net.openconnect_vpn.android.data.LogLine

class LogViewModel(application: Application) : AndroidViewModel(application) {
    private val mutableState = MutableStateFlow(
        LogUiState(
            timeFormat = LogTime.of(
                PreferenceManager.getDefaultSharedPreferences(application).getString("timestamp_format", null),
            ),
        ),
    )
    val state: StateFlow<LogUiState> = mutableState.asStateFlow()

    // The connector binds for the lifetime of this ViewModel. onCleared removes the listener and unbinds.
    @SuppressLint("StaticFieldLeak")
    private var listening: OpenVpnService? = null

    private val connector = object : VPNConnector(application, false) {
        override fun onUpdate(service: OpenVpnService) {
            if (listening !== service) {
                listening?.setLogListener(null)
                listening = service
                service.setLogListener { read(service) }
                read(service)
            }
        }
    }

    private fun read(service: OpenVpnService) {
        val lines = service.logEntries.map { LogLine.of(it.id, it.time, it.level, it.message) }
        mutableState.update { it.copy(lines = lines) }
    }

    fun setFilter(filter: LogFilter) = mutableState.update { it.copy(filter = filter) }

    fun setQuery(query: String) = mutableState.update { it.copy(query = query) }

    fun clear() {
        listening?.clearLog()
    }

    override fun onCleared() {
        listening?.setLogListener(null)
        listening = null
        connector.unbind()
    }
}
