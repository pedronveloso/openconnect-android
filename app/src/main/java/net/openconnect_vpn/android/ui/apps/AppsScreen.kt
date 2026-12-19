package net.openconnect_vpn.android.ui.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.data.AppInfo
import net.openconnect_vpn.android.ui.components.RouteBadge
import net.openconnect_vpn.android.ui.components.SectionCard
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

internal const val APP_LIST_TAG = "app-list"

/** The rows above the apps that have scrolled away before going back up is offered. */
private const val CONTROL_ROWS = 3

interface AppsActions {
    fun back()

    fun setMode(mode: SplitMode)

    fun toggle(packageName: String)

    fun setQuery(query: String)

    fun setShowSystem(show: Boolean)

    fun findChineseApps()

    fun findLocalNetworkApps()

    fun import()

    fun export()

    fun clearSelection()

    fun toggleReview(packageName: String)

    fun confirmReview(replace: Boolean)

    fun dismissReview()

    fun apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(
    state: AppsUiState,
    actions: AppsActions,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // the mode, the search box and the filter are the first rows
    val controlRows = CONTROL_ROWS + listOf(state.offerChineseApps, state.offerLocalNetworkApps).count { it }
    val scrolledPastControls by remember(list, controlRows) {
        derivedStateOf { list.firstVisibleItemIndex >= controlRows }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.split_tunnel_button)) },
                navigationIcon = {
                    IconButton(onClick = actions::back) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
                actions = { AppsMenu(state, actions) },
            )
        },
        bottomBar = {
            if (state.live) ApplyBar(enabled = state.canApply, onApply = actions::apply)
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (scrolledPastControls) {
                SmallFloatingActionButton(onClick = { scope.launch { list.animateScrollToItem(0) } }) {
                    Icon(painterResource(R.drawable.ic_arrow_upward), stringResource(R.string.apps_back_to_top))
                }
            }
        },
    ) { padding ->
        AppsList(state, actions, list, padding)
    }

    state.review?.let { review ->
        ModalBottomSheet(
            onDismissRequest = actions::dismissReview,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            ReviewContent(
                review = review,
                onToggle = actions::toggleReview,
                onConfirm = actions::confirmReview,
                onDismiss = actions::dismissReview,
            )
        }
    }
}

