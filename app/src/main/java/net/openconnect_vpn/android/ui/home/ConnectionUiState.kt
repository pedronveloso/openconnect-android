package net.openconnect_vpn.android.ui.home

import androidx.compose.runtime.Immutable

/** What the status card on the home screen shows. */
@Immutable
sealed interface ConnectionUiState {
    /** [profileName] is the last profile used, or null if there is none yet. */
    data class Disconnected(val profileName: String? = null) : ConnectionUiState

    data class Connecting(val profileName: String, val step: String) : ConnectionUiState

    data class Connected(
        val profileName: String,
        val uptime: String,
        val downloaded: String,
        val uploaded: String,
        val downloadRate: String,
        val uploadRate: String,
        val server: String,
        val address: String,
        val serverLocation: String = "",
        val gateway: String = "",
    ) : ConnectionUiState

    data class Failed(val profileName: String, val reason: String) : ConnectionUiState
}
