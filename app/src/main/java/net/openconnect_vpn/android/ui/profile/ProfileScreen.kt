package net.openconnect_vpn.android.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.data.ProfileSettings
import net.openconnect_vpn.android.ui.components.ActionRow
import net.openconnect_vpn.android.ui.components.ChoiceRow
import net.openconnect_vpn.android.ui.components.NavigationRow
import net.openconnect_vpn.android.ui.components.appsSummaryText
import net.openconnect_vpn.android.ui.components.directSummaryRes
import net.openconnect_vpn.android.ui.components.SectionCard
import net.openconnect_vpn.android.ui.components.SwitchRow
import net.openconnect_vpn.android.ui.components.TextSettingRow
import net.openconnect_vpn.android.ui.home.ConfirmationDialog
import net.openconnect_vpn.android.ui.server.summary
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

interface ProfileActions {
    fun back()

    fun setText(key: String, value: String)

    fun setSwitch(key: String, on: Boolean)

    fun importFile(key: String)

    fun removeFile(key: String)

    fun editServer()

    fun openApps()

    fun openDirect()

    fun forgetSaved()

    fun delete()
}

private enum class Confirm { Delete, Forget }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    actions: ProfileActions,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var confirming by rememberSaveable { mutableStateOf<Confirm?>(null) }
    val name = state.text(ProfileSettings.NAME)
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(name) },
                navigationIcon = {
                    IconButton(onClick = actions::back) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = { confirming = Confirm.Delete }) {
                        Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            ConnectionSection(state, actions)
            SignInSection(state, actions, onForget = { confirming = Confirm.Forget })
            RoutingSection(state, actions)
            AdvancedSection(state, actions)
        }
    }

    when (confirming) {
        Confirm.Delete -> ConfirmationDialog(
            title = stringResource(R.string.delete_profile_title, name),
            message = stringResource(R.string.delete_profile_message),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                confirming = null
                actions.delete()
            },
            onDismiss = { confirming = null },
        )

        Confirm.Forget -> ConfirmationDialog(
            title = stringResource(R.string.forget_saved),
            message = stringResource(R.string.forget_saved_confirm),
            confirmLabel = stringResource(R.string.forget),
            onConfirm = {
                confirming = null
                actions.forgetSaved()
            },
            onDismiss = { confirming = null },
        )

        null -> Unit
    }
}

@Composable
private fun ConnectionSection(state: ProfileUiState, actions: ProfileActions, modifier: Modifier = Modifier) {
    SectionCard(modifier, title = stringResource(R.string.section_connection)) {
        Field(state, actions, ProfileSettings.NAME, R.string.profile_name, required = true)
        val server = state.server
        NavigationRow(
            title = stringResource(R.string.server_label),
            supportingText = buildList {
                add(server.selected.summary(server.location(server.selected)))
                if (server.missing) add(stringResource(R.string.selected_server_missing))
                if (state.connected) add(stringResource(R.string.server_next_connection))
            }.joinToString("\n"),
            onClick = actions::editServer,
        )
        Choice(
            state,
            actions,
            ProfileSettings.PROTOCOL,
            R.string.vpn_protocol,
            R.array.vpn_protocol_entries,
            R.array.vpn_protocol_values,
        )
        FileRow(state, actions, ProfileSettings.CA_CERTIFICATE, R.string.ca_certificate)
    }
}

@Composable
private fun SignInSection(
    state: ProfileUiState,
    actions: ProfileActions,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionCard(modifier, title = stringResource(R.string.section_sign_in)) {
        FileRow(state, actions, ProfileSettings.USER_CERTIFICATE, R.string.user_certificate)
        FileRow(state, actions, ProfileSettings.PRIVATE_KEY, R.string.private_key)
        Choice(
            state,
            actions,
            ProfileSettings.SOFTWARE_TOKEN,
            R.string.software_token,
            R.array.software_token_entries,
            R.array.software_token_values,
        )
        Field(
            state,
            actions,
            ProfileSettings.TOKEN,
            R.string.token_string,
            hint = R.string.enter_token_string,
            secret = true,
        )
        Choice(
            state,
            actions,
            ProfileSettings.BATCH_MODE,
            R.string.batch_mode,
            R.array.batch_mode_entries,
            R.array.batch_mode_values,
        )
        Toggle(
            state,
            actions,
            ProfileSettings.NO_USERNAME_CACHE,
            R.string.disable_username_caching,
            R.string.disable_username_caching_summary,
        )
        ActionRow(title = stringResource(R.string.forget_saved), onClick = onForget)
    }
}

@Composable
private fun RoutingSection(state: ProfileUiState, actions: ProfileActions, modifier: Modifier = Modifier) {
    val count = state.appCount
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
    SectionCard(title = stringResource(R.string.section_routing)) {
        NavigationRow(
            title = stringResource(R.string.apps_tunneling),
            supportingText = appsSummaryText(state.appMode, count),
            onClick = actions::openApps,
        )
        NavigationRow(
            title = stringResource(R.string.direct_title),
            supportingText = stringResource(
                directSummaryRes(state.isOn(ProfileSettings.DIRECT_SITES), state.isOn(ProfileSettings.DIRECT_CHINA_RANGES)),
            ),
            onClick = actions::openDirect,
        )
        Choice(
            state,
            actions,
            ProfileSettings.ROUTES,
            R.string.routes,
            R.array.split_tunnel_mode_entries,
            R.array.split_tunnel_mode_values,
        )
        Field(
            state,
            actions,
            ProfileSettings.ROUTE_NETWORKS,
            R.string.route_networks,
            hint = R.string.split_tunnel_networks_message,
            keyboardType = KeyboardType.Uri,
        )
    }
    SplitExplainer(Modifier.padding(horizontal = 16.dp))
    }
}

