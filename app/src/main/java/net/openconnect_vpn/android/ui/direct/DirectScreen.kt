package net.openconnect_vpn.android.ui.direct

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.ui.components.NavigationRow
import net.openconnect_vpn.android.ui.components.SectionCard
import net.openconnect_vpn.android.ui.components.SwitchRow
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

/** Direct websites: the switch, and the way into the list of sites, which is managed on its own screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectScreen(
    state: SitesUiState,
    actions: SitesActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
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
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Notes(state, testing = false)
            SectionCard {
                SwitchRow(
                    title = stringResource(R.string.direct_enable),
                    supportingText = stringResource(R.string.direct_enable_summary),
                    checked = state.enabled,
                    enabled = state.supported,
                    onCheckedChange = actions::setEnabled,
                )
            }
            SectionCard {
                NavigationRow(
                    title = stringResource(R.string.sites_title),
                    supportingText = stringResource(R.string.direct_sites_total, state.rows.size, state.addressCount),
                    icon = R.drawable.ic_public,
                    onClick = actions::openSites,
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

@AppPreviews
@Composable
private fun DirectScreenPreview() {
    AppTheme {
        Surface {
            DirectScreen(
                state = SitesUiState(enabled = true, own = listOf("www.baidu.com", "m.taobao.com")),
                actions = NoActions,
            )
        }
    }
}
