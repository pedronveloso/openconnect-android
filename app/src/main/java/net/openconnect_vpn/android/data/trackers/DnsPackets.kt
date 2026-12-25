package net.openconnect_vpn.android.data.trackers

import java.net.InetAddress
import java.net.InetSocketAddress

private const val UDP = 17
private const val TCP = 6
private const val DNS_PORT = 53
private const val DNS_OVER_TLS_PORT = 853
private const val UDP_HEADER = 8
private const val DNS_HEADER = 12
private const val TYPE_A = 1
private const val TYPE_AAAA = 28
private const val TYPE_OPT = 41

/** The IP and transport headers of a packet, as far as the DNS filter needs them. */
internal class Headers(
    val version: Int,
    val protocol: Int,
    /** Where the UDP or TCP header starts. */
    val transport: Int,
    val source: InetSocketAddress,
    val destination: InetSocketAddress,
)

/** A name asked for over UDP. [questionEnd] is the offset in the packet just past the question. */
internal class DnsQuestion(val headers: Headers, val name: String, val type: Int, val questionEnd: Int)

/** Reads and writes the DNS packets passing through the tunnel. Fragments and IPv6 extension headers are not read. */
internal object DnsPackets {
    fun headers(packet: ByteArray): Headers? {
        if (packet.size < 20) return null
        val version = packet[0].toInt() and 0xff shr 4
        val transport: Int
        val protocol: Int
        val addresses: Int
        val addressSize: Int
        when (version) {
            4 -> {
                transport = (packet[0].toInt() and 15) * 4
                if (transport < 20 || u16(packet, 6) and 0x3fff != 0) return null
                protocol = packet[9].toInt() and 0xff
                addresses = 12
                addressSize = 4
            }

            6 -> {
                if (packet.size < 40) return null
                transport = 40
                protocol = packet[6].toInt() and 0xff
                addresses = 8
                addressSize = 16
            }

            else -> return null
        }
        if ((protocol != UDP && protocol != TCP) || packet.size < transport + UDP_HEADER) return null
        fun address(at: Int, port: Int) =
            InetSocketAddress(InetAddress.getByAddress(packet.copyOfRange(at, at + addressSize)), port)
        return Headers(
            version,
            protocol,
            transport,
            address(addresses, u16(packet, transport)),
            address(addresses + addressSize, u16(packet, transport + 2)),
        )
    }

    fun isDnsOverTls(headers: Headers) = headers.protocol == TCP && headers.destination.port == DNS_OVER_TLS_PORT

    /** The question of an outgoing query to port 53, or null if this is something else. */
    fun query(packet: ByteArray): DnsQuestion? = question(packet, response = false)

    /** The question of an incoming answer from port 53. */
    fun response(packet: ByteArray): DnsQuestion? = question(packet, response = true)

    private fun question(packet: ByteArray, response: Boolean): DnsQuestion? {
        val headers = headers(packet) ?: return null
        val port = if (response) headers.source.port else headers.destination.port
        if (headers.protocol != UDP || port != DNS_PORT) return null
        val dns = headers.transport + UDP_HEADER
        if (packet.size < dns + DNS_HEADER) return null
        val flags = u16(packet, dns + 2)
        if ((flags and 0x8000 != 0) != response || u16(packet, dns + 4) != 1) return null

        val name = StringBuilder()
        var at = dns + DNS_HEADER
        while (true) {
            if (at >= packet.size) return null
            val length = packet[at++].toInt() and 0xff
            if (length == 0) break
            // a question has no earlier name to point back to
            if (length > 63 || at + length > packet.size || name.length + length > 253) return null
            if (name.isNotEmpty()) name.append('.')
            repeat(length) { name.append((packet[at++].toInt() and 0xff).toChar().lowercaseChar()) }
        }
        if (at + 4 > packet.size || name.isEmpty()) return null
        return DnsQuestion(headers, name.toString(), u16(packet, at), at + 4)
    }

