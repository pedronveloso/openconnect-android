package net.openconnect_vpn.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RouteProbeTest {
    private fun ip(text: String) = DirectDomains.literal(text)!!

    @Test
    fun theTunnelAddressMeansTheVpn() {
        val tunnel = RouteProbe.tunnelAddresses("10.8.0.5", "fd00::5/64")

        assertEquals(RouteProbe.Outcome.Vpn, RouteProbe.classify(ip("10.8.0.5"), tunnel))
        assertEquals(RouteProbe.Outcome.Vpn, RouteProbe.classify(ip("fd00::5"), tunnel))
        assertEquals(RouteProbe.Outcome.Direct, RouteProbe.classify(ip("192.168.1.20"), tunnel))
        assertEquals(RouteProbe.Outcome.Unreachable, RouteProbe.classify(null, tunnel))
    }

    @Test
    fun missingAddressesAreLeftOut() {
        assertEquals(1, RouteProbe.tunnelAddresses("10.8.0.5", null).size)
        assertEquals(0, RouteProbe.tunnelAddresses(null, "junk/64").size)
    }

    @Test
    fun readsNamesAndAddresses() {
        assertEquals("baidu.com", RouteProbe.destination(" https://baidu.com/x "))
        assertEquals("1.2.4.8", RouteProbe.destination("1.2.4.8"))
        assertNull(RouteProbe.destination("not a host"))
    }

    @Test
    fun onlyAVpnResultSuggestsAName() {
        assertEquals("a.cn", RouteProbe.Result("a.cn", "1.2.4.8", "10.8.0.5", RouteProbe.Outcome.Vpn).suggestion)
        assertNull(RouteProbe.Result("a.cn", "1.2.4.8", "192.168.1.2", RouteProbe.Outcome.Direct).suggestion)
        assertNull(RouteProbe.Result("1.2.4.8", "1.2.4.8", "10.8.0.5", RouteProbe.Outcome.Vpn).suggestion)
    }
}
