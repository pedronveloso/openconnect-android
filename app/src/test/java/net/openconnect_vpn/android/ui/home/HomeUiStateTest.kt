package net.openconnect_vpn.android.ui.home

import net.openconnect_vpn.android.core.OpenConnectManagementThread
import net.openconnect_vpn.android.data.Profile
import net.openconnect_vpn.android.data.VpnSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeUiStateTest {
    private val profiles = listOf(Profile("a", "Lab", "lab"), Profile("b", "Work", "work"))
    private val steps = listOf("Unknown", "Authenticating", "Prompting", "Authenticated", "Connecting")

    private fun state(snapshot: VpnSnapshot) = homeUiState(snapshot, profiles, steps)

    @Test
    fun disconnectedOffersTheLastUsedProfile() {
        val result = state(VpnSnapshot(profileUuid = "b"))
        assertEquals(ConnectionUiState.Disconnected("Work"), result.connection)
        assertEquals("b", result.currentUuid)
    }

    @Test
    fun disconnectedFallsBackToTheFirstProfile() {
        assertEquals("a", state(VpnSnapshot(profileUuid = "deleted")).currentUuid)
    }

    @Test
    fun noProfilesMeansNothingToConnectTo() {
        val result = homeUiState(VpnSnapshot(), emptyList(), steps)
        assertEquals(ConnectionUiState.Disconnected(null), result.connection)
        assertEquals(null, result.currentUuid)
    }

    @Test
    fun stepsOnTheWayAreConnecting() {
        val result = state(VpnSnapshot(state = OpenConnectManagementThread.STATE_AUTHENTICATING, profileUuid = "b"))
        assertEquals(ConnectionUiState.Connecting("Work", "Authenticating"), result.connection)
        assertTrue(result.busy)
    }

    @Test
    fun anErrorIsShownOnceDisconnected() {
        val result = state(VpnSnapshot(profileUuid = "b", error = "No route", errorProfileUuid = "b"))
        assertEquals(ConnectionUiState.Failed("Work", "No route"), result.connection)
    }

    @Test
    fun connectedShowsTotals() {
        val result = state(
            VpnSnapshot(
                state = OpenConnectManagementThread.STATE_CONNECTED,
                profileUuid = "b",
                uptimeSeconds = 65,
                rxBytes = 512,
                txRate = 1,
            ),
        )
        val connection = result.connection as ConnectionUiState.Connected
        assertEquals("01:05", connection.uptime)
        assertEquals("512 B", connection.downloaded)
        assertEquals("8 bit/s", connection.uploadRate)
        assertTrue(result.connected)
    }

    @Test
    fun aDeletedProfilesErrorIsNotShownOnAnother() {
        val result = state(VpnSnapshot(profileUuid = "deleted", error = "No route", errorProfileUuid = "deleted"))
        assertEquals(ConnectionUiState.Disconnected("Lab"), result.connection)
    }
}
