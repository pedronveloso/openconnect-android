package net.openconnect_vpn.android.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.res.stringResource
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
private fun Headline(text: String, dot: Color, supportingText: String?) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(12.dp)
                    .background(dot, CircleShape),
            )
            Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 12.dp))
        }
        if (supportingText != null) {
            Text(supportingText, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ColumnScope.Disconnected(state: ConnectionUiState.Disconnected, onConnect: () -> Unit) {
    Headline(
        text = stringResource(R.string.status_disconnected),
        dot = MaterialTheme.colorScheme.outline,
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
        dot = MaterialTheme.colorScheme.primary,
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
private fun ColumnScope.Connected(state: ConnectionUiState.Connected, onDisconnect: () -> Unit) {
    Headline(
        text = stringResource(R.string.status_connected),
        dot = AppTheme.statusColors.connected,
        supportingText = state.profileName,
    )
    Text(state.uptime, style = MaterialTheme.typography.displaySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Traffic(stringResource(R.string.downloaded), state.downloaded, state.downloadRate, Modifier.weight(1f))
        Traffic(stringResource(R.string.uploaded), state.uploaded, state.uploadRate, Modifier.weight(1f))
    }
    Text(
        stringResource(R.string.status_server_address, state.server, state.address),
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
    )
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
private fun Traffic(label: String, total: String, rate: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(total, style = MaterialTheme.typography.titleMedium)
        Text(rate, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ColumnScope.Failed(state: ConnectionUiState.Failed, onRetry: () -> Unit, onViewLog: () -> Unit) {
    Headline(
        text = stringResource(R.string.error_connection_failed),
        dot = MaterialTheme.colorScheme.error,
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
