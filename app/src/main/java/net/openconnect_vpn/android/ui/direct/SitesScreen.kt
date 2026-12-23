package net.openconnect_vpn.android.ui.direct

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.State
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.text.input.KeyboardCapitalization
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList
import net.openconnect_vpn.android.data.DirectDomains
import net.openconnect_vpn.android.data.RouteProbe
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.data.Cidr
import net.openconnect_vpn.android.ui.components.RowContentPadding
import net.openconnect_vpn.android.ui.components.rowColors
import net.openconnect_vpn.android.ui.components.SectionCard
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

interface SitesActions {
    fun back()

    fun openSites()

    fun setEnabled(on: Boolean)

    fun setSite(host: String, on: Boolean)

    fun setInput(text: String)

    fun add()

    fun addToList(host: String)

    fun remove(host: String)

    fun testAll()

    fun testInput()

    fun test(host: String)

    fun addDirect(result: RouteProbe.Result)

    fun addDirect(results: List<RouteProbe.Result>)
}

/** Called when a row is composed, so a test can count recompositions per row. */
internal var onSiteComposed: ((String) -> Unit)? = null

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SitesScreen(
    state: SitesUiState,
    board: ProbeBoard,
    actions: SitesActions,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val hosts = remember(state.own) { state.own.toPersistentList() }
    val covered = remember(state.covered) { state.covered.toPersistentList() }
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sites_title)) },
                navigationIcon = {
                    IconButton(onClick = actions::back) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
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
            Notes(state, testing = true)
            SectionCard {
                Summary(state)
                TestAll(board, hosts, state.canTest, covered, actions::testAll, actions::addDirect)
                AddField(state, actions)
                state.rows.forEach { row ->
                    key(row.host) {
                        SiteItem(
                            row = row,
                            probe = board.state(row.host),
                            canTest = state.canTest,
                            covered = covered,
                            directOn = state.enabled,
                            looked = state.lookedUpAt != null,
                            onSwitch = { actions.setSite(row.host, it) },
                            onRemove = { actions.remove(row.host) },
                            onTest = { actions.test(row.host) },
                            onSendDirect = actions::addDirect,
                        )
                    }
                }
            }
            val tried = state.triedOutside
            if (tried.isNotEmpty()) {
                SectionCard(title = stringResource(R.string.sites_tried)) {
                    tried.forEach { host ->
                        key(host) {
                            TriedItem(
                                host = host,
                                probe = board.state(host),
                                canTest = state.canTest,
                                covered = covered,
                                directOn = state.enabled,
                                onTest = { actions.test(host) },
                                onAddToList = { actions.addToList(host) },
                                onSendDirect = actions::addDirect,
                            )
                        }
                    }
                }
            }
            Text(
                stringResource(R.string.direct_dns_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.route_test_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun Notes(state: SitesUiState, testing: Boolean) {
    val error = when {
        !state.supported -> R.string.direct_needs_android_13
        state.routesFollowServer -> R.string.direct_routes_note
        testing && state.connected && state.appIsDirect -> R.string.route_test_app_direct
        else -> null
    }
    if (error != null) {
        Text(
            stringResource(error),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
    if (testing && !state.connected) {
        Text(
            stringResource(R.string.route_test_connect),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** How many sites and addresses are in use, and when the addresses were last found. */
@Composable
private fun Summary(state: SitesUiState) {
    val looked = state.lookedUpAt?.let {
        DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
    }
    ListItem(
        colors = rowColors(),
        contentPadding = RowContentPadding,
        supportingContent = {
            Text(
                if (looked == null) {
                    stringResource(R.string.direct_sites_none_yet)
                } else {
                    stringResource(R.string.direct_site_looked_up, looked)
                },
            )
        },
    ) { Text(stringResource(R.string.direct_sites_total, state.rows.size, state.addressCount)) }
}

/** A result through the VPN, at a public address that no range of the list covers yet. */
private fun canAdd(result: RouteProbe.Result, covered: List<Cidr>): Boolean {
    val address = result.remoteIp ?: return false
    return result.outcome == RouteProbe.Outcome.Vpn && result.suggestion != null && !isCovered(address, covered) &&
        DirectDomains.literal(address)?.let(DirectDomains::hostRoute) != null
}

private fun isCovered(address: String, covered: List<Cidr>): Boolean =
    DirectDomains.literal(address)?.let { bytes -> covered.any { DirectDomains.contains(it, bytes) } } == true

/** Tries every listed site, and says how far it is and how it went. Reads the rows' states here, not in the screen. */
@Composable
private fun TestAll(
    board: ProbeBoard,
    hosts: ImmutableList<String>,
    canTest: Boolean,
    covered: ImmutableList<Cidr>,
    onClick: () -> Unit,
    onAddAll: (List<RouteProbe.Result>) -> Unit,
) {
    val probes = hosts.map { board.state(it).value }
    val testing = probes.count { it == Probe.Testing }
    val results = probes.mapNotNull { (it as? Probe.Done)?.result }.toPersistentList()
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(onClick = onClick, enabled = canTest && hosts.isNotEmpty() && testing == 0) {
            Text(
                if (testing > 0) {
                    stringResource(R.string.route_test_progress, results.size, hosts.size)
                } else {
                    stringResource(R.string.route_test_all, hosts.size)
                },
            )
        }
        if (testing == 0 && results.isNotEmpty()) {
            Text(summary(results), style = MaterialTheme.typography.bodyMedium)
            val addable = results.filter { canAdd(it, covered) }
            if (addable.isNotEmpty()) {
                OutlinedButton(onClick = { onAddAll(addable) }) {
                    Text(stringResource(R.string.route_test_add_all, addable.size))
                }
            }
        }
    }
}

@Composable
@ReadOnlyComposable
private fun summary(results: ImmutableList<RouteProbe.Result>): String {
    val direct = results.count { it.outcome == RouteProbe.Outcome.Direct }
    val vpn = results.count { it.outcome == RouteProbe.Outcome.Vpn }
    val none = results.count { it.outcome == RouteProbe.Outcome.Unreachable }
    // leave out what did not happen
    return listOfNotNull(
        stringResource(R.string.route_test_part_direct, direct).takeIf { direct > 0 },
        stringResource(R.string.route_test_part_vpn, vpn).takeIf { vpn > 0 },
        stringResource(R.string.route_test_part_none, none).takeIf { none > 0 },
    ).joinToString(" · ")
}

@Composable
private fun AddField(state: SitesUiState, actions: SitesActions) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val kind = state.inputKind
        OutlinedTextField(
            value = state.input,
            onValueChange = actions::setInput,
            label = { Text(stringResource(R.string.direct_add_label)) },
            placeholder = { Text(stringResource(R.string.sites_add_placeholder)) },
            isError = kind == InputKind.Invalid,
            supportingText = {
                Text(
                    when (kind) {
                        InputKind.Invalid -> stringResource(R.string.direct_invalid)
                        InputKind.Listed -> stringResource(R.string.sites_add_listed)
                        InputKind.Address -> stringResource(R.string.sites_add_address)
                        else -> state.preview?.let { stringResource(R.string.sites_add_preview, it) }
                            ?: stringResource(R.string.sites_add_hint)
                    },
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { if (state.canAdd) actions.add() }),
            modifier = Modifier.weight(1f),
        )
        Column {
            TextButton(onClick = actions::add, enabled = state.canAdd) { Text(stringResource(R.string.add)) }
            TextButton(
                onClick = actions::testInput,
                enabled = state.canTest && state.testTarget != null,
            ) { Text(stringResource(R.string.route_test_one)) }
        }
    }
}

/**
 * A site of the list with its switch, the answer of its last test, and how many addresses it was found at.
 * It reads only its own [probe], so when another site finishes this row is left as it is. Opened, it shows
 * the addresses and a button to take the site out of the list, which asks first.
 */
@Composable
private fun SiteItem(
    row: SiteRow,
    probe: State<Probe>,
    canTest: Boolean,
    covered: ImmutableList<Cidr>,
    directOn: Boolean,
    looked: Boolean,
    onSwitch: (Boolean) -> Unit,
    onRemove: () -> Unit,
    onTest: () -> Unit,
    onSendDirect: (RouteProbe.Result) -> Unit,
) {
    SideEffect { onSiteComposed?.invoke(row.host) }
    var expanded by rememberSaveable(row.host) { mutableStateOf(false) }
    var confirming by rememberSaveable(row.host) { mutableStateOf(false) }
    val addresses = row.addresses
    val show = stringResource(R.string.direct_site_show, row.host)
    val hide = stringResource(R.string.direct_site_hide, row.host)
    val label = stringResource(R.string.direct_site_switch, row.host)
    ListItem(
        colors = rowColors(),
        contentPadding = RowContentPadding,
        modifier = Modifier.clickable(onClickLabel = if (expanded) hide else show) { expanded = !expanded },
        leadingContent = { TestButton(row.host, probe, canTest, onTest) },
        supportingContent = {
            Column(Modifier.fillMaxWidth()) {
                if (row.name != null) Text(row.host)
                Text(
                    when {
                        !row.active -> stringResource(R.string.direct_summary_off)
                        addresses == null -> stringResource(if (looked) R.string.direct_site_no_address else R.string.direct_site_not_looked_up)
                        else -> pluralStringResource(R.plurals.direct_addresses, addresses.size, addresses.size)
                    },
                )
                Probing(row.host, probe, covered, directOn, onSendDirect)
                if (expanded) {
                    if (!addresses.isNullOrEmpty()) {
                        Column(Modifier.padding(top = 4.dp)) {
                            addresses.forEach { Text(it.display, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                    TextButton(
                        onClick = { confirming = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) { Text(stringResource(R.string.direct_remove_button), color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        trailingContent = {
            Switch(
                checked = row.active,
                onCheckedChange = onSwitch,
                modifier = Modifier.semantics { contentDescription = label },
            )
        },
    ) { Text(row.name ?: row.host) }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.direct_remove_title, row.host)) },
            text = { Text(stringResource(R.string.direct_remove_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    onRemove()
                }) { Text(stringResource(R.string.direct_remove_button), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** A site that was tried from the box and is not in the list. */
@Composable
private fun TriedItem(
    host: String,
    probe: State<Probe>,
    canTest: Boolean,
    covered: ImmutableList<Cidr>,
    directOn: Boolean,
    onTest: () -> Unit,
    onAddToList: () -> Unit,
    onSendDirect: (RouteProbe.Result) -> Unit,
) {
    SideEffect { onSiteComposed?.invoke(host) }
    ListItem(
        colors = rowColors(),
        contentPadding = RowContentPadding,
        leadingContent = { TestButton(host, probe, canTest, onTest) },
        supportingContent = {
            Column(Modifier.fillMaxWidth()) {
                Probing(host, probe, covered, directOn, onSendDirect)
                // an address has no name to list
                if (DirectDomains.normalizeHost(host) != null) {
                    TextButton(onClick = onAddToList, contentPadding = PaddingValues(0.dp)) {
                        Text(stringResource(R.string.sites_add_to_list))
                    }
                }
            }
        },
    ) { Text(host) }
}

/**
 * The button that tries a site, by icon only. While the site is being tried, on its own or with the others,
 * it is a spinner. Reads only its own [probe].
 */
@Composable
private fun TestButton(host: String, probe: State<Probe>, canTest: Boolean, onTest: () -> Unit) {
    val current = probe.value
    if (current == Probe.Testing) {
        val testing = stringResource(R.string.route_test_testing_label)
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(24.dp)
                    .semantics { contentDescription = testing },
                strokeWidth = 2.dp,
            )
        }
    } else {
        IconButton(onClick = onTest, enabled = canTest) {
            Icon(
                painterResource(R.drawable.ic_sync),
                contentDescription = stringResource(
                    if (current is Probe.Done) R.string.route_test_site_again else R.string.route_test_site,
                    host,
                ),
            )
        }
    }
}

/** The answer of the last test of a site, and what can be done with it. */
@Composable
private fun Probing(
    host: String,
    probe: State<Probe>,
    covered: ImmutableList<Cidr>,
    directOn: Boolean,
    onSendDirect: (RouteProbe.Result) -> Unit,
) {
    val result = (probe.value as? Probe.Done)?.result
    // an address typed in as the site would only repeat itself
    val address = result?.remoteIp?.takeIf { it != host }
    // only an answer through the VPN has anything to add to the direct list
    val tested = result?.takeIf { it.outcome == RouteProbe.Outcome.Vpn }?.remoteIp
    val listed = tested != null && isCovered(tested, covered)
    val addable = result != null && canAdd(result, covered)
    if (result != null) Outcome(result)
    address?.let { Text(it) }
    if (listed) {
        Text(
            stringResource(if (directOn) R.string.route_test_in_list else R.string.route_test_in_list_off, tested.orEmpty()),
            color = MaterialTheme.colorScheme.primary,
        )
    } else if (addable) {
        TextButton(
            onClick = { onSendDirect(result!!) },
            contentPadding = PaddingValues(0.dp),
        ) { Text(stringResource(R.string.route_test_add, tested.orEmpty())) }
    }
}

/** The answer, short, with an icon. */
@Composable
private fun Outcome(result: RouteProbe.Result) {
    val (icon, label, color) = when (result.outcome) {
        RouteProbe.Outcome.Direct ->
            Triple(R.drawable.ic_public, R.string.per_app_route_direct, MaterialTheme.colorScheme.tertiary)
        RouteProbe.Outcome.Vpn ->
            Triple(R.drawable.ic_shield, R.string.per_app_route_vpn, MaterialTheme.colorScheme.primary)
        RouteProbe.Outcome.Unreachable ->
            Triple(R.drawable.ic_error, R.string.route_test_unreachable, MaterialTheme.colorScheme.error)
    }
    val text = stringResource(label)
    val source = result.localIp?.let { stringResource(R.string.route_test_source_ip, it) }
    Row(
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = listOfNotNull(text, source).joinToString(". ")
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

@AppPreviews
@Composable
private fun SitesScreenPreview() {
    val board = remember {
        ProbeBoard().apply {
            finish(RouteProbe.Result("www.baidu.com", "110.242.68.4", "10.8.0.5", RouteProbe.Outcome.Vpn))
            finish(RouteProbe.Result("m.taobao.com", "155.102.4.43", "192.168.1.20", RouteProbe.Outcome.Direct))
            start(listOf("example.cn"))
        }
    }
    AppTheme {
        Surface {
            SitesScreen(
                state = SitesUiState(
                    enabled = true,
                    own = listOf("www.baidu.com", "m.taobao.com", "example.cn"),
                    off = setOf("example.cn"),
                    addresses = mapOf(
                        "www.baidu.com" to listOf(Cidr("110.242.68.4", 32), Cidr("110.242.68.3", 32)),
                        "m.taobao.com" to listOf(Cidr("155.102.4.43", 32)),
                    ),
                    lookedUpAt = System.currentTimeMillis() - 5 * 60_000,
                    connected = true,
                    input = "bad host",
                    tried = listOf("down.example.cn"),
                ),
                board = board,
                actions = NoActions,
            )
        }
    }
}

internal object NoActions : SitesActions {
    override fun back() = Unit
    override fun openSites() = Unit
    override fun setEnabled(on: Boolean) = Unit
    override fun setSite(host: String, on: Boolean) = Unit
    override fun setInput(text: String) = Unit
    override fun add() = Unit
    override fun addToList(host: String) = Unit
    override fun remove(host: String) = Unit
    override fun testAll() = Unit
    override fun testInput() = Unit
    override fun test(host: String) = Unit
    override fun addDirect(result: RouteProbe.Result) = Unit
    override fun addDirect(results: List<RouteProbe.Result>) = Unit
}
