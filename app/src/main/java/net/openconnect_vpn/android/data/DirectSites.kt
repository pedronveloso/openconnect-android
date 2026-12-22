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

/** A listed site and the addresses it was found at. */
data class ResolvedSite(val host: String, val addresses: List<Cidr>)

/** What the connection takes out of the tunnel, and what it is made of. */
class DirectRoutes(
    /** Every range to leave out, once, in the order of [sites]. */
    val ranges: List<Cidr>,
    val sites: List<ResolvedSite>,
    val hostCount: Int,
    val addressCount: Int,
    /** Ranges kept in the tunnel because they hold one of its DNS servers. */
    val droppedCount: Int,
    /** Addresses found but left out, as there is a limit on how many are taken. */
    val truncatedCount: Int,
)

/** The answer of a lookup of listed sites. */
class Lookup(val sites: List<ResolvedSite>, val truncated: Int)

/**
 * Works out the ranges a profile sends direct: the addresses of its listed sites.
 * Sites are looked up on the network under the VPN, so the answers are the ones a
 * local resolver gives. The addresses of each site are kept with it, so they can be
 * shown and checked.
 */
object DirectSites {
    private const val LOOKUP_SECONDS = 8L
    private const val LOOKUP_THREADS = 8
    private const val PROBE_HOSTS = 3

    /** The sites a new profile starts with: the ones the site test tries, which a person has seen go direct. */
    val starter: List<String> = RouteProbe.presets.map { it.second }

    /** What the service is called, for a site that ships with the app. */
    fun nameOf(host: String): String? = RouteProbe.presets.firstOrNull { it.second == host }?.first

    fun ownHosts(prefs: SharedPreferences): List<String> =
        DirectDomains.parseHosts(prefs.getString(ProfileSettings.DIRECT_LIST, "").orEmpty())

    /** The sites of the list that are switched off. */
    fun offHosts(prefs: SharedPreferences): Set<String> =
        DirectDomains.parseHosts(prefs.getString(ProfileSettings.DIRECT_OFF, "").orEmpty()).toSet()

