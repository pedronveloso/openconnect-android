package net.openconnect_vpn.android.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.ui.components.ChoiceRow
import net.openconnect_vpn.android.ui.components.SectionCard
import net.openconnect_vpn.android.ui.components.SwitchRow
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

/** The app-wide settings, with the values they start out as. */
@Immutable
data class SettingsUiState(
    val reconnectOnNetworkChange: Boolean = true,
    val pauseWhenScreenOff: Boolean = false,
    val statusNotification: Boolean = true,
    val notificationsBlocked: Boolean = false,
    val logTime: String = "short",
    val verboseLog: Boolean = false,
)

interface SettingsActions {
    fun back()

    fun setReconnectOnNetworkChange(on: Boolean)

    fun setPauseWhenScreenOff(on: Boolean)

    fun setStatusNotification(on: Boolean)

    fun setLogTime(value: String)

    fun setVerboseLog(on: Boolean)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.generalsettings)) },
                navigationIcon = {
                    IconButton(onClick = actions::back) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            SectionCard(title = stringResource(R.string.section_connection)) {
                SwitchRow(
                    title = stringResource(R.string.netchange),
                    supportingText = stringResource(R.string.netchange_summary),
                    checked = state.reconnectOnNetworkChange,
                    onCheckedChange = actions::setReconnectOnNetworkChange,
                )
                SwitchRow(
                    title = stringResource(R.string.screenoff_title),
                    supportingText = stringResource(R.string.screenoff_summary),
                    checked = state.pauseWhenScreenOff,
                    onCheckedChange = actions::setPauseWhenScreenOff,
                )
                SwitchRow(
                    title = stringResource(R.string.status_notification_title),
                    supportingText = stringResource(
                        if (state.notificationsBlocked) {
                            R.string.status_notification_blocked
                        } else {
                            R.string.status_notification_summary
                        },
                    ),
                    checked = state.statusNotification,
                    onCheckedChange = actions::setStatusNotification,
                )
            }
            SectionCard(title = stringResource(R.string.log)) {
                ChoiceRow(
                    title = stringResource(R.string.timestamp_format),
                    labels = stringArrayResource(R.array.log_timestamp_entries).toList(),
                    values = stringArrayResource(R.array.log_timestamp_values).toList(),
                    selected = state.logTime,
                    onSelect = actions::setLogTime,
                )
                SwitchRow(
                    title = stringResource(R.string.trace_log),
                    supportingText = stringResource(R.string.trace_log_summary),
                    checked = state.verboseLog,
                    onCheckedChange = actions::setVerboseLog,
                )
            }
        }
    }
}

private object NoSettingsActions : SettingsActions {
    override fun back() = Unit
    override fun setReconnectOnNetworkChange(on: Boolean) = Unit
    override fun setPauseWhenScreenOff(on: Boolean) = Unit
    override fun setStatusNotification(on: Boolean) = Unit
    override fun setLogTime(value: String) = Unit
    override fun setVerboseLog(on: Boolean) = Unit
}

@AppPreviews
@Composable
private fun SettingsScreenPreview() {
    AppTheme { Surface { SettingsScreen(SettingsUiState(), NoSettingsActions) } }
}
