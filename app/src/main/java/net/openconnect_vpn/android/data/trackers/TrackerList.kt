package net.openconnect_vpn.android.data.trackers

import org.json.JSONArray
import org.json.JSONObject

/**
 * DuckDuckGo's app tracker list with the rules it ships against breakage.
 * A name is matched by itself and by each of its parent domains, the most specific entry winning.
 */
class TrackerList internal constructor(
    /** When DuckDuckGo made the list, in milliseconds. */
    val version: Long,
    /** By domain: the company that owns it, or null for a domain the list says to leave alone. */
    private val trackers: Map<String, Tracker>,
    /** The company of each app the list knows. */
    private val appOwners: Map<String, String>,
    private val exceptions: Map<String, Set<String>>,
    private val excludedApps: Set<String>,
) {
    internal data class Tracker(val owner: String, val block: Boolean)

    val domainCount: Int = trackers.values.count { it.block }

    /** True if lookups of [host] are blocked for apps that no rule lets through. */
    fun isTracker(host: String): Boolean = entry(host)?.block == true

    /** True if one of the apps sharing a user id may reach [host] although it is a tracker. */
    fun allows(host: String, packages: Collection<String>): Boolean {
        val owner = entry(host)?.owner
        return packages.any { it in excludedApps || (owner != null && appOwners[it] == owner) } ||
            domainSuffixes(host).any { domain -> exceptions[domain]?.let { apps -> packages.any(apps::contains) } == true }
    }

    private fun entry(host: String): Tracker? = domainSuffixes(host).firstNotNullOfOrNull(trackers::get)

    companion object {
        /** Throws `JSONException` if a file is not what it should be. */
        fun parse(blocklist: String, exceptionRules: String, exclusions: String): TrackerList {
            val list = JSONObject(blocklist)
            val trackers = list.getJSONObject("trackers")
            val owners = list.getJSONObject("packageNames")
            return TrackerList(
                version = list.optLong("version"),
                trackers = trackers.keys().asSequence().associateWith { domain ->
                    val tracker = trackers.getJSONObject(domain)
                    Tracker(tracker.getJSONObject("owner").getString("name"), tracker.getString("default") == "block")
                },
                appOwners = owners.keys().asSequence().associateWith(owners::getString),
                exceptions = JSONObject(exceptionRules).getJSONArray("rules").objects()
                    .associate { rule -> rule.getString("rule") to rule.getJSONArray("packageNames").strings().toSet() },
                excludedApps = JSONObject(exclusions).getJSONArray("unprotectedApps").objects()
                    .map { it.getString("packageName") }.toSet(),
            )
        }

        private fun JSONArray.objects() = (0 until length()).map(::getJSONObject)

        private fun JSONArray.strings() = (0 until length()).map(::getString)
    }
}

/** "a.b.c", then "b.c", then "c". */
internal fun domainSuffixes(host: String): Sequence<String> =
    generateSequence(host) { it.substringAfter('.', "").ifEmpty { null } }
