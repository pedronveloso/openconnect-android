package net.openconnect_vpn.android.ui.traffic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.immutableListOf
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.core.OpenVpnService
import net.openconnect_vpn.android.data.TunnelBytes
import net.openconnect_vpn.android.ui.components.SectionCard
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

private const val ROOT_UID = 0

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrafficScreen(state: TrafficUiState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.traffic_by_app)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
            )
        },
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state is TrafficUiState.Connected) {
                item {
                    SectionCard(title = stringResource(R.string.traffic_session)) {
                        TrafficAmounts(state.totals, Modifier.padding(16.dp))
                    }
                }
            }
            when (state) {
                TrafficUiState.Disconnected -> item { TrafficStatus(R.string.traffic_disconnected) }
                is TrafficUiState.Unavailable -> item { TrafficStatus(R.string.traffic_unavailable) }
                is TrafficUiState.Empty -> item { TrafficStatus(R.string.traffic_empty) }
                is TrafficUiState.Usage -> {
                    items(state.apps, key = { it.uid }) { app ->
                        val shared = app.packageLabels.size > 1
                        val rootWithoutPackage = app.uid == ROOT_UID && app.packageLabels.isEmpty()
                        TrafficRow(
                            title = when {
                                shared -> stringResource(R.string.traffic_shared_apps, app.uid)
                                rootWithoutPackage -> stringResource(R.string.traffic_root_uid)
                                else -> app.packageLabels.singleOrNull()
                                    ?: stringResource(R.string.traffic_unknown_app, app.uid)
                            },
                            bytes = app.bytes,
                            vpnSeen = true,
                            details = when {
                                shared -> app.packageLabels
                                rootWithoutPackage -> immutableListOf(stringResource(R.string.traffic_root_uid_detail))
                                else -> immutableListOf()
                            },
                        )
                    }
                    if (state.unattributed.total > 0) {
                        item {
                            TrafficRow(
                                title = stringResource(R.string.traffic_unattributed),
                                bytes = state.unattributed,
                                vpnSeen = false,
                                details = immutableListOf(stringResource(R.string.traffic_unattributed_detail)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrafficStatus(message: Int) {
    Text(stringResource(message), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun TrafficRow(title: String, bytes: TunnelBytes, vpnSeen: Boolean, details: ImmutableList<String>) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (vpnSeen) VpnSeenBadge()
            if (details.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    details.forEach { detail ->
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TrafficAmounts(bytes)
        }
    }
}

@Composable
private fun TrafficAmounts(bytes: TunnelBytes, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        TrafficAmount(stringResource(R.string.traffic_received), bytes.received, Modifier.weight(1f))
        TrafficAmount(stringResource(R.string.traffic_sent), bytes.sent, Modifier.weight(1f))
    }
}

@Composable
private fun TrafficAmount(label: String, bytes: Long, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(OpenVpnService.humanReadableByteCount(bytes, false), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun VpnSeenBadge() {
    val colors = AppTheme.statusColors
    Surface(
        shape = MaterialTheme.shapes.small,
        color = colors.connectedContainer,
        contentColor = colors.onConnectedContainer,
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_shield), contentDescription = null, modifier = Modifier.size(14.dp))
            Text(stringResource(R.string.traffic_vpn_seen), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@AppPreviews
@Composable
private fun TrafficScreenPreview() {
    AppTheme {
        TrafficScreen(
            TrafficUiState.Usage(
                totals = TunnelBytes(44_739_240, 2_465_770),
                apps = listOf(
                    AppTrafficRow(10100, immutableListOf("Firefox"), TunnelBytes(44_100_000, 2_412_000)),
                    AppTrafficRow(1001, immutableListOf("Phone", "SIM Toolkit"), TunnelBytes(250_000, 7_600)),
                    AppTrafficRow(0, immutableListOf(), TunnelBytes(120, 90)),
                ),
                unattributed = TunnelBytes(389_120, 46_080),
            ),
            onBack = {},
        )
    }
}
