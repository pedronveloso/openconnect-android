package net.openconnect_vpn.android.data

import net.openconnect_vpn.android.core.OpenConnectManagementThread

/** The VPN service as it was a moment ago. */
data class VpnSnapshot(
    val state: Int = OpenConnectManagementThread.STATE_DISCONNECTED,
    /** The profile in use, or else the last one used. */
    val profileUuid: String? = null,
    val startTimeMillis: Long = 0,
    val server: String = "",
    val address: String = "",
    val rxBytes: Long = 0,
    val txBytes: Long = 0,
    /** Bytes per second. */
    val rxRate: Long = 0,
    val txRate: Long = 0,
    val error: String? = null,
    val errorProfileUuid: String? = null,
    /** Ticks while connected, so that an idle link still publishes changes. */
    val uptimeSeconds: Long = 0,
    val serverLocation: String = "",
    /** The host the connection actually went to, when it is not [server]. */
    val gateway: String = "",
) {
    val isDisconnected: Boolean
        get() = state == OpenConnectManagementThread.STATE_DISCONNECTED

    val isConnected: Boolean
        get() = state == OpenConnectManagementThread.STATE_CONNECTED
}

/** This snapshot as of [nowMillis]. */
fun VpnSnapshot.withClock(nowMillis: Long): VpnSnapshot =
    if (isConnected) copy(uptimeSeconds = (nowMillis - startTimeMillis) / 1000) else this
