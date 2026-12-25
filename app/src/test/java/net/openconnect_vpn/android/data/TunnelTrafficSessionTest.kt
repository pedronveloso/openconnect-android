package net.openconnect_vpn.android.data

import java.nio.ByteBuffer
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TunnelTrafficSessionTest {
    private val work = ArrayDeque<Runnable>()
    private val resolvedFlows = mutableListOf<TunnelFlow>()
    private var now = 0L
    private var uid: Int? = 10100
    private val session = newSession()

    @Test
    fun pendingTrafficMovesToOneUidAndLaterPacketsReuseItsOwner() {
        assertFalse(session.snapshot()!!.available)
        session.accept(ByteBuffer.allocate(0), 0)
        assertTrue(session.snapshot()!!.available)

        packet(100, outgoing = true)
        packet(200, outgoing = false)
        assertEquals(TunnelBytes(200, 100), session.snapshot()!!.unattributed)
        assertEquals(1, work.size)
        finishLookup()

        assertEquals("10.0.0.2", resolvedFlows.single().localAddress().address!!.hostAddress)
        assertEquals("192.0.2.4", resolvedFlows.single().remoteAddress().address!!.hostAddress)
        assertEquals(49153, resolvedFlows.single().localPort)
        assertEquals(443, resolvedFlows.single().remotePort)
        assertEquals(TunnelBytes(200, 100), session.snapshot()!!.apps[10100])
        assertEquals(TunnelBytes(), session.snapshot()!!.unattributed)

        packet(20, outgoing = false)
        assertTrue(work.isEmpty())
        assertEquals(TunnelBytes(220, 100), session.snapshot()!!.apps[10100])
    }

    @Test
    fun nativeBatchUsesFixedRecordsForIpv6AndUnsupportedPackets() {
        val batch = ByteBuffer.allocate(88)
        batch.put(record(90, true, family = 6, protocol = 17))
        batch.put(record(120, false, family = 0))
        session.accept(batch, 2)
        finishLookup()

        val flow = resolvedFlows.single()
        assertEquals(17, flow.protocol)
        assertEquals(16, flow.remoteAddress().address!!.address.size)
        assertEquals(TunnelBytes(0, 90), session.snapshot()!!.apps[10100])
        assertEquals(TunnelBytes(120, 0), session.snapshot()!!.unattributed)
    }

    @Test
    fun failedLookupCanRetryWithoutMovingPreviouslyUnattributedBytes() {
        uid = null
        packet(100, outgoing = true)
        finishLookup()
        packet(50, outgoing = false)
        assertTrue(work.isEmpty())
        now += 1_000
        uid = 10100
        packet(10, outgoing = false)
        finishLookup()

        assertEquals(TunnelBytes(10, 0), session.snapshot()!!.apps[10100])
        assertEquals(TunnelBytes(50, 100), session.snapshot()!!.unattributed)
    }

    @Test
    fun newTcpConnectionDoesNotInheritThePreviousOwnersUid() {
        packet(100, outgoing = true, syn = true)
        finishLookup()
        packet(100, outgoing = false)
        uid = 10101
        packet(60, outgoing = true, syn = true)
        finishLookup()

        assertEquals(TunnelBytes(100, 100), session.snapshot()!!.apps[10100])
        assertEquals(TunnelBytes(0, 60), session.snapshot()!!.apps[10101])
    }

    @Test
    fun udpOwnerExpiresWhenAnEndpointIsReused() {
        session.accept(record(60, true, protocol = 17), 1)
        finishLookup()
        now += 5_000
        uid = 10101
        session.accept(record(90, false, protocol = 17), 1)
        finishLookup()

        assertEquals(TunnelBytes(0, 60), session.snapshot()!!.apps[10100])
        assertEquals(TunnelBytes(90, 0), session.snapshot()!!.apps[10101])
    }

    @Test
    fun tunnelSwapKeepsTotalsButRejectsPendingAttributionFromTheOldInterface() {
        packet(70, outgoing = false)
        finishLookup()
        packet(100, outgoing = true, port = 49154)
        session.tunnelChanged()
        uid = 10101
        packet(30, outgoing = false, port = 49154)
        finishLookup()
        finishLookup()

        assertEquals(mapOf(10100 to TunnelBytes(70, 0), 10101 to TunnelBytes(30, 0)), session.snapshot()!!.apps)
        assertEquals(TunnelBytes(0, 100), session.snapshot()!!.unattributed)

        packet(60, outgoing = true)
        session.close()
        finishLookup()
        packet(10, outgoing = false)
        assertNull(session.snapshot())
        assertTrue(work.isEmpty())
        assertEquals(TunnelBytes(), newSession().snapshot()!!.unattributed)
    }

    @Test
    fun saturatedWorkerAndEvictedFlowsKeepTheirBytesUnattributed() {
        val small = newSession(maxFlows = 1, maxPending = 2)
        small.accept(record(10, true), 1)
        small.accept(record(20, true, port = 49154), 1)
        small.accept(record(30, true, port = 49155), 1)
        assertEquals(2, work.size)
        finishLookup()
        finishLookup()
        assertEquals(TunnelBytes(0, 20), small.snapshot()!!.apps[10100])
        assertEquals(TunnelBytes(0, 40), small.snapshot()!!.unattributed)
    }

    private fun newSession(maxFlows: Int = 4, maxPending: Int = 4) = TunnelTrafficSession(
        Executor { work.addLast(it) },
        {
            resolvedFlows += it
            uid
        },
        { now },
        maxFlows = maxFlows,
        maxPending = maxPending,
    )

    private fun finishLookup() = work.removeFirst().run()

    private fun packet(bytes: Int, outgoing: Boolean, port: Int = 49153, syn: Boolean = false) {
        session.accept(record(bytes, outgoing, port, syn), 1)
    }

    private fun record(
        bytes: Int,
        outgoing: Boolean,
        port: Int = 49153,
        syn: Boolean = false,
        family: Int = 4,
        protocol: Int = 6,
    ) = ByteBuffer.allocate(44).apply {
        putInt(bytes)
        put(family.toByte())
        put(protocol.toByte())
        put(if (outgoing) 1 else 0)
        put(if (syn) 1 else 0)
        putShort(port.toShort())
        putShort(443)
        putLong(0x0a00000200000000L)
        putLong(0)
        putLong(0xc000020400000000UL.toLong())
        putLong(1.takeIf { family == 6 }?.toLong() ?: 0)
        flip()
    }
}
