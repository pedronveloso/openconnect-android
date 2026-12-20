package net.openconnect_vpn.android.ui.direct

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import java.text.DateFormat
import java.util.Date
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.ui.components.RowContentPadding
import net.openconnect_vpn.android.ui.components.rowColors
import net.openconnect_vpn.android.ui.apps.ApplyBar
import net.openconnect_vpn.android.ui.components.NavigationRow
import net.openconnect_vpn.android.ui.components.SectionCard
import net.openconnect_vpn.android.ui.components.SwitchRow
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

interface DirectActions {
    fun back()

    fun setEnabled(on: Boolean)

    fun setBundled(on: Boolean)

    fun setChina(on: Boolean)

    fun setInput(text: String)

    fun add()

    fun remove(host: String)

    fun refreshChina()

    fun apply()

    fun openTest()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectScreen(
    state: DirectUiState,
    actions: DirectActions,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.direct_title)) },
                navigationIcon = {
                    IconButton(onClick = actions::back) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
            )
        },
        bottomBar = {
            if (state.live) ApplyBar(enabled = state.canApply, onApply = actions::apply)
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
            Notes(state)
            SectionCard {
                SwitchRow(
                    title = stringResource(R.string.direct_enable),
                    supportingText = stringResource(R.string.direct_enable_summary),
                    checked = state.enabled,
                    enabled = state.supported,
                    onCheckedChange = actions::setEnabled,
                )
            }
            SectionCard(title = stringResource(R.string.direct_china_section)) {
                SwitchRow(
                    title = stringResource(R.string.direct_china),
                    supportingText = stringResource(R.string.direct_china_summary),
                    checked = state.china,
                    enabled = state.supported && state.enabled,
                    onCheckedChange = actions::setChina,
                )
                ChinaRefresh(state, actions)
            }
            SectionCard(title = stringResource(R.string.direct_sites_section)) {
                SwitchRow(
                    title = stringResource(R.string.direct_bundled),
                    supportingText = stringResource(R.string.direct_bundled_summary, state.bundledHosts.size),
                    checked = state.bundled,
                    enabled = state.supported && state.enabled,
                    onCheckedChange = actions::setBundled,
                )
                AddField(state, actions)
                state.own.forEach { host -> HostRow(host, onRemove = { actions.remove(host) }) }
            }
            SectionCard {
                NavigationRow(
                    title = stringResource(R.string.direct_test),
                    supportingText = stringResource(R.string.direct_test_summary),
                    onClick = actions::openTest,
                )
            }
            Text(
                stringResource(R.string.direct_dns_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Notes(state: DirectUiState) {
    val note = when {
        !state.supported -> R.string.direct_needs_android_13
        state.routesFollowServer -> R.string.direct_routes_note
        else -> null
    }
    if (note != null) {
        Text(
            stringResource(note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun ChinaRefresh(state: DirectUiState, actions: DirectActions) {
    val updated = state.chinaUpdatedAt?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it)) }
    ListItem(
        colors = rowColors(),
        contentPadding = RowContentPadding,
        supportingContent = {
            Text(
                if (updated == null) {
                    stringResource(R.string.direct_china_bundled)
                } else {
                    stringResource(R.string.direct_china_updated, updated)
                },
            )
        },
        trailingContent = {
            TextButton(onClick = actions::refreshChina, enabled = !state.refreshing) {
                Text(stringResource(R.string.direct_china_refresh))
            }
        },
    ) { Text(stringResource(R.string.direct_china_list)) }
}

@Composable
private fun AddField(state: DirectUiState, actions: DirectActions) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = state.input,
            onValueChange = actions::setInput,
            label = { Text(stringResource(R.string.direct_add_label)) },
            isError = state.inputInvalid,
            supportingText = if (state.inputInvalid) {
                { Text(stringResource(R.string.direct_invalid)) }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (state.canAdd) actions.add() }),
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = actions::add, enabled = state.canAdd) { Text(stringResource(R.string.direct_add)) }
    }
}

@Composable
private fun HostRow(host: String, onRemove: () -> Unit) {
    ListItem(
        colors = rowColors(),
        contentPadding = RowContentPadding,
        trailingContent = {
            IconButton(onClick = onRemove) {
                Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.direct_remove, host))
            }
        },
    ) { Text(host) }
}

@AppPreviews
@Composable
private fun DirectScreenPreview() {
    AppTheme {
        Surface {
            DirectScreen(
                state = DirectUiState(
                    enabled = true,
                    china = true,
                    own = listOf("baidu.com", "example.cn"),
                    bundledHosts = List(27) { "site$it.com" },
                    live = true,
                    input = "bad host",
                ),
                actions = NoActions,
            )
        }
    }
}

private object NoActions : DirectActions {
    override fun back() = Unit
    override fun setEnabled(on: Boolean) = Unit
    override fun setBundled(on: Boolean) = Unit
    override fun setChina(on: Boolean) = Unit
    override fun setInput(text: String) = Unit
    override fun add() = Unit
    override fun remove(host: String) = Unit
    override fun refreshChina() = Unit
    override fun apply() = Unit
    override fun openTest() = Unit
}
