package net.openconnect_vpn.android.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import net.openconnect_vpn.android.VpnProfile
import net.openconnect_vpn.android.core.ProfileManager

/** A saved profile, as far as a list needs to know it. */
data class Profile(
    val uuid: String,
    val name: String,
    val server: String,
    /** "all", "include" or "exclude". */
    val appMode: String = "all",
    val appCount: Int = 0,
)

/** Reads and changes the profiles that [ProfileManager] keeps. */
class ProfileRepository {
    private val mutableProfiles = MutableStateFlow(emptyList<Profile>())
    val profiles: StateFlow<List<Profile>> = mutableProfiles.asStateFlow()

    fun refresh() {
        mutableProfiles.value = ProfileManager.getProfiles()
            .map { it.toProfile() }
            .sortedBy { it.name.lowercase() }
    }

    fun create(server: String): Profile {
        val profile = ProfileManager.create(server)
        ProfileSettings.applyDefaults(profile.mPrefs)
        val created = profile.toProfile()
        refresh()
        return created
    }

    fun delete(uuid: String) {
        ProfileManager.delete(uuid)
        refresh()
    }

    private fun VpnProfile.toProfile() = Profile(
        uuid = uuidString,
        name = name,
        server = mPrefs.getString("server_address", "").orEmpty(),
        appMode = mPrefs.getString("per_app_mode", "all") ?: "all",
        appCount = mPrefs.getStringSet("per_app_list", emptySet())?.size ?: 0,
    )
}
