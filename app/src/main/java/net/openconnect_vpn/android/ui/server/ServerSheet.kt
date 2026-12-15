package net.openconnect_vpn.android.ui.server

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.data.BuiltInProvider
import net.openconnect_vpn.android.data.ProfileServer
import net.openconnect_vpn.android.data.Server
import net.openconnect_vpn.android.data.ServerList
import net.openconnect_vpn.android.data.ServerListLoader
import net.openconnect_vpn.android.data.ServerListSource
import net.openconnect_vpn.android.data.ServerLocation
import net.openconnect_vpn.android.data.vpnAddress
import net.openconnect_vpn.android.ui.components.NavigationRow

private enum class Page { Main, Providers, Import, Address, List, Location }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ServerSheet(
    onChoose: (ProfileServer) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    current: ProfileServer? = null,
    connected: Boolean = false,
    onRefresh: (ProfileServer) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by rememberSaveable { mutableStateOf(Page.Main) }
    var draft by remember { mutableStateOf<ServerList?>(null) }
    var savedList by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var url by rememberSaveable { mutableStateOf("") }

    // Preview data lives in memory until a server is chosen.
    val list = if (savedList) current?.list else draft
    val shownPage = if (page == Page.List && list == null) Page.Main else page
    fun open(next: Page) {
        error = null
        page = next
    }

    fun load(
        failure: Int = R.string.server_list_load_failed,
        read: () -> ServerList,
        loaded: (ServerList) -> Unit = {
            draft = it
            savedList = false
            open(Page.List)
        },
    ) {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            try {
                loaded(withContext(Dispatchers.IO) { read() })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = failure
            } finally {
                loading = false
            }
        }
    }

    var reimporting by rememberSaveable { mutableStateOf(false) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (reimporting && current != null) {
                load(
                    failure = R.string.server_list_refresh_failed,
                    read = { ServerListLoader.file(context, uri) },
                    loaded = { onRefresh(current.refresh(it)) },
                )
            } else {
                load(read = { ServerListLoader.file(context, uri) })
            }
        }
        reimporting = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = modifier,
    ) {
        Column(
            Modifier.imePadding().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (shownPage != Page.Main) {
                TextButton(onClick = { open(Page.Main) }, enabled = !loading) {
                    Text(stringResource(R.string.back))
                }
            }
            val title = when (shownPage) {
                Page.Main -> if (current == null) R.string.add_profile else R.string.server_label
                Page.Providers -> R.string.built_in_providers
                Page.Import -> R.string.import_server_list
                Page.Address -> R.string.enter_server_address
                Page.List -> R.string.choose_server
                Page.Location -> R.string.edit_server_location
            }
            Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            if (connected) Text(stringResource(R.string.server_next_connection))
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }

            when (shownPage) {
                Page.Main -> {
                    current?.let { selection ->
                        Text(selection.selected.summary(selection.location(selection.selected)))
                        if (selection.missing) Text(stringResource(R.string.selected_server_missing))
                        if (selection.list != null) {
                            NavigationRow(stringResource(R.string.choose_saved_server), onClick = {
                                savedList = true
                                open(Page.List)
                            })
                        }
                        NavigationRow(stringResource(R.string.edit_server_location), onClick = { open(Page.Location) })
                    }
                    NavigationRow(stringResource(R.string.built_in_providers), onClick = { open(Page.Providers) })
                    NavigationRow(stringResource(R.string.import_server_list), onClick = { open(Page.Import) })
                    NavigationRow(stringResource(R.string.enter_server_address), onClick = { open(Page.Address) })
                }
                Page.Providers -> if (!loading) {
                    BuiltInProvider.entries.forEach { provider ->
                        NavigationRow(
                            title = stringResource(provider.title),
                            supportingText = stringResource(provider.route),
                            onClick = { load(read = { ServerListLoader.bundled(context, provider) }) },
                        )
                    }
                }
                Page.Import -> {
                    Button(
                        onClick = {
                            reimporting = false
                            filePicker.launch(arrayOf("*/*"))
                        },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.choose_xml_file))
                    }
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text(stringResource(R.string.server_list_https_url)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        enabled = !loading,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val source = ServerListSource(ServerListSource.HTTPS, url.trim())
                            load(read = { ServerListLoader.refresh(source) })
                        },
                        enabled = !loading && url.trim().startsWith("https://", ignoreCase = true),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.preview_servers))
                    }
                }
                Page.Address -> ManualAddress(current, onChoose)
                Page.Location -> if (current != null) LocationEditor(current, onChoose)
                Page.List -> if (list != null) {
                    val provider = if (list.source.kind == ServerListSource.BUILT_IN) {
                        BuiltInProvider.valueOf(list.source.reference)
                    } else null
                    provider?.let {
                        Text(stringResource(it.title))
                        Text(stringResource(it.route), style = MaterialTheme.typography.bodySmall)
                    }
                    if (savedList && current?.missing == true) Text(stringResource(R.string.selected_server_missing))
                    if (list.source.canRefresh) {
                        TextButton(enabled = !loading, onClick = {
                            load(
                                failure = R.string.server_list_refresh_failed,
                                read = { ServerListLoader.refresh(list.source) },
                                loaded = {
                                    if (savedList && current != null) onRefresh(current.refresh(it)) else draft = it
                                },
                            )
                        }) {
                            Text(stringResource(R.string.refresh_server_list))
                        }
                    } else if (savedList) {
                        TextButton(enabled = !loading, onClick = {
                            reimporting = true
                            filePicker.launch(arrayOf("*/*"))
                        }) {
                            Text(stringResource(R.string.reimport_server_list))
                        }
                    }
                    if (!loading) list.servers.forEach { server ->
                        NavigationRow(
                            title = server.name,
                            supportingText = server.details(current?.location(server) ?: server.location),
                            onClick = {
                                onChoose(ProfileServer(server, list, overrides = current?.overrides.orEmpty()))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualAddress(current: ProfileServer?, onChoose: (ProfileServer) -> Unit) {
    var input by rememberSaveable { mutableStateOf(current?.selected?.address.orEmpty()) }
    val address = runCatching { vpnAddress(input) }.getOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text(stringResource(R.string.server_address)) },
            placeholder = { Text("vpn.example.com") },
            supportingText = {
                Text(stringResource(if (input.isNotBlank() && address == null) {
                    R.string.invalid_server_address
                } else {
                    R.string.add_profile_hint
                }))
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                if (address != null) {
                    val server = Server(address)
                    onChoose(ProfileServer(server, current?.list, current?.overrides.orEmpty(), fromList = false))
                }
            },
            enabled = address != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (current == null) R.string.add else R.string.save))
        }
    }
}

