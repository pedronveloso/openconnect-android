package net.openconnect_vpn.android.data.trackers

import java.io.ByteArrayOutputStream
import java.net.InetAddress

internal const val APP = "10.8.0.14"
internal const val RESOLVER = "10.0.0.53"

private fun ByteArrayOutputStream.short(value: Int) {
    write(value shr 8)
    write(value)
}

/** A DNS message for [name], with [answers] records of one address each when it is a response. */
internal fun dns(name: String, type: Int = 1, response: Boolean = false, answers: Int = 0, ttl: Int = 300): ByteArray {
    val out = ByteArrayOutputStream()
    out.short(0x1234)
    out.short(if (response) 0x8180 else 0x0100)
    out.short(1)
    out.short(answers)
    out.short(0)
    out.short(0)
    name.split('.').forEach {
        out.write(it.length)
        out.write(it.toByteArray())
    }
    out.write(0)
    out.short(type)
    out.short(1)
    repeat(answers) {
        out.short(0xc00c)
        out.short(1)
        out.short(1)
        out.short(ttl shr 16)
        out.short(ttl)
        out.short(4)
        out.write(byteArrayOf(93, 184.toByte(), 216.toByte(), 34))
    }
    return out.toByteArray()
}

/** An IP packet with a UDP or, for [protocol] 6, a stand-in TCP header. */
internal fun ip(
    payload: ByteArray,
    source: String = APP,
    sourcePort: Int = 40_000,
    destination: String = RESOLVER,
    destinationPort: Int = 53,
    protocol: Int = 17,
): ByteArray {
    val from = InetAddress.getByName(source).address
    val to = InetAddress.getByName(destination).address
    val out = ByteArrayOutputStream()
    if (from.size == 4) {
        out.write(0x45)
        out.write(0)
        out.short(28 + payload.size)
        out.short(0)
        out.short(0x4000)
        out.write(64)
        out.write(protocol)
        out.short(0)
    } else {
        out.write(0x60)
        out.write(0)
        out.short(0)
        out.short(8 + payload.size)
        out.write(protocol)
        out.write(64)
    }
    out.write(from)
    out.write(to)
    out.short(sourcePort)
    out.short(destinationPort)
    out.short(8 + payload.size)
    out.short(0)
    out.write(payload)
    return out.toByteArray()
}

/** The ones' complement sum of a UDP packet with its pseudo header: 0xffff if the checksum is right. */
internal fun udpSum(packet: ByteArray): Int {
    val version = packet[0].toInt() shr 4 and 15
    val transport = if (version == 4) 20 else 40
    val addresses = if (version == 4) packet.copyOfRange(12, 20) else packet.copyOfRange(8, 40)
    val segment = packet.copyOfRange(transport, packet.size)
    val bytes = addresses + byteArrayOf(0, 17, (segment.size shr 8).toByte(), segment.size.toByte()) + segment
    var total = 0
    for (i in bytes.indices) total += (bytes[i].toInt() and 0xff) shl if (i % 2 == 0) 8 else 0
    while (total > 0xffff) total = (total and 0xffff) + (total shr 16)
    return total
}
