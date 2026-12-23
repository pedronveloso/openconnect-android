package net.openconnect_vpn.android.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

/** The centerpiece of the home screen: the state of the VPN and the one thing to do about it. */
@Composable
fun StatusCard(
    state: ConnectionUiState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onViewLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.statusColors
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (state) {
        is ConnectionUiState.Connected -> colors.connectedContainer to colors.onConnectedContainer
        is ConnectionUiState.Failed -> scheme.errorContainer to scheme.onErrorContainer
        is ConnectionUiState.Connecting -> scheme.secondaryContainer to scheme.onSecondaryContainer
        is ConnectionUiState.Disconnected -> scheme.surfaceContainerHigh to scheme.onSurface
    }
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        contentColor = content,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state) {
                is ConnectionUiState.Disconnected -> Disconnected(state, onConnect)
                is ConnectionUiState.Connecting -> Connecting(state, onDisconnect)
                is ConnectionUiState.Connected -> Connected(state, onDisconnect)
                is ConnectionUiState.Failed -> Failed(state, onConnect, onViewLog)
            }
        }
    }
}

@Composable
private fun Headline(text: String, @DrawableRes icon: Int, tint: Color, supportingText: String?) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
            Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 8.dp))
        }
        if (supportingText != null) {
            Text(supportingText, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

/** An icon, what the value is, and the value. */
@Composable
private fun InfoRow(@DrawableRes icon: Int, label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ColumnScope.Disconnected(state: ConnectionUiState.Disconnected, onConnect: () -> Unit) {
    Headline(
        text = stringResource(R.string.status_disconnected),
        icon = R.drawable.ic_shield,
        tint = MaterialTheme.colorScheme.outline,
        supportingText = state.profileName ?: stringResource(R.string.status_no_profile),
    )
    Button(onClick = onConnect, enabled = state.profileName != null, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.connect))
    }
}

@Composable
private fun ColumnScope.Connecting(state: ConnectionUiState.Connecting, onCancel: () -> Unit) {
    Headline(
        text = stringResource(R.string.status_connecting),
        icon = R.drawable.ic_sync,
        tint = MaterialTheme.colorScheme.primary,
        supportingText = stringResource(R.string.status_profile_step, state.profileName, state.step),
    )
    LinearProgressIndicator(Modifier.fillMaxWidth())
    OutlinedButton(
        onClick = onCancel,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalContentColor.current),
        border = BorderStroke(1.dp, LocalContentColor.current),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.cancel))
    }
}

@Composable
private fun ColumnScope.Connected(
    state: ConnectionUiState.Connected,
    onDisconnect: () -> Unit,
) {
    Headline(
        text = stringResource(R.string.status_connected),
        icon = R.drawable.ic_check_circle,
        tint = AppTheme.statusColors.connected,
        supportingText = state.profileName,
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_schedule), stringResource(R.string.uptime_label), Modifier.size(24.dp))
        Text(state.uptime, style = MaterialTheme.typography.displaySmall)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Traffic(
            R.drawable.ic_arrow_downward,
            stringResource(R.string.downloaded),
            state.downloaded,
            state.downloadRate,
            Modifier.weight(1f),
        )
        Traffic(
            R.drawable.ic_arrow_upward,
            stringResource(R.string.uploaded),
            state.uploaded,
            state.uploadRate,
            Modifier.weight(1f),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        InfoRow(
            R.drawable.ic_dns,
            stringResource(R.string.server_label),
            listOf(state.server, state.gateway).filter { it.isNotEmpty() }.joinToString("\n") + "\n" +
                state.serverLocation.ifBlank { stringResource(R.string.location_not_provided) },
        )
        if (state.address.isNotEmpty()) {
            InfoRow(R.drawable.ic_lan, stringResource(R.string.vpn_ip_label), state.address)
        }
    }
    Button(
        onClick = onDisconnect,
        colors = ButtonDefaults.buttonColors(
            containerColor = AppTheme.statusColors.onConnectedContainer,
            contentColor = AppTheme.statusColors.connectedContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.disconnect))
    }
}

@Composable
private fun Traffic(
    @DrawableRes icon: Int,
    label: String,
    total: String,
    rate: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 4.dp))
        }
        Text(total, style = MaterialTheme.typography.titleMedium)
        Text(rate, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ColumnScope.Failed(state: ConnectionUiState.Failed, onRetry: () -> Unit, onViewLog: () -> Unit) {
    Headline(
        text = stringResource(R.string.error_connection_failed),
        icon = R.drawable.ic_error,
        tint = MaterialTheme.colorScheme.error,
        supportingText = stringResource(R.string.status_profile_step, state.profileName, state.reason),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onRetry, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.retry)) }
        TextButton(onClick = onViewLog, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.view_log)) }
    }
}

private class ConnectionStates : PreviewParameterProvider<ConnectionUiState> {
    override val values = sequenceOf(
        ConnectionUiState.Disconnected("Work"),
        ConnectionUiState.Disconnected(null),
        ConnectionUiState.Connecting("Work", "Authenticating"),
        ConnectionUiState.Connected(
            profileName = "Work",
            uptime = "01:23:45",
            downloaded = "20.6 MB",
            uploaded = "3.1 MB",
            downloadRate = "1.2 Mbit/s",
            uploadRate = "84 kbit/s",
            server = "vpn.example.com",
            address = "10.8.0.14",
        ),
        ConnectionUiState.Failed("Work", "Error connecting to host."),
    )
}

@AppPreviews
@Composable
private fun StatusCardPreview(@PreviewParameter(ConnectionStates::class) state: ConnectionUiState) {
    AppTheme {
        Surface {
            StatusCard(state, onConnect = {}, onDisconnect = {}, onViewLog = {}, modifier = Modifier.padding(16.dp))
        }
    }
}