@Composable
private fun LocationEditor(current: ProfileServer, onChoose: (ProfileServer) -> Unit) {
    val server = current.selected
    val override = current.overrides[server.identity]
    var region by rememberSaveable { mutableStateOf(override?.region.orEmpty()) }
    var city by rememberSaveable { mutableStateOf(override?.city.orEmpty()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = region,
            onValueChange = { region = it },
            label = { Text(stringResource(R.string.server_region)) },
            placeholder = { Text(server.location.region) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = city,
            onValueChange = { city = it },
            label = { Text(stringResource(R.string.server_city)) },
            placeholder = { Text(server.location.city) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                val location = ServerLocation(region.trim(), city.trim())
                val overrides = if (location.label.isEmpty()) current.overrides - server.identity
                    else current.overrides + (server.identity to location)
                onChoose(current.copy(overrides = overrides))
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.save))
        }
    }
}

@Composable
@ReadOnlyComposable
internal fun Server.summary(location: ServerLocation): String =
    if (name == address) details(location) else name + "\n" + details(location)

@Composable
@ReadOnlyComposable
private fun Server.details(location: ServerLocation): String =
    address + "\n" + location.label.ifBlank { stringResource(R.string.location_not_provided) }

private val BuiltInProvider.title: Int get() = when (this) {
    BuiltInProvider.CYBERFLY -> R.string.cyberfly
    BuiltInProvider.CYBERFLY_DIRECT -> R.string.cyberfly_direct
}

/** How a provider's servers are reached, to tell the lists apart when choosing. */
private val BuiltInProvider.route: Int get() = when (this) {
    BuiltInProvider.CYBERFLY -> R.string.cyberfly_route
    BuiltInProvider.CYBERFLY_DIRECT -> R.string.cyberfly_direct_route
}
