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
    const val DIRECT_BUNDLED = "direct_sites_bundled"
    const val DIRECT_CHINA_RANGES = "direct_china_ranges"
    const val DIRECT_LIST = "direct_sites_list"

    /** The addresses the sites resolved to, one range per line. The connection reads this, it does not look names up. */
    const val DIRECT_RESOLVED = "direct_sites_resolved"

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
        DIRECT_LIST to "",
        DIRECT_RESOLVED to "",
    )

    val switchDefaults: Map<String, Boolean> = mapOf(
        NO_USERNAME_CACHE to false,
        DTLS to true,
        PFS to false,
        NO_XML_POST to false,
        DPD_OVERRIDE to false,
        USER_AGENT_OVERRIDE to false,
        DIRECT_SITES to false,
        DIRECT_BUNDLED to true,
        DIRECT_CHINA_RANGES to false,
    )

    /**
     * Writes what a profile does not have yet. The connection reads a missing
     * switch as off and missing text as empty, so the defaults have to be stored.
     */
    fun applyDefaults(prefs: SharedPreferences) {
        prefs.edit {
            textDefaults.filterKeys { !prefs.contains(it) }.forEach { (key, value) -> putString(key, value) }
            switchDefaults.filterKeys { !prefs.contains(it) }.forEach { (key, value) -> putBoolean(key, value) }
        }
    }
}
