package net.openconnect_vpn.android.ui.traffic

import kotlinx.collections.immutable.immutableListOf
import net.openconnect_vpn.android.data.TunnelBytes
import net.openconnect_vpn.android.data.TunnelTrafficSnapshot
import net.openconnect_vpn.android.data.VpnTrafficSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class TrafficUiStateTest {
    @Test
    fun distinguishesDisconnectFromNoTrafficAndMissingNativeSupport() {
        val totals = TunnelBytes(1000, 200)
        assertEquals(TrafficUiState.Disconnected, trafficUiState(null, emptyMap()))
        assertEquals(
            TrafficUiState.Empty(totals),
            trafficUiState(VpnTrafficSnapshot(totals, TunnelTrafficSnapshot(true, emptyMap(), TunnelBytes())), emptyMap()),
        )
        assertEquals(
            TrafficUiState.Unavailable(totals),
            trafficUiState(VpnTrafficSnapshot(totals, TunnelTrafficSnapshot(false, emptyMap(), TunnelBytes())), emptyMap()),
        )
    }

    @Test
    fun sortsAppsAndKeepsSharedAndUnattributedTrafficDistinct() {
        val totals = TunnelBytes(10_000, 500)
        val unattributed = TunnelBytes(700, 900)
        val shared = immutableListOf("First", "Second")
        val otherShared = immutableListOf("Third", "Fourth")
        val snapshot = TunnelTrafficSnapshot(
            true,
            mapOf(0 to TunnelBytes(10, 10), 10101 to TunnelBytes(10, 40), 10100 to TunnelBytes(100, 80)),
            unattributed,
        )
        val state = trafficUiState(
            VpnTrafficSnapshot(totals, snapshot),
            mapOf(10100 to shared, 10101 to otherShared),
        ) as TrafficUiState.Usage
        assertEquals(totals, state.totals)
        assertEquals(listOf(10100, 10101, 0), state.apps.map { it.uid })
        assertEquals(listOf(shared, otherShared, emptyList()), state.apps.map { it.packageLabels })
        assertEquals(unattributed, state.unattributed)
    }
}
