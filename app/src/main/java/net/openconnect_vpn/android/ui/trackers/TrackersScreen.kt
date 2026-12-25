package net.openconnect_vpn.android.ui.trackers

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.data.trackers.TrackerListInfo
import net.openconnect_vpn.android.data.trackers.normalizeDomain
import net.openconnect_vpn.android.ui.components.ActionRow
import net.openconnect_vpn.android.ui.components.RowContentPadding
import net.openconnect_vpn.android.ui.components.rowColors
import net.openconnect_vpn.android.ui.components.SectionCard
import net.openconnect_vpn.android.ui.components.SwitchRow
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

interface TrackersActions {
    fun back()
    fun setEnabled(on: Boolean)
    fun allow(domain: String)
    fun block(domain: String)
    fun forget(domain: String)
    fun resetCounts()
    fun updateList()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackersScreen(state: TrackersUiState, actions: TrackersActions, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.trackers_title)) },
                navigationIcon = {
                    IconButton(onClick = actions::back) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
            )
        },
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionCard {
                    SwitchRow(
                        title = stringResource(R.string.trackers_switch),
                        supportingText = stringResource(R.string.trackers_switch_summary),
                        checked = state.enabled,
                        onCheckedChange = actions::setEnabled,
                    )
                }
            }
            if (state.enabled && state.privateDns) {
                item {
                    Text(
                        stringResource(R.string.trackers_private_dns),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            item {
                SectionCard(title = stringResource(R.string.trackers_blocked_title)) {
                    InfoRow(title = NumberFormat.getIntegerInstance().format(state.total))
                    if (state.total > 0) {
                        ActionRow(title = stringResource(R.string.trackers_reset), onClick = actions::resetCounts)
                    }
                }
            }
            if (state.apps.isNotEmpty()) {
                item { AppCounts(state.apps) }
            }
            if (state.recent.isNotEmpty()) {
                item { Recent(state.recent, onAllow = actions::allow) }
            }
            item { Rules(state.allowed, state.blocked, actions) }
            item { ListCard(state.list, state.update, onUpdate = actions::updateList) }
        }
    }
}

@Composable
private fun AppCounts(apps: ImmutableList<AppBlocks>, modifier: Modifier = Modifier) {
    SectionCard(modifier, title = stringResource(R.string.trackers_by_app)) {
        apps.forEach { app ->
            InfoRow(title = app.label ?: stringResource(R.string.trackers_unknown_app)) {
                Text(NumberFormat.getIntegerInstance().format(app.count))
            }
        }
    }
}

@Composable
private fun Recent(recent: ImmutableList<RecentBlock>, onAllow: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    SectionCard(modifier, title = stringResource(R.string.trackers_recent)) {
        recent.forEach { lookup ->
            InfoRow(
                title = lookup.domain,
                supportingText = stringResource(
                    R.string.trackers_recent_detail,
                    lookup.label ?: stringResource(R.string.trackers_unknown_app),
                    DateUtils.formatDateTime(context, lookup.time, DateUtils.FORMAT_SHOW_TIME),
                ),
            ) {
                TextButton(onClick = { onAllow(lookup.domain) }) { Text(stringResource(R.string.trackers_allow)) }
            }
        }
    }
}

@Composable
private fun Rules(
    allowed: ImmutableList<String>,
    blocked: ImmutableList<String>,
    actions: TrackersActions,
    modifier: Modifier = Modifier,
) {
    var adding by rememberSaveable { mutableStateOf<Boolean?>(null) }
    SectionCard(modifier, title = stringResource(R.string.trackers_rules)) {
        ActionRow(title = stringResource(R.string.trackers_add_allowed), onClick = { adding = true })
        allowed.forEach { domain -> Rule(domain, R.string.trackers_always_allowed, actions::forget) }
        ActionRow(title = stringResource(R.string.trackers_add_blocked), onClick = { adding = false })
        blocked.forEach { domain -> Rule(domain, R.string.trackers_always_blocked, actions::forget) }
        adding?.let { allow ->
            DomainDialog(
                title = stringResource(if (allow) R.string.trackers_add_allowed else R.string.trackers_add_blocked),
                onDismiss = { adding = null },
                onAdd = { domain ->
                    adding = null
                    if (allow) actions.allow(domain) else actions.block(domain)
                },
            )
        }
    }
}

/** A row that only shows something; its button, if any, is the thing to press. */
@Composable
private fun InfoRow(
    title: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    ListItem(
        supportingContent = supportingText?.let { { Text(it) } },
        trailingContent = trailing,
        colors = rowColors(),
        contentPadding = RowContentPadding,
        modifier = modifier,
    ) { Text(title) }
}

@Composable
private fun Rule(domain: String, kind: Int, onRemove: (String) -> Unit, modifier: Modifier = Modifier) {
    InfoRow(title = domain, modifier = modifier, supportingText = stringResource(kind)) {
        TextButton(onClick = { onRemove(domain) }) { Text(stringResource(R.string.trackers_remove)) }
    }
}

@Composable
private fun DomainDialog(title: String, onDismiss: () -> Unit, onAdd: (String) -> Unit, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.trackers_domain)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(enabled = normalizeDomain(text) != null, onClick = { onAdd(text) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ListCard(list: TrackerListInfo?, update: ListUpdate, onUpdate: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    SectionCard(modifier, title = stringResource(R.string.trackers_list)) {
        if (list != null) {
            InfoRow(
                title = stringResource(R.string.trackers_list_domains, list.domains),
                supportingText = stringResource(
                    if (list.downloaded) R.string.trackers_list_downloaded else R.string.trackers_list_bundled,
                    DateUtils.formatDateTime(context, list.version, DateUtils.FORMAT_SHOW_YEAR),
                ),
            )
        }
        ActionRow(
            title = stringResource(R.string.trackers_update),
            supportingText = when (update) {
                ListUpdate.Idle -> null
                ListUpdate.Running -> stringResource(R.string.trackers_updating)
                ListUpdate.Done -> stringResource(R.string.trackers_updated)
                is ListUpdate.Failed -> stringResource(R.string.trackers_update_failed, update.reason)
            },
            enabled = update != ListUpdate.Running,
            onClick = onUpdate,
        )
    }
}

private object NoTrackersActions : TrackersActions {
    override fun back() = Unit
    override fun setEnabled(on: Boolean) = Unit
    override fun allow(domain: String) = Unit
    override fun block(domain: String) = Unit
    override fun forget(domain: String) = Unit
    override fun resetCounts() = Unit
    override fun updateList() = Unit
}

@AppPreviews
@Composable
private fun TrackersScreenPreview() {
    AppTheme {
        TrackersScreen(
            TrackersUiState(
                enabled = true,
                total = 1_284,
                apps = persistentListOf(AppBlocks("com.example.news", "News", 912), AppBlocks("", null, 3)),
                recent = persistentListOf(RecentBlock("a.applovin.com", "com.example.game", "Game", 0)),
                allowed = persistentListOf("example.com"),
                list = TrackerListInfo(272, 1_688_648_647_512, downloaded = false),
            ),
            NoTrackersActions,
        )
    }
}
