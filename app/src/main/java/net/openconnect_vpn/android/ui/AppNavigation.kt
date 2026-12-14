package net.openconnect_vpn.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import net.openconnect_vpn.android.ui.apps.AppsRoute
import net.openconnect_vpn.android.ui.home.HomeRoute
import net.openconnect_vpn.android.ui.home.HomeViewModel
import net.openconnect_vpn.android.ui.log.LogRoute

private const val HOME = "home"
private const val APPS = "apps"
private const val LOG = "log"

/** The screens of the main activity. A destination is a string, so that it can be saved. */
// the activity owns the home view model, as the VPN service needs it attached to one
@Suppress("ComposeViewModelForwarding")
@Composable
fun AppNavigation(home: HomeViewModel, modifier: Modifier = Modifier) {
    var path by rememberSaveable { mutableStateOf(HOME) }
    val stack = path.split('\n')
    val pop = { path = path.substringBeforeLast('\n') }

    // the login and the certificate warning are part of the home screen
    val state by home.state.collectAsStateWithLifecycle()
    val asking = state.prompt != null
    LaunchedEffect(asking) {
        if (asking) path = HOME
    }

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
                if (key == HOME) {
                    // another screen may have changed the profiles
                    LaunchedEffect(Unit) { home.profiles.refresh() }
                    HomeRoute(
                        home,
                        onOpenApps = { uuid, live -> path = "$HOME\n$APPS/$uuid/$live" },
                        onOpenLog = { path = "$HOME\n$LOG" },
                    )
                } else if (key == LOG) {
                    LogRoute(onClose = pop)
                } else {
                    val (_, uuid, live) = key.split('/')
                    AppsRoute(uuid, live.toBoolean(), onClose = pop)
                }
            }
        },
    )
}
