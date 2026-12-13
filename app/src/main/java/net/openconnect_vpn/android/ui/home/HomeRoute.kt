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
import net.openconnect_vpn.android.AppListActivity
import net.openconnect_vpn.android.ConnectionEditorActivity
import net.openconnect_vpn.android.FragActivity
import net.openconnect_vpn.android.api.GrantPermissionsActivity
import net.openconnect_vpn.android.data.Profile

@Composable
fun HomeRoute(viewModel: HomeViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()

    // A profile to connect to once the connection being replaced has closed.
    var switchingTo by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.busy, switchingTo) {
        val next = switchingTo
        if (next != null && !state.busy) {
            switchingTo = null
            context.connect(next)
        }
    }

    val vpn = viewModel.vpn
    val profiles = viewModel.profiles
    val latest = viewModel.state
    val actions = remember(vpn, profiles, latest, context) {
        object : HomeActions {
            override fun connect(uuid: String) {
                if (latest.value.busy) {
                    switchingTo = uuid
                    vpn.disconnect()
                } else {
                    context.connect(uuid)
                }
            }

            override fun disconnect() = vpn.disconnect()

            override fun addProfile(server: String) = context.edit(profiles.create(server))

            override fun editProfile(profile: Profile) = context.edit(profile)

            override fun deleteProfile(uuid: String) = profiles.delete(uuid)

            override fun openApps() {
                val current = latest.value
                context.startActivity(
                    Intent(context, AppListActivity::class.java)
                        .putExtra(AppListActivity.EXTRA_PROFILE_UUID, current.currentUuid)
                        .putExtra(AppListActivity.EXTRA_LIVE, current.connected),
                )
                // the list is read again when this screen comes back
            }

            override fun openLog() = context.openFragment("LogFragment")

            override fun openSettings() = context.openFragment("GeneralSettings")

            override fun openAbout() = context.openFragment("AboutFragment")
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

private fun Context.edit(profile: Profile) {
    startActivity(
        Intent(this, ConnectionEditorActivity::class.java)
            .putExtra("$packageName.profileUUID", profile.uuid)
            .putExtra("$packageName.profileName", profile.name),
    )
}

private fun Context.openFragment(name: String) {
    startActivity(Intent(this, FragActivity::class.java).putExtra(FragActivity.EXTRA_FRAGMENT_NAME, name))
}
