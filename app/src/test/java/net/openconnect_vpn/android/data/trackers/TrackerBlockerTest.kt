package net.openconnect_vpn.android.data.trackers

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TrackerBlockerTest {
    private var settings = TrackerSettings(enabled = true)
    private var owner: LookupOwner? = LookupOwner(listOf("com.example.game"), exempt = false)
    private val recorded = mutableListOf<BlockedLookup>()
    private val list = testList()
    private val blocker = TrackerBlocker({ settings }, { list }, { owner }, recorded::add, clock = { 7 })

    private fun query(name: String, type: Int = 1) = ip(dns(name, type))

    @Test
    fun aTrackerIsAnsweredWithTheUnspecifiedAddressThatLivesForNoTime() {
        val reply = blocker.handle(query("ads.tracker.com"), outgoing = true)!!

        val answer = DnsPackets.response(reply)!!
        assertEquals("ads.tracker.com", answer.name)
        assertEquals(RESOLVER, answer.headers.source.address.hostAddress)
        assertEquals(APP, answer.headers.destination.address.hostAddress)
        assertEquals(40_000, answer.headers.destination.port)
        // one answer, a zero TTL and four zero bytes of address
        assertEquals(1, DnsPackets.u16(reply, 28 + 6))
        assertArrayEquals(byteArrayOf(0, 0, 0, 0, 0, 4, 0, 0, 0, 0), reply.copyOfRange(reply.size - 10, reply.size))
        assertEquals(0xffff, udpSum(reply))
        assertEquals(listOf(BlockedLookup(7, "com.example.game", "ads.tracker.com")), recorded)
    }

    @Test
    fun otherRecordTypesGetNoAnswerAndIpv6Works() {
        val https = blocker.handle(query("tracker.com", type = 65), outgoing = true)!!
        assertEquals(0, DnsPackets.u16(https, 28 + 6))

        val six = ip(dns("tracker.com", type = 28), source = "fd00::2", destination = "fd00::53")
        val reply = blocker.handle(six, outgoing = true)!!
        assertEquals(1, DnsPackets.u16(reply, 48 + 6))
        assertEquals(0xffff, udpSum(reply))
    }

    @Test
    fun otherNamesAndIgnoredDomainsPass() {
        assertNull(blocker.handle(query("example.com"), outgoing = true))
        assertNull(blocker.handle(query("nottracker.com"), outgoing = true))
        assertNull(blocker.handle(query("maps.tracker.com"), outgoing = true))
        assertEquals(emptyList<BlockedLookup>(), recorded)
    }

    @Test
    fun nothingHappensWhenOff() {
        settings = TrackerSettings(enabled = false)
        assertNull(blocker.handle(query("tracker.com"), outgoing = true))
    }

    @Test
    fun rulesAgainstBreakageLetAppsThrough() {
        for (app in listOf("com.tracker.app", "com.example.shop", "com.example.browser")) {
            owner = LookupOwner(listOf(app), exempt = false)
            assertNull(app, blocker.handle(query("cdn.tracker.com"), outgoing = true))
        }
        owner = LookupOwner(listOf("com.android.something"), exempt = true)
        assertNull(blocker.handle(query("tracker.com"), outgoing = true))
    }

    @Test
    fun anUnknownAppIsBlockedAndCountedAsSuch() {
        owner = null
        assertNotNull(blocker.handle(query("tracker.com"), outgoing = true))
        assertEquals("", recorded.single().packageName)
    }

    @Test
    fun theUsersListsComeFirst() {
        settings = settings.copy(allowed = setOf("tracker.com"), blocked = setOf("example.org"))
        assertNull(blocker.handle(query("ads.tracker.com"), outgoing = true))
        assertNotNull(blocker.handle(query("www.example.org"), outgoing = true))
        owner = LookupOwner(listOf("com.android.something"), exempt = true)
        assertNotNull(blocker.handle(query("example.org"), outgoing = true))
    }

    @Test
    fun namesUnderTheWorkDomainPass() {
        blocker.setTunnel(listOf(RESOLVER), "tracker.com")
        assertNull(blocker.handle(query("intranet.tracker.com"), outgoing = true))
    }

    @Test
    fun dnsOverTlsToTheTunnelsServerIsDropped() {
        blocker.setTunnel(listOf(RESOLVER, "fd00:0:0:0:0:0:0:53"), null)
        fun tls(destination: String, source: String = APP) =
            ip(ByteArray(12), source = source, destination = destination, destinationPort = 853, protocol = 6)

        assertArrayEquals(ByteArray(0), blocker.handle(tls(RESOLVER), outgoing = true))
        assertArrayEquals(ByteArray(0), blocker.handle(tls("fd00::53", "fd00::2"), outgoing = true))
        assertNull(blocker.handle(tls("9.9.9.9"), outgoing = true))
    }

    @Test
    fun answersForTrackersAreNotCached() {
        fun answer(name: String) = ip(
            dns(name, response = true, answers = 2),
            source = RESOLVER, sourcePort = 53, destination = APP, destinationPort = 40_000,
        )

        val changed = blocker.handle(answer("tracker.com"), outgoing = false)!!
        assertArrayEquals(
            ip(
                dns("tracker.com", response = true, answers = 2, ttl = 0),
                source = RESOLVER, sourcePort = 53, destination = APP, destinationPort = 40_000,
            ).copyOfRange(28, changed.size),
            changed.copyOfRange(28, changed.size),
        )
        assertEquals(0xffff, udpSum(changed))
        assertNull(blocker.handle(answer("example.com"), outgoing = false))
    }

    @Test
    fun brokenPacketsPass() {
        val whole = query("tracker.com")
        for (length in 0 until whole.size) {
            assertNull("$length", blocker.handle(whole.copyOf(length), outgoing = true))
        }
    }
}
