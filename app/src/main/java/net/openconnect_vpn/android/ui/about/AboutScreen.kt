package net.openconnect_vpn.android.ui.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.ui.components.ActionRow
import net.openconnect_vpn.android.ui.components.NavigationRow
import net.openconnect_vpn.android.ui.components.SectionCard
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

private const val AUTHOR_URL = "https://pedronveloso.com/"
private const val WEBSITE_URL = "https://tunnel.pnvdigital.com/"
private const val PRIVACY_POLICY_URL = "https://tunnel.pnvdigital.com/privacy/"

@Composable
fun AboutScreen(
    version: String,
    onOpenLink: (String) -> Unit,
    onDisclosures: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Page(stringResource(R.string.about_title), onBack, modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                painterResource(R.drawable.pnv_tunnel_icon),
                contentDescription = null,
                Modifier
                    .size(96.dp)
                    .clip(CircleShape),
            )
            Text(stringResource(R.string.app), style = MaterialTheme.typography.headlineMedium)
            Text(
                stringResource(R.string.about_version, version),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SectionCard {
            LinkRow(stringResource(R.string.about_created_by), AUTHOR_URL, onOpenLink)
        }
        SectionCard(title = stringResource(R.string.about_based_on)) {
            LinkRow("ICS OpenConnect", "https://gitlab.com/openconnect/ics-openconnect", onOpenLink)
            LinkRow("OpenVPN for Android", "https://github.com/schwabe/ics-openvpn", onOpenLink)
            LinkRow("OpenConnect", "https://www.infradead.org/openconnect/", onOpenLink)
        }
        Text(
            stringResource(R.string.about_license),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
        SectionCard {
            LinkRow(stringResource(R.string.about_website), WEBSITE_URL, onOpenLink)
            LinkRow(stringResource(R.string.about_privacy_policy), PRIVACY_POLICY_URL, onOpenLink)
            NavigationRow(title = stringResource(R.string.about_disclosures), onClick = onDisclosures)
        }
    }
}

@Composable
fun DisclosuresScreen(onOpenLink: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Page(stringResource(R.string.about_disclosures), onBack, modifier) {
        SectionCard(title = stringResource(R.string.about_contributors)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                contributors.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        SectionCard(title = stringResource(R.string.about_libraries)) {
            libraries.forEach {
                ActionRow(title = it.name, supportingText = it.notice, onClick = { onOpenLink(it.url) })
            }
        }
        Text(
            stringResource(R.string.about_warranty),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Page(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
private fun LinkRow(title: String, url: String, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    ActionRow(
        title = title,
        supportingText = url.removePrefix("https://").removePrefix("www.").removeSuffix("/"),
        onClick = { onOpen(url) },
        content = { Icon(painterResource(R.drawable.ic_open_in_new), contentDescription = null) },
        modifier = modifier,
    )
}

@AppPreviews
@Composable
private fun AboutScreenPreview() {
    AppTheme { Surface { AboutScreen("1.12", {}, {}, {}) } }
}

@AppPreviews
@Composable
private fun DisclosuresScreenPreview() {
    AppTheme { Surface { DisclosuresScreen({}, {}) } }
}
