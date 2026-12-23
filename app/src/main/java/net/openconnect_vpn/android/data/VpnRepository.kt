package net.openconnect_vpn.android.data

import android.app.Activity
import android.os.SystemClock
import android.preference.PreferenceManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import net.openconnect_vpn.android.core.OpenVpnService
import net.openconnect_vpn.android.core.VPNConnector

data class VpnTrafficSnapshot(val totals: TunnelBytes, val byApp: TunnelTrafficSnapshot?)

/**
 * Publishes the state of [OpenVpnService] while an activity is in front.
 *
 * The service also needs that activity to show its login and error dialogs in,
 * which is why this is attached to one rather than to the application.
 */
class VpnRepository {
    private val mutableSnapshot = MutableStateFlow(VpnSnapshot())
    val snapshot: StateFlow<VpnSnapshot> = mutableSnapshot.asStateFlow()

    private var connector: VPNConnector? = null

    // Read the per-app snapshot on the existing status cadence only while its screen collects it.
    val tunnelTraffic = snapshot.map { status ->
        if (!status.isConnected) null else connector?.service?.let { service ->
            VpnTrafficSnapshot(TunnelBytes(status.rxBytes, status.txBytes), service.tunnelTraffic)
        }
    }.distinctUntilChanged()

    fun attach(activity: Activity) {
        val meter = TrafficMeter()
        connector = VPNConnector(activity, true) { service ->
            service.startActiveDialog(activity)
            mutableSnapshot.value = read(activity, service, meter)
                .withClock(System.currentTimeMillis())
        }
    }

    fun detach() {
        connector?.stopActiveDialog()
        connector?.unbind()
        connector = null
    }

    fun disconnect() {
        connector?.service?.stopVPN()
    }

    private fun read(activity: Activity, service: OpenVpnService, meter: TrafficMeter): VpnSnapshot {
        val stats = service.stats
        val rates = meter.rates(stats, SystemClock.elapsedRealtime())
        val lastUuid = PreferenceManager.getDefaultSharedPreferences(activity)
            .getString("service_mUUID", null)
        val ip = service.ipInfo
        return VpnSnapshot(
            state = service.connectionState,
            profileUuid = service.profile?.uuidString ?: lastUuid,
            startTimeMillis = service.startTime?.time ?: 0,
            server = service.sessionServer?.address ?: service.serverName.orEmpty(),
            serverLocation = service.sessionServer?.location.orEmpty(),
            gateway = service.serverName.orEmpty().takeUnless { it == service.sessionServer?.address }.orEmpty(),
            address = ip?.addr ?: ip?.netmask6.orEmpty(),
            rxBytes = stats.rxBytes,
            txBytes = stats.txBytes,
            rxRate = rates.rx,
            txRate = rates.tx,
            error = OpenVpnService.lastError,
            errorProfileUuid = OpenVpnService.lastErrorUuid,
        )
    }
}
