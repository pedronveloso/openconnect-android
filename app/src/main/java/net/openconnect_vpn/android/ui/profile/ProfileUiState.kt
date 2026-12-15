package net.openconnect_vpn.android.ui.profile

import androidx.compose.runtime.Immutable
import net.openconnect_vpn.android.data.ProfileSettings
import net.openconnect_vpn.android.data.ProfileServer
import net.openconnect_vpn.android.data.Server

@Immutable
data class ProfileUiState(
    val text: Map<String, String> = ProfileSettings.textDefaults,
    val switches: Map<String, Boolean> = ProfileSettings.switchDefaults,
    /** The split tunnel mode and how many apps are listed. */
    val appMode: String = "all",
    val appCount: Int = 0,
    val server: ProfileServer = ProfileServer(Server(text[ProfileSettings.SERVER].orEmpty())),
    val connected: Boolean = false,
) {
    fun text(key: String): String = text[key].orEmpty()

    fun isOn(key: String): Boolean = switches[key] == true

    /** Whether a setting has any effect with the others as they are. */
    fun isEnabled(key: String): Boolean = when (key) {
        ProfileSettings.TOKEN -> text(ProfileSettings.SOFTWARE_TOKEN) != "disabled"
        ProfileSettings.ROUTE_NETWORKS -> text(ProfileSettings.ROUTES) != "auto"
        ProfileSettings.USER_AGENT -> isOn(ProfileSettings.USER_AGENT_OVERRIDE)
        ProfileSettings.DPD_VALUE -> isOn(ProfileSettings.DPD_OVERRIDE)
        ProfileSettings.NO_XML_POST -> text(ProfileSettings.PROTOCOL) == "anyconnect"
        else -> true
    }
}
