package net.openconnect_vpn.android.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.data.Profile
import net.openconnect_vpn.android.data.ProfileServer
import net.openconnect_vpn.android.data.Prompt
import net.openconnect_vpn.android.ui.components.CardDivider
import net.openconnect_vpn.android.ui.components.EmptyState
import net.openconnect_vpn.android.ui.components.LinkRow
import net.openconnect_vpn.android.ui.components.NavigationRow
import net.openconnect_vpn.android.ui.components.appsSummaryText
import net.openconnect_vpn.android.ui.components.directSummaryRes
import net.openconnect_vpn.android.ui.components.SectionCard
import net.openconnect_vpn.android.ui.prompt.CertificateDialog
import net.openconnect_vpn.android.ui.prompt.LoginCard
import net.openconnect_vpn.android.ui.server.ServerSheet
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

/** Everything the home screen can ask for. */
interface HomeActions {
    fun connect(uuid: String)
    fun disconnect()
    fun addProfile(server: ProfileServer)
    fun editProfile(profile: Profile)
    fun deleteProfile(uuid: String)
    fun openApps(uuid: String)
    fun openDirect(uuid: String)
    fun openLog()
    fun openTraffic()
    fun openTrackers()
    fun openSettings()
    fun openAbout()
    fun openLink(url: String)
}

@Composable
fun HomeScreen(state: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var switching by rememberSaveable { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()
    val login = state.prompt as? Prompt.Login
    LaunchedEffect(login?.responder) {
        if (login != null) scrollState.scrollTo(0)
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = { HomeTopBar(actions, onAdd = { adding = true }) },
    ) { insets ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(insets)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (login != null) {
                // A new form starts with its own field values.
                key(login.responder) { LoginCard(login) }
            } else if (state.profiles.isNotEmpty()) {
                StatusCard(
                    state = state.connection,
                    onConnect = { state.currentUuid?.let(actions::connect) },
                    onDisconnect = actions::disconnect,
                    onViewLog = actions::openLog,
                )
            }
            if (state.profiles.isEmpty()) {
                EmptyState(
                    icon = R.drawable.ic_shield,
                    title = stringResource(R.string.no_profiles_title),
                    message = stringResource(R.string.no_profiles_message),
                    actionLabel = stringResource(R.string.add_profile),
                    onAction = { adding = true },
                )
            } else {
                SectionCard(title = stringResource(R.string.profiles)) {
                    state.profiles.forEachIndexed { index, profile ->
                        if (index > 0) CardDivider()
                        val inUse = state.busy && profile.uuid == state.currentUuid
                        ProfileRow(
                            profile = profile,
                            selected = profile.uuid == state.currentUuid,
                            canDelete = !inUse,
                            onClick = {
                                when {
                                    inUse -> Unit
                                    state.busy -> switching = profile.uuid
                                    else -> actions.connect(profile.uuid)
                                }
                            },
                            onEdit = { actions.editProfile(profile) },
                            onDelete = { deleting = profile.uuid },
                        )
                        NavigationRow(
                            title = stringResource(R.string.apps_tunneling),
                            supportingText = appsSummaryText(profile.appMode, profile.appCount),
                            icon = R.drawable.ic_apps,
                            onClick = { actions.openApps(profile.uuid) },
                        )
                        NavigationRow(
                            title = stringResource(R.string.direct_title),
                            supportingText = stringResource(directSummaryRes(profile.directSites)),
                            icon = R.drawable.ic_public,
                            onClick = { actions.openDirect(profile.uuid) },
                        )
                    }
                }
            }
            SectionCard(title = stringResource(R.string.network_checks)) {
                LinkRow(
                    text = stringResource(R.string.check_ip_and_location),
                    onClick = { actions.openLink("https://www.whatismyip.com/") },
                )
                CardDivider()
                LinkRow(
                    text = stringResource(R.string.run_speed_test),
                    onClick = { actions.openLink("https://speed.cloudflare.com/") },
                )
            }
            if (login == null) {
                SectionCard {
                    NavigationRow(
                        title = stringResource(R.string.trackers_title),
                        icon = R.drawable.ic_shield,
                        onClick = actions::openTrackers,
                    )
                }
            }
            if (state.connected && login == null) {
                SectionCard {
                    NavigationRow(
                        title = stringResource(R.string.traffic_by_app),
                        icon = R.drawable.ic_traffic,
                        onClick = actions::openTraffic,
                    )
                }
            }
        }
    }

    if (state.prompt is Prompt.Certificate) {
        CertificateDialog(state.prompt)
    }
    if (adding) {
        ServerSheet(
            onChoose = {
                adding = false
                actions.addProfile(it)
            },
            onDismiss = { adding = false },
        )
    }
    state.profiles.firstOrNull { it.uuid == deleting }?.let { profile ->
        ConfirmationDialog(
            title = stringResource(R.string.delete_profile_title, profile.name),
            message = stringResource(R.string.delete_profile_message),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                deleting = null
                actions.deleteProfile(profile.uuid)
            },
            onDismiss = { deleting = null },
        )
    }
    state.profiles.firstOrNull { it.uuid == switching }?.let { profile ->
        ConfirmationDialog(
            title = stringResource(R.string.switch_title, profile.name),
            message = stringResource(R.string.switch_message),
            confirmLabel = stringResource(R.string.switch_confirm),
            onConfirm = {
                switching = null
                actions.connect(profile.uuid)
            },
            onDismiss = { switching = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(actions: HomeActions, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    var menu by rememberSaveable { mutableStateOf(false) }
    TopAppBar(
        modifier = modifier,
        title = { Text(stringResource(R.string.app)) },
        actions = {
            IconButton(onClick = onAdd) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_profile))
            }
            IconButton(onClick = actions::openLog) {
                Icon(painterResource(R.drawable.ic_log), stringResource(R.string.log))
            }
            IconButton(onClick = { menu = true }) {
                Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_options))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.generalsettings)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_settings), contentDescription = null) },
                    onClick = {
                        menu = false
                        actions.openSettings()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.about_app, stringResource(R.string.app))) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_info), contentDescription = null) },
                    onClick = {
                        menu = false
                        actions.openAbout()
                    },
                )
            }
        },
    )
}

