package net.openconnect_vpn.android.data

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.core.content.edit
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** What the connection takes out of the tunnel, and what it is made of. */
class DirectRoutes(
    val ranges: List<Cidr>,
    val hostCount: Int,
    val addressCount: Int,
    val chinaCount: Int,
    val droppedCount: Int,
)

/**
 * Works out the ranges a profile sends direct: the mainland China ranges and the
 * addresses of its listed sites. Sites are looked up on the network under the VPN,
 * so the answers are the ones a local resolver gives.
 */
object DirectSites {
    private const val LOOKUP_SECONDS = 8L
    private const val LOOKUP_THREADS = 8

    /** The sites in use: the bundled list, if on, then the profile's own. */
    fun hosts(context: Context, prefs: SharedPreferences): List<String> {
        val own = DirectDomains.parseHosts(prefs.getString(ProfileSettings.DIRECT_LIST, "").orEmpty())
        val bundled = if (prefs.getBoolean(ProfileSettings.DIRECT_BUNDLED, true)) bundledHosts(context) else emptyList()
        return (own + bundled).distinct()
    }

    fun bundledHosts(context: Context): List<String> =
        context.assets.open("direct-domains.txt").use { DirectDomains.parseHosts(it.readBytes().decodeToString()) }

    /**
     * The ranges to leave out of the tunnel, or null if the profile does not use the
     * feature. Blocks on the network, so call it from a background thread.
     * [dns] are the servers that must stay in the tunnel.
     */
    @JvmStatic
    fun routes(
        context: Context,
        prefs: SharedPreferences,
        dns: List<String>,
        ipv6: Boolean,
        lookUp: Boolean,
    ): DirectRoutes? {
        if (!prefs.getBoolean(ProfileSettings.DIRECT_SITES, false)) return null
        val protected = dns.mapNotNull(DirectDomains::literal)
        val china = if (prefs.getBoolean(ProfileSettings.DIRECT_CHINA_RANGES, false)) {
            val ranges = ChinaRoutes.load(context)
            ranges.ipv4 + if (ipv6) ranges.ipv6 else emptyList()
        } else {
            emptyList()
        }
        val hosts = hosts(context, prefs)
        val sites = resolveOrRemember(context, prefs, hosts, lookUp).filter { ipv6 || !it.ipv6 }
        val wanted = china + sites
        val all = wanted.filter { range -> protected.none { DirectDomains.contains(range, it) } }
        return DirectRoutes(all, hosts.size, sites.size, china.size, wanted.size - all.size)
    }

    private fun resolveOrRemember(
        context: Context,
        prefs: SharedPreferences,
        hosts: List<String>,
        lookUp: Boolean,
    ): List<Cidr> {
        if (hosts.isEmpty()) return emptyList()
        // a rebuild for another reason keeps the answers of the last lookup
        val fresh = if (lookUp) resolve(context, hosts) else emptyList()
        if (fresh.isNotEmpty()) {
            prefs.edit { putString(ProfileSettings.DIRECT_RESOLVED, fresh.joinToString("\n")) }
            return fresh
        }
        // offline or blocked: keep what the last connection found
        return prefs.getString(ProfileSettings.DIRECT_RESOLVED, "").orEmpty().lineSequence()
            .mapNotNull(DirectDomains::parseCidr).toList()
    }

    /** Single-address ranges, public ones only, at most [DirectDomains.MAX_RESOLVED_ADDRESSES]. */
    fun resolve(context: Context, hosts: List<String>): List<Cidr> {
        // never through the VPN: its resolver would give the answers of the far end
        val network = underlyingNetwork(context) ?: return emptyList()
        val names = hosts.flatMap { if (it.startsWith("www.")) listOf(it) else listOf(it, "www.$it") }.distinct()
        val pool = Executors.newFixedThreadPool(LOOKUP_THREADS)
        try {
            val answers = pool.invokeAll(names.map { name -> Callable { lookup(network, name) } }, LOOKUP_SECONDS, TimeUnit.SECONDS)
            val result = LinkedHashSet<Cidr>()
            for (answer in answers) {
                if (answer.isCancelled) continue
                for (route in runCatching { answer.get() }.getOrDefault(emptyList())) {
                    if (result.size >= DirectDomains.MAX_RESOLVED_ADDRESSES) return result.toList()
                    result.add(route)
                }
            }
            return result.toList()
        } finally {
            pool.shutdownNow()
        }
    }

    private fun lookup(network: Network, name: String): List<Cidr> {
        val addresses = try {
            network.getAllByName(name)
        } catch (_: Exception) {
            return emptyList()
        }
        return addresses.mapNotNull { DirectDomains.hostRoute(it.address) }
    }

    /** A connected network that is not a VPN, or null if there is none. */
    private fun underlyingNetwork(context: Context): Network? {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val candidates = manager.allNetworks.mapNotNull { network ->
            manager.getNetworkCapabilities(network)?.takeIf {
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            }?.let { network to it }
        }
        // one the system has checked reaches the internet comes first
        return (candidates.firstOrNull { it.second.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) }
            ?: candidates.firstOrNull())?.first
    }
}
