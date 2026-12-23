package net.openconnect_vpn.android.ui.traffic

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.immutableListOf
import net.openconnect_vpn.android.data.TunnelBytes
import net.openconnect_vpn.android.data.VpnTrafficSnapshot

internal sealed interface TrafficUiState {
    data object Disconnected : TrafficUiState

    sealed interface Connected : TrafficUiState {
        val totals: TunnelBytes
    }

    data class Empty(override val totals: TunnelBytes) : Connected
    data class Unavailable(override val totals: TunnelBytes) : Connected
    data class Usage(
        override val totals: TunnelBytes,
        val apps: List<AppTrafficRow>,
        val unattributed: TunnelBytes,
    ) : Connected
}

internal data class AppTrafficRow(val uid: Int, val packageLabels: ImmutableList<String>, val bytes: TunnelBytes)

internal fun trafficUiState(
    snapshot: VpnTrafficSnapshot?,
    labelsByUid: Map<Int, ImmutableList<String>>,
): TrafficUiState {
    if (snapshot == null) return TrafficUiState.Disconnected
    val byApp = snapshot.byApp
    if (byApp?.available != true) return TrafficUiState.Unavailable(snapshot.totals)
    if (byApp.apps.isEmpty() && byApp.unattributed.total == 0L) return TrafficUiState.Empty(snapshot.totals)

    val apps = byApp.apps.map { (uid, bytes) -> AppTrafficRow(uid, labelsByUid[uid] ?: immutableListOf(), bytes) }
        .sortedWith(compareByDescending<AppTrafficRow> { it.bytes.total }.thenBy { it.uid })
    return TrafficUiState.Usage(snapshot.totals, apps, byApp.unattributed)
}
