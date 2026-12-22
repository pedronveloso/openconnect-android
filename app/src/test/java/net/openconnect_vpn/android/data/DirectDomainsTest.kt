package net.openconnect_vpn.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectDomainsTest {
    @Test
    fun reducesWhatWasTypedToAHostname() {
        assertEquals("baidu.com", DirectDomains.normalizeHost(" https://User@WWW.Baidu.com:8443/s?q=1#x ".replace("WWW.", "")))
        assertEquals("baidu.com", DirectDomains.normalizeHost("*.baidu.com"))
        assertEquals("baidu.com", DirectDomains.normalizeHost("baidu.com."))
        assertEquals("xn--fiq228c.com", DirectDomains.normalizeHost("中文.com"))
    }

    @Test
    fun refusesWhatIsNotAHostname() {
        listOf("", "localhost", "1.2.3.4", "-a.com", "a..com", "a_b.com", "[::1]", "a b.com").forEach {
            assertNull(it, DirectDomains.normalizeHost(it))
        }
    }

    @Test
    fun parsesHostListsWithCommentsAndRepeats() {
        val text = "\uFEFF# mine\nBaidu.com # search\n\nqq.com\nbaidu.com\nnot a host\n"

        assertEquals(listOf("baidu.com", "qq.com"), DirectDomains.parseHosts(text))
    }

    @Test
    fun readsBackWhatItWrote() {
        val hosts = listOf("a.com", "b.cn")

        assertEquals(hosts, DirectDomains.parseHosts(DirectDomains.formatHosts(hosts)))
    }

    @Test
    fun theStarterSitesAreUsableHostnames() {
        val hosts = DirectSites.starter
        assertTrue(hosts.isNotEmpty())
        assertEquals(hosts, hosts.distinct())
        hosts.forEach { assertEquals(it, DirectDomains.normalizeHost(it)) }
    }

    @Test
    fun addressesAreKeptPerSite() {
        val sites = listOf(
            ResolvedSite("www.baidu.com", listOf(Cidr("110.242.68.4", 32), Cidr("240e:ff:f100:43::20", 128))),
            ResolvedSite("empty.example.cn", emptyList()),
        )
        val text = DirectSites.formatAddresses(sites)

        assertEquals(mapOf("www.baidu.com" to sites[0].addresses), DirectSites.parseAddresses(text))
    }

    @Test
    fun anOlderListOfBareRangesIsIgnored() {
        assertEquals(emptyMap<String, List<Cidr>>(), DirectSites.parseAddresses("183.47.121.90/32\n240e:ff::1/128\n"))
        assertEquals(emptyMap<String, List<Cidr>>(), DirectSites.parseAddresses("not a host\t1.2.3.4/32\n"))
    }

    @Test
    fun anAddressIsWidenedToItsBlock() {
        assertEquals(Cidr("110.242.68.0", 24), DirectDomains.block(Cidr("110.242.68.4", 32)))
        val v6 = DirectDomains.block(Cidr("240e:ff:f100:43::20", 128))
        assertEquals(48, v6.length)
        assertTrue(DirectDomains.literal("240e:ff:f100::")!!.contentEquals(DirectDomains.literal(v6.address)!!))
        assertEquals(Cidr("1.2.4.0", 22), DirectDomains.block(Cidr("1.2.4.0", 22)))
    }

    @Test
    fun aSingleAddressIsShownWithoutItsLength() {
        assertEquals("110.242.68.4", Cidr("110.242.68.4", 32).display)
        assertEquals("240e:ff::1", Cidr("240e:ff::1", 128).display)
        assertEquals("1.2.4.0/24", Cidr("1.2.4.0", 24).display)
    }

    @Test
    fun onlyPublicAddressesAreRoutes() {
        fun v4(text: String) = DirectDomains.literal(text)!!
        listOf("10.0.0.1", "127.0.0.1", "192.168.1.1", "172.16.0.1", "169.254.1.1", "100.64.0.1", "224.0.0.1", "0.1.2.3")
            .forEach { assertFalse(it, DirectDomains.isPublicUnicast(v4(it))) }
        listOf("1.2.4.8", "110.242.68.66", "172.32.0.1").forEach { assertTrue(it, DirectDomains.isPublicUnicast(v4(it))) }
        assertTrue(DirectDomains.isPublicUnicast(DirectDomains.literal("2400:da00::6666")!!))
        listOf("::1", "fe80::1", "fd00::1", "2001:db8::1", "2002::1").forEach {
            assertFalse(it, DirectDomains.isPublicUnicast(DirectDomains.literal(it)!!))
        }
    }

    @Test
    fun containmentFollowsThePrefix() {
        val range = Cidr("1.2.4.0", 22)

        assertTrue(DirectDomains.contains(range, DirectDomains.literal("1.2.7.255")!!))
        assertFalse(DirectDomains.contains(range, DirectDomains.literal("1.2.8.0")!!))
        assertFalse(DirectDomains.contains(range, DirectDomains.literal("2400::1")!!))
        assertTrue(DirectDomains.contains(Cidr("2400:3200::", 32), DirectDomains.literal("2400:3200:1::1")!!))
    }

    @Test
    fun hostRouteIsASingleAddress() {
        assertEquals(Cidr("1.2.4.8", 32), DirectDomains.hostRoute(DirectDomains.literal("1.2.4.8")!!))
        assertNull(DirectDomains.hostRoute(DirectDomains.literal("10.1.1.1")!!))
    }
}