private object NoActions : HomeActions {
    override fun connect(uuid: String) = Unit
    override fun disconnect() = Unit
    override fun addProfile(server: ProfileServer) = Unit
    override fun editProfile(profile: Profile) = Unit
    override fun deleteProfile(uuid: String) = Unit
    override fun openApps(uuid: String) = Unit
    override fun openDirect(uuid: String) = Unit
    override fun openLog() = Unit
    override fun openTraffic() = Unit
    override fun openTrackers() = Unit
    override fun openSettings() = Unit
    override fun openAbout() = Unit
    override fun openLink(url: String) = Unit
}

private val previewProfiles = listOf(
    Profile("1", "Work", "vpn.example.com", appMode = "exclude", appCount = 3),
    Profile("2", "Lab", "lab.example.org:4443"),
)

private class HomeStates : PreviewParameterProvider<HomeUiState> {
    override val values = sequenceOf(
        HomeUiState(),
        HomeUiState(ConnectionUiState.Disconnected("Work"), previewProfiles, "1"),
        HomeUiState(
            ConnectionUiState.Connected(
                "Work", "01:23:45", "20.6 MB", "3.1 MB", "1.2 Mbit/s", "84 kbit/s",
                "vpn.example.com", "10.8.0.14",
            ),
            previewProfiles,
            currentUuid = "1",
            connected = true,
            busy = true,
        ),
        HomeUiState(ConnectionUiState.Connecting("Work", "Authenticating"), previewProfiles, "1", busy = true),
        HomeUiState(ConnectionUiState.Failed("Work", "Error connecting to host."), previewProfiles, "1"),
    )
}

@AppPreviews
@Composable
private fun HomeScreenPreview(@PreviewParameter(HomeStates::class) state: HomeUiState) {
    AppTheme { HomeScreen(state, NoActions) }
}