    /** The sites in use: those of the list that are not switched off. */
    fun hosts(prefs: SharedPreferences): List<String> {
        val off = offHosts(prefs)
        return ownHosts(prefs).filter { it !in off }
    }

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
        val hosts = hosts(prefs)
        val found = resolveOrRemember(context, prefs, hosts, lookUp)
        val sites = withExtras(prefs, found.sites).map { site -> ResolvedSite(site.host, site.addresses.filter { ipv6 || !it.ipv6 }) }
        val addresses = sites.flatMap { it.addresses }.distinct()
        val blocks = addresses.map(DirectDomains::block).distinct()
        val all = blocks.filter { range -> protected.none { DirectDomains.contains(range, it) } }
        return DirectRoutes(all, sites, hosts.size, addresses.size, blocks.size - all.size, found.truncated)
    }

    /** What the last lookup found for the sites in use, and the addresses added from the site test. */
    fun remembered(prefs: SharedPreferences, hosts: List<String>): Map<String, List<Cidr>> {
        val stored = parseAddresses(prefs.getString(ProfileSettings.DIRECT_ADDRESSES, "").orEmpty())
        val extra = extras(prefs)
        return hosts.mapNotNull { host ->
            (stored[host].orEmpty() + extra[host].orEmpty()).distinct().takeIf { it.isNotEmpty() }?.let { host to it }
        }.toMap()
    }

    /** The addresses added from the site test, for each site. */
    fun extras(prefs: SharedPreferences): Map<String, List<Cidr>> =
        parseAddresses(prefs.getString(ProfileSettings.DIRECT_EXTRA, "").orEmpty())

    /** Keeps [address] among those of [host], so that it goes direct whatever a lookup finds. */
    fun addExtra(prefs: SharedPreferences, host: String, address: Cidr) {
        val all = extras(prefs).toMutableMap()
        all[host] = (all[host].orEmpty() + address).distinct()
        prefs.edit { putString(ProfileSettings.DIRECT_EXTRA, formatAddresses(all.map { ResolvedSite(it.key, it.value) })) }
    }

    private fun withExtras(prefs: SharedPreferences, sites: List<ResolvedSite>): List<ResolvedSite> {
        val extra = extras(prefs)
        return sites.map { ResolvedSite(it.host, (it.addresses + extra[it.host].orEmpty()).distinct()) }
    }

    /** When the last lookup was done, or null if there has been none. */
    fun lookedUpAt(prefs: SharedPreferences): Long? =
        prefs.getLong(ProfileSettings.DIRECT_ADDRESSES_AT, 0L).takeIf { it > 0 }

    private fun resolveOrRemember(
        context: Context,
        prefs: SharedPreferences,
        hosts: List<String>,
        lookUp: Boolean,
    ): Lookup {
        if (hosts.isEmpty()) return Lookup(emptyList(), 0)
        // a rebuild for another reason keeps the answers of the last lookup
        val fresh = if (lookUp) resolve(context, hosts) else null
        if (fresh != null) return remember(prefs, hosts, fresh)
        // offline or blocked: keep what the last connection found
        val stored = remembered(prefs, hosts)
        return Lookup(hosts.map { ResolvedSite(it, stored[it].orEmpty()) }, 0)
    }

    /** Stores the fresh answers; a site that found nothing this time keeps what it had. */
    private fun remember(prefs: SharedPreferences, hosts: List<String>, fresh: Lookup): Lookup {
        val stored = parseAddresses(prefs.getString(ProfileSettings.DIRECT_ADDRESSES, "").orEmpty())
        val now = fresh.sites.associate { it.host to it.addresses }
        val merged = hosts.map { host ->
            ResolvedSite(host, now[host].orEmpty().ifEmpty { stored[host].orEmpty() })
        }
        if (now.values.any { it.isNotEmpty() }) {
            prefs.edit {
                putString(ProfileSettings.DIRECT_ADDRESSES, formatAddresses(merged))
                putLong(ProfileSettings.DIRECT_ADDRESSES_AT, System.currentTimeMillis())
            }
        }
        return Lookup(merged, fresh.truncated)
    }

    /** One line per site: the name, a tab, then its addresses separated by commas. */
    fun formatAddresses(sites: List<ResolvedSite>): String = sites
        .filter { it.addresses.isNotEmpty() }
        .joinToString(separator = "") { site -> "${site.host}\t${site.addresses.joinToString(",")}\n" }

    /** What [formatAddresses] wrote. Lines of any other shape, such as an older list of bare ranges, are skipped. */
    fun parseAddresses(text: String): Map<String, List<Cidr>> {
        val result = LinkedHashMap<String, List<Cidr>>()
        for (line in text.lineSequence()) {
            val parts = line.split('\t')
            if (parts.size != 2) continue
            val host = DirectDomains.normalizeHost(parts[0]) ?: continue
            val addresses = parts[1].split(',').mapNotNull { DirectDomains.parseCidr(it.trim()) }
            if (addresses.isNotEmpty()) result[host] = addresses
        }
        return result
    }

    /**
     * Single-address ranges for each site, public ones only, at most
     * [DirectDomains.MAX_RESOLVED_ADDRESSES] in all; the rest are counted in [Lookup.truncated].
     * Null if no network outside the VPN answered.
     */
    fun resolve(context: Context, hosts: List<String>): Lookup? {
        // never through the VPN: its resolver would give the answers of the far end
        val network = resolvingNetwork(context, hosts.take(PROBE_HOSTS)) ?: return null
        val names = hosts.flatMap { host ->
            if (host.startsWith("www.")) listOf(host to host) else listOf(host to host, host to "www.$host")
        }.distinctBy { it.second }
        val pool = Executors.newFixedThreadPool(LOOKUP_THREADS)
        try {
            val answers = pool.invokeAll(names.map { (_, name) -> Callable { lookup(network, name) } }, LOOKUP_SECONDS, TimeUnit.SECONDS)
            val bySite = LinkedHashMap<String, LinkedHashSet<Cidr>>()
            hosts.forEach { bySite[it] = LinkedHashSet() }
            var kept = 0
            var truncated = 0
            names.forEachIndexed { index, (host, _) ->
                val answer = answers[index]
                if (answer.isCancelled) return@forEachIndexed
                for (route in runCatching { answer.get() }.getOrDefault(emptyList())) {
                    val site = bySite.getValue(host)
                    if (route in site) continue
                    if (kept >= DirectDomains.MAX_RESOLVED_ADDRESSES) {
                        truncated++
                    } else {
                        site.add(route)
                        kept++
                    }
                }
            }
            return Lookup(bySite.map { (host, addresses) -> ResolvedSite(host, addresses.toList()) }, truncated)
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

    /**
     * The network to look names up on: one that is not a VPN and answers a lookup of
     * one of the [probes]. A phone can have Wi-Fi and cellular up together, and the one that comes
     * first is not always the one with working DNS, so each is tried in turn.
     */
    private fun resolvingNetwork(context: Context, probes: List<String>): Network? =
        candidateNetworks(context).firstOrNull { network ->
            probes.any { probe ->
                try {
                    network.getAllByName(probe).isNotEmpty()
                } catch (_: Exception) {
                    false
                }
            }
        }

    /** Connected networks that are not a VPN, the likeliest default first. */
    private fun candidateNetworks(context: Context): List<Network> {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return emptyList()
        val found = manager.allNetworks.mapNotNull { network ->
            manager.getNetworkCapabilities(network)?.takeIf {
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            }?.let { network to it }
        }
        // the default network, while the VPN is not up yet; then a checked one, wired or Wi-Fi before cellular
        val default = manager.activeNetwork
        return found.sortedBy { (network, caps) ->
            when {
                network == default -> 0
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> 1
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> 2
                    else -> 3
                }
                else -> 4
            }
        }.map { it.first }
    }
}
