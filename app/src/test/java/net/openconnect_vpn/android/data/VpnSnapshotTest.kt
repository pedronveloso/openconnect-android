package net.openconnect_vpn.android.data

import net.openconnect_vpn.android.core.OpenConnectManagementThread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class VpnSnapshotTest {
    private val connected = VpnSnapshot(
        state = OpenConnectManagementThread.STATE_CONNECTED,
        startTimeMillis = 1_000,
    )

    /** A StateFlow drops a value equal to the last one, which would stop the clock. */
    @Test
    fun anIdleConnectionStillChangesEverySecond() {
        assertNotEquals(connected.withClock(2_000), connected.withClock(3_000))
        assertEquals(2, connected.withClock(3_000).uptimeSeconds)
    }

    @Test
    fun thereIsNoUptimeUnlessConnected() {
        assertEquals(0, VpnSnapshot().withClock(9_000).uptimeSeconds)
    }
}
