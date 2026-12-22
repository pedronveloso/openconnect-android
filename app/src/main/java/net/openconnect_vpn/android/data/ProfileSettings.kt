package net.openconnect_vpn.android.data

import android.content.SharedPreferences
import androidx.core.content.edit

/** The keys of a profile's preferences, and what each starts out as. */
object ProfileSettings {
    const val NAME = "profile_name"
    const val PROTOCOL = "vpn_protocol"
    const val SERVER = "server_address"
    const val CA_CERTIFICATE = "ca_certificate"
    const val USER_CERTIFICATE = "user_certificate"
    const val PRIVATE_KEY = "private_key"
    const val SOFTWARE_TOKEN = "software_token"
    const val TOKEN = "token_string"
    const val BATCH_MODE = "batch_mode"
    const val NO_USERNAME_CACHE = "disable_username_caching"
    const val DTLS = "use_dtls"
    const val PFS = "require_pfs"
    const val NO_XML_POST = "disable_xml_post"
    const val SNI = "sni"
    const val DPD_OVERRIDE = "dpd_override"
    const val DPD_VALUE = "dpd_value"
    const val REPORTED_OS = "reported_os"
    const val USER_AGENT_OVERRIDE = "reported_user_agent_override"
    const val USER_AGENT = "reported_user_agent"
    const val CSD_WRAPPER = "custom_csd_wrapper"
    const val ROUTES = "split_tunnel_mode"
    const val ROUTE_NETWORKS = "split_tunnel_networks"
    const val DIRECT_SITES = "direct_sites"
    const val DIRECT_LIST = "direct_sites_list"

    /** The sites of the list that are switched off, one name per line. */
    const val DIRECT_OFF = "direct_sites_off"

    /** The addresses each site was found at, one site per line. The connection reads this when it cannot look names up. */
    const val DIRECT_ADDRESSES = "direct_sites_addresses"

    /** Addresses added from the site test, one site per line, in the same format. They are kept when a lookup finds others. */
    const val DIRECT_EXTRA = "direct_sites_extra"

    /** When the addresses were looked up, in milliseconds. */
    const val DIRECT_ADDRESSES_AT = "direct_sites_addresses_at"

    /** Keys of settings that no longer exist, removed from the profiles that still have them. */
    private val removedKeys = listOf("direct_china_ranges", "direct_sites_resolved")

    /** Text settings. The server and the name are given when a profile is made. */
    val textDefaults: Map<String, String> = mapOf(
        PROTOCOL to "anyconnect",
        CA_CERTIFICATE to "",
        USER_CERTIFICATE to "",
        PRIVATE_KEY to "",
        SOFTWARE_TOKEN to "disabled",
        TOKEN to "",
        BATCH_MODE to "disabled",
        SNI to "",
        DPD_VALUE to "",
        REPORTED_OS to "android",
        USER_AGENT to "OpenConnect VPN Agent (Java)",
        CSD_WRAPPER to "",
        ROUTES to "auto",
        ROUTE_NETWORKS to "",
        // a new profile starts with the sites that were seen going direct
        DIRECT_LIST to DirectDomains.formatHosts(DirectSites.starter),
        DIRECT_OFF to "",
        DIRECT_ADDRESSES to "",
        DIRECT_EXTRA to "",
    )

    val switchDefaults: Map<String, Boolean> = mapOf(
        NO_USERNAME_CACHE to false,
        DTLS to true,
        PFS to false,
        NO_XML_POST to false,
        DPD_OVERRIDE to false,
        USER_AGENT_OVERRIDE to false,
        DIRECT_SITES to false,
    )

    /**
     * Writes what a profile does not have yet. The connection reads a missing
     * switch as off and missing text as empty, so the defaults have to be stored.
     */
    fun applyDefaults(prefs: SharedPreferences) {
        prefs.edit {
            removedKeys.filter(prefs::contains).forEach(::remove)
            // the starter sites used to be a separate list with its own switches: they are now part of the list
            if (prefs.contains("direct_sites_bundled")) {
                val off = DirectDomains.parseHosts(prefs.getString("direct_sites_bundled_off", "").orEmpty())
                val starters = if (prefs.getBoolean("direct_sites_bundled", true)) DirectSites.starter.filter { it !in off } else emptyList()
                val own = DirectDomains.parseHosts(prefs.getString(DIRECT_LIST, "").orEmpty())
                putString(DIRECT_LIST, DirectDomains.formatHosts((own + starters).distinct()))
                remove("direct_sites_bundled")
                remove("direct_sites_bundled_off")
            }
            textDefaults.filterKeys { !prefs.contains(it) }.forEach { (key, value) -> putString(key, value) }
            switchDefaults.filterKeys { !prefs.contains(it) }.forEach { (key, value) -> putBoolean(key, value) }
        }
    }
}
