package net.openconnect_vpn.android.ui.home

import androidx.compose.runtime.Immutable
import java.util.Date
import net.openconnect_vpn.android.core.OpenVpnService
import net.openconnect_vpn.android.data.Profile
import net.openconnect_vpn.android.data.Prompt
import net.openconnect_vpn.android.data.VpnSnapshot

@Immutable
data class HomeUiState(
    val connection: ConnectionUiState = ConnectionUiState.Disconnected(),
    val profiles: List<Profile> = emptyList(),
    /** The profile the status card is about. */
    val currentUuid: String? = null,
    val connected: Boolean = false,
    /** False only when nothing is connected or connecting. */
    val busy: Boolean = false,
    val prompt: Prompt? = null,
) {
    val current: Profile?
        get() = profiles.firstOrNull { it.uuid == currentUuid }
}

/** [stepNames] are the service's names for its states, indexed by state. */
fun homeUiState(snapshot: VpnSnapshot, profiles: List<Profile>, stepNames: List<String>): HomeUiState {
    val current = profiles.firstOrNull { it.uuid == snapshot.profileUuid } ?: profiles.firstOrNull()
    val name = current?.name.orEmpty()
    val connection = when {
        snapshot.isConnected -> ConnectionUiState.Connected(
            profileName = name,
            // it takes a start time and counts from now
            uptime = OpenVpnService.formatElapsedTime(System.currentTimeMillis() - snapshot.uptimeSeconds * 1000),
            downloaded = OpenVpnService.humanReadableByteCount(snapshot.rxBytes, false),
            uploaded = OpenVpnService.humanReadableByteCount(snapshot.txBytes, false),
            downloadRate = OpenVpnService.humanReadableByteCount(snapshot.rxRate, true) + "/s",
            uploadRate = OpenVpnService.humanReadableByteCount(snapshot.txRate, true) + "/s",
            server = snapshot.server,
            serverLocation = snapshot.serverLocation,
            gateway = snapshot.gateway,
            address = snapshot.address,
        )
        !snapshot.isDisconnected -> ConnectionUiState.Connecting(name, stepNames.getOrElse(snapshot.state) { "" })
        snapshot.error != null && current != null && snapshot.errorProfileUuid == current.uuid ->
            ConnectionUiState.Failed(name, snapshot.error)
        else -> ConnectionUiState.Disconnected(current?.name)
    }
    return HomeUiState(
        connection = connection,
        profiles = profiles,
        currentUuid = current?.uuid,
        connected = snapshot.isConnected,
        busy = !snapshot.isDisconnected,
    )
}
