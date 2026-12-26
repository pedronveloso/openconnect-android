package net.openconnect_vpn.android.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.pedronveloso.logviewer.LogViewer
import net.openconnect_vpn.android.Application
import net.openconnect_vpn.android.ui.about.AboutScreen
import net.openconnect_vpn.android.ui.about.DisclosuresScreen
import net.openconnect_vpn.android.ui.apps.AppsRoute
import net.openconnect_vpn.android.ui.direct.DirectRoute
import net.openconnect_vpn.android.ui.direct.SitesRoute
import net.openconnect_vpn.android.ui.home.HomeRoute
import net.openconnect_vpn.android.ui.home.HomeViewModel
import net.openconnect_vpn.android.ui.profile.ProfileRoute
import net.openconnect_vpn.android.ui.settings.SettingsRoute
import net.openconnect_vpn.android.ui.trackers.TrackersRoute
import net.openconnect_vpn.android.ui.traffic.TrafficRoute

private const val HOME = "home"
private const val APPS = "apps"
private const val DIRECT = "direct"
private const val SITES = "sites"
private const val LOG = "log"
private const val TRAFFIC = "traffic"
private const val TRACKERS = "trackers"
private const val PROFILE = "profile"
private const val SETTINGS = "settings"
private const val ABOUT = "about"
private const val DISCLOSURES = "disclosures"

/** The screens of the main activity. A destination is a string, so that it can be saved. */
// the activity owns the home view model, as the VPN service needs it attached to one
@Suppress("ComposeViewModelForwarding")
@Composable
fun AppNavigation(home: HomeViewModel, modifier: Modifier = Modifier) {
    var path by rememberSaveable { mutableStateOf(HOME) }
    val stack = path.split('\n')
    val pop = { path = path.substringBeforeLast('\n') }
    val open = { destination: String -> path = "$path\n$destination" }

    // the login and the certificate warning are part of the home screen
    val state by home.state.collectAsStateWithLifecycle()
    val asking = state.prompt != null
    LaunchedEffect(asking) {
        if (asking) path = HOME
    }

    val context = LocalContext.current
    val links = LocalUriHandler.current

    NavDisplay(
        backStack = stack,
        modifier = modifier,
        onBack = pop,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = { key ->
            NavEntry(key) {
                val parts = key.split('/')
                when (parts.first()) {
                    HOME -> {
                        // another screen may have changed the profiles
                        LaunchedEffect(Unit) { home.profiles.refresh() }
                        HomeRoute(
                            home,
                            onOpenApps = { uuid, live -> open("$APPS/$uuid/$live") },
                            onOpenDirect = { uuid -> open("$DIRECT/$uuid") },
                            onOpenLog = { open(LOG) },
                            onOpenTraffic = { open(TRAFFIC) },
                            onOpenTrackers = { open(TRACKERS) },
                            onEditProfile = { open("$PROFILE/$it") },
                            onOpenSettings = { open(SETTINGS) },
                            onOpenAbout = { open(ABOUT) },
                            onOpenLink = links::openUri,
                        )
                    }

                    LOG -> LogViewer((context.applicationContext as Application).logCapture, onBack = pop)

                    TRAFFIC -> TrafficRoute(home.vpn, onBack = pop)

                    TRACKERS -> TrackersRoute(onBack = pop)

                    SETTINGS -> SettingsRoute(onClose = pop)

                    ABOUT -> AboutScreen(
                        version = remember(context) { context.versionName() },
                        onOpenLink = links::openUri,
                        onDisclosures = { open(DISCLOSURES) },
                        onBack = pop,
                    )

                    DISCLOSURES -> DisclosuresScreen(onOpenLink = links::openUri, onBack = pop)

                    PROFILE -> {
                        val uuid = parts[1]
                        // changes to the list can be applied to this profile's own connection
                        val live = state.connected && state.currentUuid == uuid
                        ProfileRoute(
                            uuid,
                            onClose = pop,
                            onOpenApps = { open("$APPS/$uuid/$live") },
                            onOpenDirect = { open("$DIRECT/$uuid") },
                            connected = state.busy && state.currentUuid == uuid,
                        )
                    }

                    APPS -> AppsRoute(parts[1], parts[2].toBoolean(), onClose = pop)

                    DIRECT -> DirectRoute(parts[1], onClose = pop, onOpenSites = { open("$SITES/${parts[1]}") })
                    SITES -> SitesRoute(parts[1], onClose = pop)
                }
            }
        },
    )
}

private fun Context.versionName(): String = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
