package net.openconnect_vpn.android.data

import android.content.Context
import android.net.ConnectivityManager
import android.os.SystemClock
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.util.concurrent.Executor
import java.util.concurrent.Executors

data class TunnelBytes(val received: Long = 0, val sent: Long = 0) {
    val total: Long get() = received + sent
}

data class TunnelTrafficSnapshot(
    val available: Boolean,
    val apps: Map<Int, TunnelBytes>,
    val unattributed: TunnelBytes,
)

internal data class TunnelFlow(
    val family: Int,
    val protocol: Int,
    val localPort: Int,
    val remotePort: Int,
    val localHigh: Long,
    val localLow: Long,
    val remoteHigh: Long,
    val remoteLow: Long,
) {
    fun localAddress(): InetSocketAddress = address(localHigh, localLow, localPort)
    fun remoteAddress(): InetSocketAddress = address(remoteHigh, remoteLow, remotePort)

    private fun address(high: Long, low: Long, port: Int): InetSocketAddress {
        val bytes = if (family == 4) {
            ByteBuffer.allocate(4).putInt((high ushr 32).toInt()).array()
        } else {
            ByteBuffer.allocate(16).putLong(high).putLong(low).array()
        }
        return InetSocketAddress(InetAddress.getByAddress(bytes), port)
    }
}

/** One VPN connection owns this collector, including across live tunnel changes. */
class TunnelTrafficSession internal constructor(
    private val worker: Executor,
    private val owner: (TunnelFlow) -> Int?,
    private val clock: () -> Long,
    private val stopWorker: () -> Unit = {},
    private val maxFlows: Int = 4096,
    private val maxPending: Int = 64,
) {
    private class Counter(var received: Long = 0, var sent: Long = 0) {
        fun add(size: Long, outgoing: Boolean) {
            if (outgoing) sent += size else received += size
        }

        fun snapshot() = TunnelBytes(received, sent)
    }

    private class Attribution(var expires: Long) {
        var uid: Int? = null
        var awaitingOwner = true
        var sawNonSyn = false
        val bytes = Counter()
    }

    private val flows = LinkedHashMap<TunnelFlow, Attribution>(16, 0.75f, true)
    private val apps = mutableMapOf<Int, Counter>()
    private var unattributed = Counter()
    private var pending = 0
    private var available = false
    private var closed = false

    /** The native buffer is valid only during the callback and contains header metadata only. */
    @Synchronized
    fun accept(records: ByteBuffer, count: Int) {
        if (closed) return
        available = true
        val now = clock()
        repeat(count) { index ->
            val offset = index * RECORD_SIZE
            val length = records.getInt(offset).toLong()
            val family = records.get(offset + 4).toInt()
            val outgoing = records.get(offset + 6).toInt() != 0
            if (family == 0) {
                unattributed.add(length, outgoing)
            } else {
                val flow = TunnelFlow(
                    family,
                    records.get(offset + 5).toInt(),
                    records.getShort(offset + 8).toInt() and 0xffff,
                    records.getShort(offset + 10).toInt() and 0xffff,
                    records.getLong(offset + 12),
                    records.getLong(offset + 20),
                    records.getLong(offset + 28),
                    records.getLong(offset + 36),
                )
                count(flow, length, outgoing, records.get(offset + 7).toInt() != 0, now)
            }
        }
    }

    private fun count(flow: TunnelFlow, size: Long, outgoing: Boolean, syn: Boolean, now: Long) {
        var current = flows[flow]
        if (current == null || now >= current.expires || (syn && current.sawNonSyn)) {
            flows.remove(flow)
            current = lookup(flow, now)
        }
        if (!syn) current?.sawNonSyn = true
        val uid = current?.uid
        if (uid != null) {
            apps.getValue(uid).add(size, outgoing)
        } else {
            unattributed.add(size, outgoing)
            if (current?.awaitingOwner == true) current.bytes.add(size, outgoing)
        }
    }

    private fun lookup(flow: TunnelFlow, now: Long): Attribution? {
        if (pending >= maxPending) return null
        if (flows.size == maxFlows) {
            flows.remove(flows.keys.first())
        }
        val attribution = Attribution(now + if (flow.protocol == TCP) TCP_LIFETIME_MS else UDP_LIFETIME_MS)
        flows[flow] = attribution
        pending++
        worker.execute {
            val uid = try {
                owner(flow)
            } catch (_: RuntimeException) {
                // Owner lookup can fail when Android revokes or replaces the VPN.
                null
            }
            resolved(flow, attribution, uid)
        }
        return attribution
    }

    @Synchronized
    private fun resolved(flow: TunnelFlow, attribution: Attribution, uid: Int?) {
        pending--
        if (closed || flows[flow] !== attribution) return
        attribution.awaitingOwner = false
        if (uid == null || uid < 0 || (uid !in apps && apps.size >= MAX_APPS)) {
            // Retry soon for sockets Android has not looked up yet, but avoid a lookup per packet.
            attribution.expires = clock() + FAILED_LOOKUP_MS
            return
        }
        attribution.uid = uid
        val counter = apps.getOrPut(uid) { Counter() }
        val bytes = attribution.bytes
        counter.received += bytes.received
        counter.sent += bytes.sent
        unattributed.received -= bytes.received
        unattributed.sent -= bytes.sent
    }

    @Synchronized
    fun tunnelChanged() {
        flows.clear()
    }

    @Synchronized
    fun snapshot(): TunnelTrafficSnapshot? = if (closed) null else TunnelTrafficSnapshot(
        available,
        apps.mapValues { it.value.snapshot() }.filterValues { it.total > 0 },
        unattributed.snapshot(),
    )

    @Synchronized
    fun close() {
        if (closed) return
        closed = true
        flows.clear()
        apps.clear()
        unattributed = Counter()
        stopWorker()
    }

    companion object {
        private const val RECORD_SIZE = 44
        private const val MAX_APPS = 512
        private const val TCP = 6
        private const val TCP_LIFETIME_MS = 30_000L
        private const val UDP_LIFETIME_MS = 5_000L
        private const val FAILED_LOOKUP_MS = 1_000L

        @JvmStatic
        fun create(context: Context): TunnelTrafficSession {
            val connectivity = context.getSystemService(ConnectivityManager::class.java)
            val worker = Executors.newSingleThreadExecutor { Thread(it, "VPN traffic attribution") }
            return TunnelTrafficSession(
                worker,
                { flow ->
                    connectivity?.getConnectionOwnerUid(flow.protocol, flow.localAddress(), flow.remoteAddress())
                },
                SystemClock::elapsedRealtime,
                { worker.shutdownNow() },
            )
        }
    }
}