    /**
     * The answer given for a blocked name: the unspecified address for A and AAAA, nothing for other types.
     * It lives for zero seconds, so the next attempt asks again and is counted.
     */
    fun blockedReply(query: ByteArray, question: DnsQuestion): ByteArray {
        val headers = question.headers
        val dns = headers.transport + UDP_HEADER
        val addressSize = when (question.type) {
            TYPE_A -> 4
            TYPE_AAAA -> 16
            else -> 0
        }
        val answerSize = if (addressSize > 0) 12 + addressSize else 0
        val ipHeader = if (headers.version == 4) 20 else 40
        val questionSize = question.questionEnd - dns - DNS_HEADER
        val udpLength = UDP_HEADER + DNS_HEADER + questionSize + answerSize
        val reply = ByteArray(ipHeader + udpLength)

        val source = headers.destination.address.address
        val destination = headers.source.address.address
        if (headers.version == 4) {
            reply[0] = 0x45
            put16(reply, 2, reply.size)
            reply[8] = 64
            reply[9] = UDP.toByte()
            source.copyInto(reply, 12)
            destination.copyInto(reply, 16)
            put16(reply, 10, checksum(sum(reply, 0, 20)))
        } else {
            reply[0] = 0x60
            put16(reply, 4, udpLength)
            reply[6] = UDP.toByte()
            reply[7] = 64
            source.copyInto(reply, 8)
            destination.copyInto(reply, 24)
        }
        put16(reply, ipHeader, headers.destination.port)
        put16(reply, ipHeader + 2, headers.source.port)
        put16(reply, ipHeader + 4, udpLength)

        val out = ipHeader + UDP_HEADER
        query.copyInto(reply, out, dns, dns + 2)
        // a response, with recursion available, keeping the query's "recursion desired"
        put16(reply, out + 2, 0x8080 or (u16(query, dns + 2) and 0x0100))
        put16(reply, out + 4, 1)
        put16(reply, out + 6, if (addressSize > 0) 1 else 0)
        query.copyInto(reply, out + DNS_HEADER, dns + DNS_HEADER, question.questionEnd)
        if (addressSize > 0) {
            val answer = out + DNS_HEADER + questionSize
            put16(reply, answer, 0xc000 or DNS_HEADER)
            put16(reply, answer + 2, question.type)
            put16(reply, answer + 4, 1)
            put16(reply, answer + 10, addressSize)
        }
        setUdpChecksum(reply, headers.version, ipHeader)
        return reply
    }

    /**
     * The same answer with every record living for zero seconds, so that Android does not serve it from its
     * cache, which all apps share, to an app it is not allowed for. Null if the answer cannot be read.
     */
    fun withoutCaching(packet: ByteArray, question: DnsQuestion): ByteArray? {
        val dns = question.headers.transport + UDP_HEADER
        val records = u16(packet, dns + 6) + u16(packet, dns + 8) + u16(packet, dns + 10)
        val result = packet.copyOf()
        var at = question.questionEnd
        repeat(records) {
            // the record's name: labels, ending in a zero or in a pointer
            while (true) {
                if (at >= result.size) return null
                val length = result[at].toInt() and 0xff
                if (length == 0) {
                    at++
                    break
                }
                if (length >= 0xc0) {
                    at += 2
                    break
                }
                at += length + 1
            }
            if (at + 10 > result.size) return null
            // the TTL field of an OPT record holds flags
            if (u16(result, at) != TYPE_OPT) result.fill(0, at + 4, at + 8)
            at += 10 + u16(result, at + 8)
        }
        if (at > result.size) return null
        setUdpChecksum(result, question.headers.version, question.headers.transport)
        return result
    }

    private fun setUdpChecksum(packet: ByteArray, version: Int, transport: Int) {
        val length = u16(packet, transport + 4)
        if (transport + length > packet.size) return
        put16(packet, transport + 6, 0)
        val addresses = if (version == 4) sum(packet, 12, 8) else sum(packet, 8, 32)
        val value = checksum(addresses + UDP + length + sum(packet, transport, length))
        // zero means "no checksum"
        put16(packet, transport + 6, if (value == 0) 0xffff else value)
    }

    private fun sum(bytes: ByteArray, from: Int, length: Int): Long {
        var total = 0L
        var at = from
        while (at + 1 < from + length) {
            total += u16(bytes, at)
            at += 2
        }
        if (at < from + length) total += (bytes[at].toInt() and 0xff) shl 8
        return total
    }

    private fun checksum(sum: Long): Int {
        var total = sum
        while (total shr 16 != 0L) total = (total and 0xffff) + (total shr 16)
        return total.toInt().inv() and 0xffff
    }

    fun u16(bytes: ByteArray, at: Int) = (bytes[at].toInt() and 0xff shl 8) or (bytes[at + 1].toInt() and 0xff)

    private fun put16(bytes: ByteArray, at: Int, value: Int) {
        bytes[at] = (value shr 8).toByte()
        bytes[at + 1] = value.toByte()
    }
}