@Composable
private fun SplitExplainer(modifier: Modifier = Modifier) {
    val bold = SpanStyle(fontWeight = FontWeight.Bold)
    val apps = stringResource(R.string.apps_tunneling)
    val direct = stringResource(R.string.direct_title)
    val text = buildAnnotatedString {
        withStyle(bold) { append(apps) }
        append(" ")
        append(stringResource(R.string.split_explainer_apps))
        append("\n\n")
        withStyle(bold) { append(direct) }
        append(" ")
        append(stringResource(R.string.split_explainer_direct))
    }
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun AdvancedSection(state: ProfileUiState, actions: ProfileActions, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        TextButton(onClick = { expanded = !expanded }) {
            Icon(
                painterResource(if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more),
                contentDescription = null,
            )
            Text(stringResource(R.string.advanced), Modifier.padding(start = 8.dp))
        }
        if (expanded) {
            SectionCard {
                Toggle(state, actions, ProfileSettings.DTLS, R.string.use_dtls, R.string.use_dtls_summary)
                Toggle(state, actions, ProfileSettings.PFS, R.string.require_pfs, R.string.require_pfs_summary)
                Toggle(
                    state,
                    actions,
                    ProfileSettings.NO_XML_POST,
                    R.string.disable_xml_post,
                    R.string.disable_xml_post_summary,
                )
                Field(state, actions, ProfileSettings.SNI, R.string.sni, hint = R.string.sni_hint)
                Toggle(
                    state,
                    actions,
                    ProfileSettings.DPD_OVERRIDE,
                    R.string.dpd_override,
                    R.string.dpd_override_summary,
                )
                Field(
                    state,
                    actions,
                    ProfileSettings.DPD_VALUE,
                    R.string.dpd_value,
                    hint = R.string.dpd_value_message,
                    keyboardType = KeyboardType.Number,
                )
                Choice(
                    state,
                    actions,
                    ProfileSettings.REPORTED_OS,
                    R.string.reported_os,
                    R.array.reported_os_entries,
                    R.array.reported_os_values,
                )
                Toggle(
                    state,
                    actions,
                    ProfileSettings.USER_AGENT_OVERRIDE,
                    R.string.reported_user_agent_override,
                    R.string.reported_user_agent_override_summary,
                )
                Field(
                    state,
                    actions,
                    ProfileSettings.USER_AGENT,
                    R.string.reported_user_agent,
                    hint = R.string.reported_user_agent_summary,
                )
                FileRow(state, actions, ProfileSettings.CSD_WRAPPER, R.string.custom_csd_wrapper)
            }
        }
    }
}

@Composable
private fun Field(
    state: ProfileUiState,
    actions: ProfileActions,
    key: String,
    title: Int,
    modifier: Modifier = Modifier,
    hint: Int? = null,
    secret: Boolean = false,
    required: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    TextSettingRow(
        title = stringResource(title),
        value = state.text(key),
        onSave = { actions.setText(key, it) },
        hint = hint?.let { stringResource(it) },
        enabled = state.isEnabled(key),
        secret = secret,
        required = required,
        keyboardType = keyboardType,
        modifier = modifier,
    )
}

@Composable
private fun Choice(
    state: ProfileUiState,
    actions: ProfileActions,
    key: String,
    title: Int,
    labels: Int,
    values: Int,
    modifier: Modifier = Modifier,
) {
    ChoiceRow(
        title = stringResource(title),
        labels = stringArrayResource(labels).toList(),
        values = stringArrayResource(values).toList(),
        selected = state.text(key),
        onSelect = { actions.setText(key, it) },
        modifier = modifier,
    )
}

@Composable
private fun Toggle(
    state: ProfileUiState,
    actions: ProfileActions,
    key: String,
    title: Int,
    summary: Int,
    modifier: Modifier = Modifier,
) {
    SwitchRow(
        title = stringResource(title),
        supportingText = stringResource(summary),
        checked = state.isOn(key),
        enabled = state.isEnabled(key),
        onCheckedChange = { actions.setSwitch(key, it) },
        modifier = modifier,
    )
}

/** A certificate or script: tapping imports one, and an imported one can be removed. */
@Composable
private fun FileRow(
    state: ProfileUiState,
    actions: ProfileActions,
    key: String,
    title: Int,
    modifier: Modifier = Modifier,
) {
    val imported = state.text(key).isNotEmpty()
    val label = stringResource(title)
    ActionRow(
        title = label,
        supportingText = stringResource(if (imported) R.string.file_imported else R.string.not_set),
        onClick = { actions.importFile(key) },
        trailing = if (imported) {
            {
                IconButton(onClick = { actions.removeFile(key) }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove_file, label))
                }
            }
        } else {
            null
        },
        modifier = modifier,
    )
}

private object NoProfileActions : ProfileActions {
    override fun back() = Unit
    override fun setText(key: String, value: String) = Unit
    override fun setSwitch(key: String, on: Boolean) = Unit
    override fun importFile(key: String) = Unit
    override fun removeFile(key: String) = Unit
    override fun editServer() = Unit
    override fun openApps() = Unit
    override fun openDirect() = Unit
    override fun forgetSaved() = Unit
    override fun delete() = Unit
}

@AppPreviews
@Composable
private fun ProfileScreenPreview() {
    AppTheme {
        Surface {
            ProfileScreen(
                ProfileUiState(
                    text = ProfileSettings.textDefaults +
                        mapOf(ProfileSettings.NAME to "Work", ProfileSettings.SERVER to "vpn.example.com"),
                ),
                NoProfileActions,
            )
        }
    }
}
