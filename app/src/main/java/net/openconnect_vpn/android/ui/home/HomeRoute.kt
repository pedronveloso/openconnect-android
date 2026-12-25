package net.openconnect_vpn.android.ui.home

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.openconnect_vpn.android.api.GrantPermissionsActivity
import net.openconnect_vpn.android.data.Profile
import net.openconnect_vpn.android.data.ProfileServer

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    onOpenApps: (uuid: String, live: Boolean) -> Unit,
    onOpenDirect: (uuid: String) -> Unit,
    onOpenLog: () -> Unit,
    onOpenTraffic: () -> Unit,
    onOpenTrackers: () -> Unit,
    onEditProfile: (uuid: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val connectProfile = context::connect

    // A profile to connect to once the connection being replaced has closed.
    var switchingTo by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.busy, switchingTo) {
        val next = switchingTo
        if (next != null && !state.busy) {
            switchingTo = null
            connectProfile(next)
        }
    }

    val vpn = viewModel.vpn
    val profiles = viewModel.profiles
    val latest = viewModel.state
    val actions = remember(
        vpn, profiles, latest, connectProfile, onOpenApps, onOpenDirect, onOpenLog, onOpenTraffic, onOpenTrackers, onEditProfile, onOpenSettings, onOpenAbout, onOpenLink,
    ) {
        object : HomeActions {
            override fun connect(uuid: String) {
                if (latest.value.busy) {
                    switchingTo = uuid
                    vpn.disconnect()
                } else {
                    connectProfile(uuid)
                }
            }

            override fun disconnect() = vpn.disconnect()

            override fun addProfile(server: ProfileServer) = onEditProfile(profiles.create(server).uuid)

            override fun editProfile(profile: Profile) = onEditProfile(profile.uuid)

            override fun deleteProfile(uuid: String) = profiles.delete(uuid)

            // changes made to the connected profile can be applied to its own connection
            override fun openApps(uuid: String) = latest.value.let { onOpenApps(uuid, it.connected && it.currentUuid == uuid) }

            override fun openDirect(uuid: String) = onOpenDirect(uuid)

            override fun openLog() = onOpenLog()

            override fun openTraffic() = onOpenTraffic()

            override fun openTrackers() = onOpenTrackers()

            override fun openSettings() = onOpenSettings()

            override fun openAbout() = onOpenAbout()

            override fun openLink(url: String) = onOpenLink(url)
        }
    }
    HomeScreen(state, actions, modifier)
}

private fun Context.connect(uuid: String) {
    startActivity(
        Intent(this, GrantPermissionsActivity::class.java)
            .putExtra(packageName + GrantPermissionsActivity.EXTRA_UUID, uuid),
    )
}
