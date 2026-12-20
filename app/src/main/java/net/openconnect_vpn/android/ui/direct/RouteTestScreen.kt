package net.openconnect_vpn.android.ui.direct

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
    RouteTestScreen(state, actions, modifier, snackbar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteTestScreen(
    state: RouteTestUiState,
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
                Button(
                    onClick = actions::testPresets,
                    enabled = state.canTest,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) { Text(stringResource(R.string.route_test_all, RouteProbe.presets.size)) }
                RouteProbe.presets.forEach { (name, host) ->
                    ListItem(
                        colors = rowColors(),
        contentPadding = RowContentPadding,
                        supportingContent = { Text(host) },
                        trailingContent = {
                            TextButton(onClick = { actions.test(host) }, enabled = state.canTest) {
                                Text(stringResource(R.string.route_test_one))
                            }
                        },
                    ) { Text(name) }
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
            }
            if (state.testing) Text(stringResource(R.string.route_test_running))
            if (state.results.isNotEmpty()) {
                SectionCard(title = stringResource(R.string.route_test_results)) {
                    state.results.forEach { result -> ResultRow(result, actions) }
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

@Composable
private fun ResultRow(result: RouteProbe.Result, actions: RouteTestActions) {
    val outcome = stringResource(
        when (result.outcome) {
            RouteProbe.Outcome.Direct -> R.string.route_test_direct
            RouteProbe.Outcome.Vpn -> R.string.route_test_vpn
            RouteProbe.Outcome.Unreachable -> R.string.route_test_unreachable
        },
    )
    ListItem(
        colors = rowColors(),
        contentPadding = RowContentPadding,
        supportingContent = {
            Column {
                Text(outcome)
                result.remoteIp?.let { Text(stringResource(R.string.route_test_destination_ip, it)) }
                result.localIp?.let { Text(stringResource(R.string.route_test_source_ip, it)) }
            }
        },
        trailingContent = {
            if (result.suggestion != null) {
                TextButton(onClick = { actions.addDirect(result) }) { Text(stringResource(R.string.route_test_add)) }
            }
        },
    ) { Text(result.destination) }
}

@AppPreviews
@Composable
private fun RouteTestPreview() {
    AppTheme {
        Surface {
            RouteTestScreen(
                RouteTestUiState(
                    connected = true,
                    results = listOf(
                        RouteProbe.Result("www.baidu.com", "110.242.68.4", "10.8.0.5", RouteProbe.Outcome.Vpn),
                        RouteProbe.Result("m.taobao.com", "155.102.4.43", "192.168.1.20", RouteProbe.Outcome.Direct),
                        RouteProbe.Result("down.example.cn", null, null, RouteProbe.Outcome.Unreachable),
                    ),
                ),
                object : RouteTestActions {
                    override fun back() = Unit
                    override fun setInput(text: String) = Unit
                    override fun testPresets() = Unit
                    override fun testInput() = Unit
                    override fun test(destination: String) = Unit
                    override fun addDirect(result: RouteProbe.Result) = Unit
                },
            )
        }
    }
}
