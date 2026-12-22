package net.openconnect_vpn.android.data

import java.net.IDN
import java.net.InetAddress

/** An address range to keep out of the tunnel. */
data class Cidr(val address: String, val length: Int) {
    val ipv6: Boolean get() = address.contains(':')
    override fun toString() = "$address/$length"

    /** The address alone for a single address, else the range. */
    val display: String get() = if (length == (if (ipv6) 128 else 32)) address else toString()
}

/**
 * Parsing and checks for the sites that go direct. Names are never matched
 * against traffic: they are turned into addresses, and the addresses are
 * excluded from the tunnel.
 */
object DirectDomains {
    const val MAX_RESOLVED_ADDRESSES = 256

    /**
     * A bare lower-case hostname from what was typed or pasted, or null. A scheme,
     * credentials, port, path, a leading `*.` or dot and a trailing dot are dropped.
     * IP literals are not hostnames.
     */
    fun normalizeHost(input: String): String? {
        var text = input.trim().lowercase()
        text = text.substringAfter("://")
        text = text.substringBefore('/').substringBefore('?').substringBefore('#')
        text = text.substringAfterLast('@')
        if (!text.startsWith("[")) text = text.substringBefore(':')
        text = text.removePrefix("*.").trim('.')
        if (text.isEmpty()) return null
        val ascii = try {
            IDN.toASCII(text)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val labels = ascii.split('.')
        val valid = ascii.length in 1..253 && labels.size >= 2 && labels.all { label ->
            label.length in 1..63 && !label.startsWith('-') && !label.endsWith('-') &&
                label.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }
        }
        // a numeric last label is an address, not a name
        return ascii.takeIf { valid && !labels.last().all { it in '0'..'9' } }
    }

    /** The hostnames in a text list, in order, without repeats. Blank lines and `#` comments are skipped. */
    fun parseHosts(text: String): List<String> = text.removePrefix("\uFEFF")
        .lineSequence()
        .map { it.substringBefore('#') }
        .mapNotNull(::normalizeHost)
        .distinct()
        .toList()

    fun formatHosts(hosts: Collection<String>): String = hosts.joinToString(separator = "") { "$it\n" }

    fun parseCidr(text: String): Cidr? {
        val parts = text.split('/')
        if (parts.size != 2) return null
        val length = parts[1].toIntOrNull() ?: return null
        val address = literal(parts[0]) ?: return null
        val max = if (address.size == 4) 32 else 128
        if (length !in 0..max) return null
        return Cidr(parts[0].lowercase(), length)
    }

    /** The bytes of an IP literal, or null. Never asks the network. */
    fun literal(text: String): ByteArray? = when {
        ':' in text -> if (text.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' || it == ':' || it == '.' }) {
            try {
                InetAddress.getByName(text).address.takeIf { it.size == 16 }
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        else -> {
            val octets = text.split('.')
            if (octets.size == 4 && octets.all { it.length in 1..3 && it.all(Char::isDigit) }) {
                val values = octets.map { it.toInt() }
                if (values.all { it in 0..255 }) ByteArray(4) { values[it].toByte() } else null
            } else {
                null
            }
        }
    }

    /**
     * Only addresses a public site can have. Private, loopback, link-local,
     * documentation and other special ranges keep their normal route.
     */
    fun isPublicUnicast(address: ByteArray): Boolean {
        fun u(i: Int) = address[i].toInt() and 0xFF
        return when (address.size) {
            4 -> {
                val a = u(0)
                val b = u(1)
                val c = u(2)
                a in 1..223 && a != 10 && a != 127 &&
                    !(a == 100 && b in 64..127) &&
                    !(a == 169 && b == 254) &&
                    !(a == 172 && b in 16..31) &&
                    !(a == 192 && (b == 168 || (b == 0 && c in intArrayOf(0, 2)))) &&
                    !(a == 198 && (b == 18 || b == 19 || (b == 51 && c == 100))) &&
                    !(a == 203 && b == 0 && c == 113)
            }

            16 -> u(0) in 0x20..0x3f &&
                !(u(0) == 0x20 && u(1) == 0x01 && (u(2) == 0x0d && u(3) == 0xb8 || u(2) == 0x00)) &&
                !(u(0) == 0x20 && u(1) == 0x02) &&
                !(u(0) == 0x3f && u(1) == 0xff && u(2) < 0x10)

            else -> false
        }
    }

    /** True if [cidr] contains [address]. Families must match. */
    fun contains(cidr: Cidr, address: ByteArray): Boolean {
        val base = literal(cidr.address) ?: return false
        if (base.size != address.size) return false
        var bits = cidr.length
        for (i in base.indices) {
            if (bits <= 0) return true
            val mask = if (bits >= 8) 0xFF else (0xFF shl (8 - bits)) and 0xFF
            if ((base[i].toInt() and mask) != (address[i].toInt() and mask)) return false
            bits -= 8
        }
        return true
    }

    /**
     * The block around a single address: its /24, or /48 for IPv6. A site answers with different
     * servers of the same network depending on who asks, so the address found outside the VPN is
     * rarely the one the VPN's DNS gives. A range that is not a single address is kept as it is.
     */
    fun block(address: Cidr): Cidr {
        val single = if (address.ipv6) 128 else 32
        if (address.length != single) return address
        val bytes = literal(address.address) ?: return address
        val length = if (address.ipv6) BLOCK_V6 else BLOCK_V4
        for (i in bytes.indices) {
            val keep = (length - i * 8).coerceIn(0, 8)
            bytes[i] = (bytes[i].toInt() and (0xFF shl (8 - keep)) and 0xFF).toByte()
        }
        val text = InetAddress.getByAddress(bytes).hostAddress ?: return address
        return Cidr(text, length)
    }

    const val BLOCK_V4 = 24
    const val BLOCK_V6 = 48

    /** A single-address range for [address], or null if it is not public. */
    fun hostRoute(address: ByteArray): Cidr? {
        if (!isPublicUnicast(address)) return null
        val text = InetAddress.getByAddress(address).hostAddress ?: return null
        return Cidr(text, address.size * 8)
    }
}
