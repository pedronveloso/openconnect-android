package net.openconnect_vpn.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
    fun acceptsRangesOfBothFamilies() {
        val ranges = DirectDomains.parseRanges("# x\n1.2.4.0/24\n1.2.4.0/24\n2400:3200::/32\n".encodeToByteArray())

        assertNotNull(ranges)
        assertEquals(listOf(Cidr("1.2.4.0", 24)), ranges!!.ipv4)
        assertEquals(listOf(Cidr("2400:3200::", 32)), ranges.ipv6)
    }

    @Test
    fun refusesUnusableRangeLists() {
        listOf(
            "",
            "1.2.4.0/24\n",
            "2400::/32\n",
            "1.2.4.0/24\nnope\n2400::/32\n",
            "0.0.0.0/0\n2400::/32\n",
            "1.2.4.0/24\n::/0\n",
            "1.2.4.0/33\n2400::/32\n",
        ).forEach { assertNull(it, DirectDomains.parseRanges(it.encodeToByteArray())) }
        assertNull(DirectDomains.parseRanges(ByteArray(DirectDomains.MAX_RANGE_BYTES + 1) { '\n'.code.toByte() }))
    }

    @Test
    fun theBundledListsAreUsable() {
        val dir = java.io.File("src/main/assets")
        val ranges = DirectDomains.parseRanges(java.io.File(dir, "china-routes.txt").readBytes())
        assertNotNull(ranges)
        assertTrue(ranges!!.ipv4.size > 1000)
        val hosts = DirectDomains.parseHosts(java.io.File(dir, "direct-domains.txt").readText())
        assertTrue("baidu.com" in hosts)
        assertEquals(java.io.File(dir, "direct-domains.txt").readLines().count { it.isNotBlank() && !it.startsWith("#") }, hosts.size)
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