@Composable
private fun AppsList(state: AppsUiState, actions: AppsActions, list: LazyListState, padding: PaddingValues) {
    val selected = state.selectedRows
    val others = state.otherRows
    val direction = LocalLayoutDirection.current
    LazyColumn(
        state = list,
        // room below the last row, so that the back to top button never covers its box
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction),
            top = padding.calculateTopPadding(),
            end = padding.calculateEndPadding(direction),
            bottom = padding.calculateBottomPadding() + 72.dp,
        ),
        modifier = Modifier
            .fillMaxSize()
            .testTag(APP_LIST_TAG),
    ) {
        item(key = "mode") { ModeCard(state.mode, actions::setMode) }
        // ticking them would send them through the VPN in "only selected" mode
        if (state.offerChineseApps) {
            item(key = "chinese") {
                AppSuggestionButton(
                    label = stringResource(R.string.apps_add_chinese),
                    onClick = actions::findChineseApps,
                    decoration = "🇨🇳",
                )
            }
        }
        if (state.offerLocalNetworkApps) {
            item(key = "local-network") {
                AppSuggestionButton(stringResource(R.string.apps_add_local_network), actions::findLocalNetworkApps)
            }
        }
        item(key = "search") {
            SearchBox(state.query, actions::setQuery)
        }
        item(key = "chips") { SystemChip(state.showSystem, actions::setShowSystem) }
        if (state.loading) {
            item(key = "loading") {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(Modifier.padding(32.dp))
                }
            }
        } else {
            if (selected.isNotEmpty()) {
                item(key = "selected-header") {
                    Header(stringResource(R.string.apps_selected_header, state.selected.size))
                }
                appRows(selected, state, actions)
                if (others.isNotEmpty()) {
                    item(key = "other-header") { Header(stringResource(R.string.apps_other_header)) }
                }
            }
            appRows(others, state, actions)
            if (selected.isEmpty() && others.isEmpty()) {
                item(key = "none") {
                    Text(stringResource(R.string.apps_no_match), Modifier.padding(24.dp))
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.appRows(
    apps: List<AppInfo>,
    state: AppsUiState,
    actions: AppsActions,
) {
    items(apps, key = { it.packageName }) { app ->
        val checked = app.packageName in state.selected
        AppRow(
            app = app,
            checked = checked,
            onToggle = { actions.toggle(app.packageName) },
            tag = if (checked) {
                { RouteBadge(direct = state.mode == SplitMode.Exclude) }
            } else {
                null
            },
        )
    }
}

@Composable
private fun ModeCard(mode: SplitMode, onMode: (SplitMode) -> Unit, modifier: Modifier = Modifier) {
    SectionCard(modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.selectableGroup()) {
            SplitMode.entries.forEach { option ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(selected = option == mode, role = Role.RadioButton) { onMode(option) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = option == mode, onClick = null)
                    Column {
                        val (title, explanation) = when (option) {
                            SplitMode.All -> R.string.apps_mode_all to R.string.apps_mode_all_text
                            SplitMode.Exclude -> R.string.apps_mode_exclude to R.string.apps_mode_exclude_text
                            SplitMode.Include -> R.string.apps_mode_include to R.string.apps_mode_include_text
                        }
                        Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(explanation),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchBox(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    // held here so that the cursor does not wait for the state to come back
    var text by rememberSaveable { mutableStateOf(query) }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            onQuery(it)
        },
        placeholder = { Text(stringResource(R.string.per_app_search_hint)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = if (text.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = {
                    text = ""
                    onQuery("")
                }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear))
                }
            }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    )
}

@Composable
private fun AppSuggestionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    decoration: String? = null,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
    ) {
        if (decoration != null) {
            Text(decoration, Modifier.clearAndSetSemantics {})
            Spacer(Modifier.width(8.dp))
        }
        Text(label)
    }
}

@Composable
private fun SystemChip(selected: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    FilterChip(
        selected = selected,
        onClick = { onChange(!selected) },
        label = { Text(stringResource(R.string.apps_system_chip)) },
        modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun Header(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

@Composable
private fun AppsMenu(state: AppsUiState, actions: AppsActions, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            @Composable
            fun entry(text: Int, icon: Int, enabled: Boolean, onClick: () -> Unit) {
                DropdownMenuItem(
                    text = { Text(stringResource(text)) },
                    leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
                    enabled = enabled,
                    onClick = {
                        open = false
                        onClick()
                    },
                )
            }
            entry(R.string.apps_import, R.drawable.ic_file_download, !state.loading, actions::import)
            entry(R.string.apps_export, R.drawable.ic_file_upload, state.selected.isNotEmpty(), actions::export)
            entry(R.string.apps_clear, R.drawable.ic_delete_sweep, state.selected.isNotEmpty(), actions::clearSelection)
        }
    }
}

@Composable
internal fun ApplyBar(enabled: Boolean, onApply: () -> Unit, modifier: Modifier = Modifier) {
    Surface(tonalElevation = 3.dp, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier
                .navigationBarsPadding()
                .padding(16.dp),
        ) {
            Button(onClick = onApply, enabled = enabled, modifier = Modifier.weight(1f)) {
                Icon(painterResource(R.drawable.ic_check_circle), contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.per_app_apply))
            }
        }
    }
}

private object NoActions : AppsActions {
    override fun back() = Unit
    override fun setMode(mode: SplitMode) = Unit
    override fun toggle(packageName: String) = Unit
    override fun setQuery(query: String) = Unit
    override fun setShowSystem(show: Boolean) = Unit
    override fun findChineseApps() = Unit
    override fun findLocalNetworkApps() = Unit
    override fun import() = Unit
    override fun export() = Unit
    override fun clearSelection() = Unit
    override fun toggleReview(packageName: String) = Unit
    override fun confirmReview(replace: Boolean) = Unit
    override fun dismissReview() = Unit
    override fun apply() = Unit
}

@AppPreviews
@Composable
private fun AppsScreenPreview() {
    AppTheme {
        AppsScreen(
            AppsUiState(
                loading = false,
                apps = listOf(
                    AppInfo("org.localsend.localsend_app", "LocalSend"),
                    AppInfo("com.example.mail", "Mail"),
                    AppInfo("com.tencent.mm", "WeChat"),
                ),
                mode = SplitMode.Exclude,
                stored = setOf("com.tencent.mm"),
                pinned = setOf("com.tencent.mm"),
                live = true,
            ),
            NoActions,
        )
    }
}
