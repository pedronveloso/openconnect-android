package net.openconnect_vpn.android.ui.direct

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.key
import androidx.compose.runtime.State
import androidx.compose.runtime.SideEffect
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.ui.components.RowContentPadding
import net.openconnect_vpn.android.ui.components.rowColors
import net.openconnect_vpn.android.data.RouteProbe
import net.openconnect_vpn.android.ui.components.SectionCard
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

interface RouteTestActions {
    fun back()

    fun setInput(text: String)

    fun testPresets()

    fun testInput()

    fun test(destination: String)

    fun addDirect(result: RouteProbe.Result)
}

@Suppress("ComposeViewModelForwarding")
@Composable
fun RouteTestRoute(
    uuid: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    application: Application = LocalContext.current.applicationContext as Application,
    viewModel: RouteTestViewModel = viewModel(key = "route-test-$uuid") { RouteTestViewModel(application, uuid) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }
    val actions = remember(viewModel, onClose) {
        object : RouteTestActions {
            override fun back() = onClose()
            override fun setInput(text: String) = viewModel.setInput(text)
            override fun testPresets() = viewModel.testPresets()
            override fun testInput() = viewModel.testInput()
            override fun test(destination: String) = viewModel.test(listOf(destination))
            override fun addDirect(result: RouteProbe.Result) = viewModel.addDirect(result)
        }
    }
    RouteTestScreen(state, viewModel.board, actions, modifier, snackbar)
}

/** Called when a row is composed, so a test can count recompositions per row. */
internal var onSiteComposed: ((String) -> Unit)? = null

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteTestScreen(
    state: RouteTestUiState,
    board: ProbeBoard,
    actions: RouteTestActions,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.route_test_title)) },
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
            val note = when {
                !state.connected -> R.string.route_test_connect
                state.appIsDirect -> R.string.route_test_app_direct
                else -> null
            }
            if (note != null) {
                Text(stringResource(note), color = MaterialTheme.colorScheme.error)
            }
            SectionCard(title = stringResource(R.string.route_test_samples)) {
                TestAll(board, SAMPLE_HOSTS, state.canTest, actions::testPresets)
                RouteProbe.presets.forEach { (name, host) ->
                    key(host) {
                        SiteRow(
                            title = name,
                            host = host,
                            probe = board.state(host),
                            enabled = state.canTest,
                            onTest = { actions.test(host) },
                            onSendDirect = actions::addDirect,
                        )
                    }
                }
            }
            SectionCard(title = stringResource(R.string.route_test_custom)) {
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
                        label = { Text(stringResource(R.string.route_test_input)) },
                        isError = state.inputInvalid,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { actions.testInput() }),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = actions::testInput,
                        enabled = state.canTest && state.input.isNotBlank() && !state.inputInvalid,
                    ) { Text(stringResource(R.string.route_test_one)) }
                }
                state.custom.forEach { host ->
                    key(host) {
                        SiteRow(
                            title = host,
                            host = null,
                            probe = board.state(host),
                            enabled = state.canTest,
                            onTest = { actions.test(host) },
                            onSendDirect = actions::addDirect,
                        )
                    }
                }
            }
            Text(
                stringResource(R.string.route_test_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val SAMPLE_HOSTS = RouteProbe.presets.map { it.second }

/** Tests every sample, and says how far it is and how it went. Reads the rows' states here, not in the screen. */
@Composable
private fun TestAll(board: ProbeBoard, hosts: List<String>, canTest: Boolean, onClick: () -> Unit) {
    val probes = hosts.map { board.state(it).value }
    val testing = probes.count { it == Probe.Testing }
    val results = probes.mapNotNull { (it as? Probe.Done)?.result }
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(onClick = onClick, enabled = canTest && testing == 0) {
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
        }
    }
}

@Composable
private fun summary(results: List<RouteProbe.Result>): String {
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

/**
 * A site and how it fared, on one row. It reads only its own [probe], so when
 * another site finishes this row is left as it is.
 */
@Composable
private fun SiteRow(
    title: String,
    host: String?,
    probe: State<Probe>,
    enabled: Boolean,
    onTest: () -> Unit,
    onSendDirect: (RouteProbe.Result) -> Unit,
    modifier: Modifier = Modifier,
) {
    SideEffect { onSiteComposed?.invoke(host ?: title) }
    val current = probe.value
    val result = (current as? Probe.Done)?.result
    // an address typed in as the site would only repeat itself
    val address = result?.remoteIp?.takeIf { it != title && it != host }
    ListItem(
        colors = rowColors(),
        contentPadding = RowContentPadding,
        modifier = modifier,
        supportingContent = if (host != null || address != null || result?.suggestion != null) {
            {
                Column {
                    host?.let { Text(it) }
                    address?.let { Text(it) }
                    if (result?.suggestion != null) {
                        TextButton(
                            onClick = { onSendDirect(result) },
                            contentPadding = PaddingValues(0.dp),
                        ) { Text(stringResource(R.string.route_test_add)) }
                    }
                }
            }
        } else {
            null
        },
        trailingContent = {
            when (current) {
                Probe.Testing -> {
                    val testing = stringResource(R.string.route_test_testing_label)
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(24.dp)
                            .semantics { contentDescription = testing },
                        strokeWidth = 2.dp,
                    )
                }

                is Probe.Done -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Outcome(current.result)
                    IconButton(onClick = onTest, enabled = enabled) {
                        Icon(painterResource(R.drawable.ic_sync), stringResource(R.string.route_test_again))
                    }
                }

                Probe.Idle -> TextButton(onClick = onTest, enabled = enabled) {
                    Text(stringResource(R.string.route_test_one))
                }
            }
        },
    ) { Text(title) }
}

/** The answer, short, with an icon. */
@Composable
private fun Outcome(result: RouteProbe.Result) {
    val (icon, label, color) = when (result.outcome) {
        RouteProbe.Outcome.Direct ->
            Triple(R.drawable.ic_public, R.string.route_test_direct, MaterialTheme.colorScheme.tertiary)
        RouteProbe.Outcome.Vpn ->
            Triple(R.drawable.ic_shield, R.string.route_test_vpn, MaterialTheme.colorScheme.primary)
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

private object NoRouteTestActions : RouteTestActions {
    override fun back() = Unit
    override fun setInput(text: String) = Unit
    override fun testPresets() = Unit
    override fun testInput() = Unit
    override fun test(destination: String) = Unit
    override fun addDirect(result: RouteProbe.Result) = Unit
}

@AppPreviews
@Composable
private fun RouteTestPreview() {
    val board = remember {
        ProbeBoard().apply {
            finish(RouteProbe.Result("www.baidu.com", "110.242.68.4", "10.8.0.5", RouteProbe.Outcome.Vpn))
            finish(RouteProbe.Result("m.taobao.com", "155.102.4.43", "192.168.1.20", RouteProbe.Outcome.Direct))
            finish(RouteProbe.Result("down.example.cn", null, null, RouteProbe.Outcome.Unreachable))
            start(listOf("im.qq.com"))
        }
    }
    AppTheme {
        Surface {
            RouteTestScreen(
                RouteTestUiState(connected = true, custom = listOf("down.example.cn")),
                board,
                NoRouteTestActions,
            )
        }
    }
}
