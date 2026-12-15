package net.openconnect_vpn.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ServersTest {
    @Test
    fun addressKeepsPortAndGroupPaths() {
        val address = vpnAddress("vpn.example.com:8443/portal", "/branch/operations team")
        assertEquals("vpn.example.com:8443/portal/branch/operations%20team", address)
        assertEquals(endpointIdentity(address), endpointIdentity("https://VPN.EXAMPLE.COM:8443/portal/branch/operations%20team"))
        assertThrows(IllegalArgumentException::class.java) { vpnAddress("vpn.example.com:65536") }
        assertThrows(IllegalArgumentException::class.java) { vpnAddress("https://user@vpn.example.com") }
    }

    @Test
    fun refreshKeepsMissingSelectionAndRestoresItsMetadataIfItReturns() {
        val source = BuiltInProvider.CYBERFLY.source
        val first = Server("vpn.example.com:8443", "First")
        val second = Server("vpn.example.com:9443", "Second")
        val local = ServerLocation("Canada", "Toronto")
        val selected = ProfileServer(first, ServerList(source, listOf(first, second)), mapOf(first.identity to local))
        val missing = selected.refresh(ServerList(source, listOf(second)))

        assertTrue(missing.missing)
        assertEquals(first, missing.selected)
        assertEquals(local, missing.location(first))
        val updated = first.copy(name = "New name", location = ServerLocation("Provider", "Provider city"))
        val restored = missing.refresh(ServerList(source, listOf(updated, second)))
        assertFalse(restored.missing)
        assertEquals(updated, restored.selected)
        assertEquals(local, restored.location(updated))
    }

    @Test
    fun refreshingAnAttachedListKeepsAManualSelection() {
        val source = BuiltInProvider.CYBERFLY_DIRECT.source
        val manual = Server("lab.example.com")
        val server = Server("vpn.example.com")
        val previous = ProfileServer(manual, ServerList(source, listOf(server)), fromList = false)

        val updated = previous.refresh(ServerList(source, listOf(server.copy(name = "Updated"))))
        assertEquals(manual, updated.selected)
        assertFalse(updated.missing)
    }
}
