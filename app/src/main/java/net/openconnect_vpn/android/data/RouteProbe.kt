package net.openconnect_vpn.android.data

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Opens a connection and looks at which address it left from: the tunnel's own
 * address means it went through the VPN, any other that it went direct.
 */
object RouteProbe {
    enum class Outcome { Vpn, Direct, Unreachable }

    data class Result(
        val destination: String,
        val remoteIp: String?,
        val localIp: String?,
        val outcome: Outcome,
    ) {
        /** The name to list as direct, when it went through the VPN. */
        val suggestion: String? get() = if (outcome == Outcome.Vpn) DirectDomains.normalizeHost(destination) else null
    }

    /** Sites to try, as on the iOS app: a service of each kind that mainland China uses every day. */
    val presets = listOf(
        "WeChat" to "szshort.weixin.qq.com",
        "Alipay" to "mobilegw.alipay.com",
        "Baidu" to "www.baidu.com",
        "Taobao" to "m.taobao.com",
        "Douyin" to "aweme.snssdk.com",
        "Amap (Gaode)" to "restapi.amap.com",
        "Pinduoduo" to "mobile.yangkeduo.com",
        "JD.com" to "api.m.jd.com",
        "QQ" to "im.qq.com",
        "Meituan" to "api.mobile.meituan.com",
        "Bilibili" to "www.bilibili.com",
    )

    fun classify(local: ByteArray?, tunnel: List<ByteArray>): Outcome = when {
        local == null -> Outcome.Unreachable
        tunnel.any { it.contentEquals(local) } -> Outcome.Vpn
        else -> Outcome.Direct
    }

    /** The tunnel's own addresses, from the session's IPv4 address and IPv6 `address/prefix`. */
    fun tunnelAddresses(ipv4: String?, ipv6: String?): List<ByteArray> =
        listOfNotNull(ipv4, ipv6?.substringBefore('/')).mapNotNull { DirectDomains.literal(it.trim()) }

    /** What a name or address typed in the box means, or null. */
    fun destination(input: String): String? {
        val text = input.trim()
        return DirectDomains.normalizeHost(text) ?: text.takeIf { DirectDomains.literal(it) != null }
    }

    /** Blocks for up to [TIMEOUT_MS]. The name is looked up as any app would, so through the VPN's DNS. */
    fun run(destination: String, tunnel: List<ByteArray>, port: Int = 443): Result {
        val socket = Socket()
        return try {
            val address = InetAddress.getAllByName(destination).first()
            socket.connect(InetSocketAddress(address, port), TIMEOUT_MS)
            val local = socket.localAddress?.address
            Result(destination, address.hostAddress, socket.localAddress?.hostAddress, classify(local, tunnel))
        } catch (_: Exception) {
            Result(destination, null, null, Outcome.Unreachable)
        } finally {
            runCatching { socket.close() }
        }
    }

    const val TIMEOUT_MS = 8_000
}
