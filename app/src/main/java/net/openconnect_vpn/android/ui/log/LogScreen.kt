package net.openconnect_vpn.android.ui.log

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.core.VPNLog
import net.openconnect_vpn.android.data.LogLine
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

interface LogActions {
    fun back()

    fun setFilter(filter: LogFilter)

    fun setQuery(query: String)

    fun clear()

    fun copy(text: String)

    fun share(text: String)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogScreen(state: LogUiState, actions: LogActions, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    val lines = remember(state.lines) { state.lines.toPersistentList() }
    val shown = remember(state.lines, state.filter, state.query) { state.shown.toPersistentList() }
    var follow by rememberSaveable { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    // scrolling away from the end stops following, and coming back resumes it
    val followScrolls = remember(list) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) follow = !list.canScrollForward
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                follow = !list.canScrollForward
                return Velocity.Zero
            }
        }
    }
    LaunchedEffect(shown.lastOrNull()?.id, follow) {
        if (follow && shown.isNotEmpty()) list.scrollToItem(shown.lastIndex)
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.log)) },
                navigationIcon = {
                    IconButton(onClick = actions::back) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
                actions = { LogMenu(lines, actions) },
            )
        },
        floatingActionButton = {
            if (!follow && shown.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = {
                        follow = true
                        scope.launch { list.scrollToItem(shown.lastIndex) }
                    },
                    icon = { Icon(painterResource(R.drawable.ic_vertical_align_bottom), contentDescription = null) },
                    text = { Text(stringResource(R.string.log_jump)) },
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            Filters(state, actions)
            if (shown.isEmpty()) {
                Text(
                    stringResource(if (state.lines.isEmpty()) R.string.log_empty else R.string.log_no_match),
                    Modifier.padding(24.dp),
                )
            } else {
                Lines(shown, state.timeFormat, list, actions::copy, Modifier.nestedScroll(followScrolls))
            }
        }
    }
}

@Composable
private fun Filters(state: LogUiState, actions: LogActions, modifier: Modifier = Modifier) {
    var query by rememberSaveable { mutableStateOf(state.query) }
    Column(modifier.padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                actions.setQuery(it)
            },
            placeholder = { Text(stringResource(R.string.log_search)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LogFilter.entries.forEach { filter ->
                val label = when (filter) {
                    LogFilter.All -> R.string.log_all
                    LogFilter.Errors -> R.string.log_errors
                    LogFilter.HideInternal -> R.string.log_hide_internal
                }
                FilterChip(
                    selected = state.filter == filter,
                    onClick = { actions.setFilter(filter) },
                    label = { Text(stringResource(label)) },
                )
            }
        }
    }
}

@Composable
private fun Lines(
    lines: ImmutableList<LogLine>,
    timeFormat: LogTime,
    list: LazyListState,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(state = list, modifier = modifier.fillMaxSize()) {
        items(lines, key = { it.id }) { line ->
            Line(line, timeFormat, onLongClick = { onCopy(listOf(line).asText()) })
        }
    }
}

@Composable
private fun Line(line: LogLine, timeFormat: LogTime, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val small = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
    val text = buildAnnotatedString {
        line.source?.let {
            withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.Bold)) { append("${it.tag} ") }
        }
        append(line.message)
    }
    val time = remember(line.time, timeFormat) { timeFormat.format(line.time) }
    Row(
        modifier
            .fillMaxWidth()
            .background(if (line.error) colors.errorContainer else colors.surface)
            .combinedClickable(
                onLongClickLabel = stringResource(R.string.log_copy_line),
                onLongClick = onLongClick,
                onClick = {},
            )
            .padding(horizontal = 12.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // a full date is too wide to sit beside the message
        if (time != null && timeFormat == LogTime.Short) {
            Text(time, style = small, color = colors.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            if (time != null && timeFormat == LogTime.Long) {
                Text(time, style = small, color = colors.onSurfaceVariant)
            }
            Text(text, style = small, color = if (line.error) colors.onErrorContainer else colors.onSurface)
        }
        if (line.error) {
            Icon(
                painterResource(R.drawable.ic_error),
                stringResource(R.string.log_error),
                Modifier.size(16.dp),
                tint = colors.error,
            )
        }
    }
}

@Composable
private fun LogMenu(lines: ImmutableList<LogLine>, actions: LogActions, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            @Composable
            fun entry(text: Int, icon: Int, onClick: () -> Unit) {
                DropdownMenuItem(
                    text = { Text(stringResource(text)) },
                    leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
                    enabled = lines.isNotEmpty(),
                    onClick = {
                        open = false
                        onClick()
                    },
                )
            }
            entry(R.string.log_copy_all, R.drawable.ic_content_copy) { actions.copy(lines.asText()) }
            entry(R.string.log_share, R.drawable.ic_share) { actions.share(lines.asText()) }
            entry(R.string.clear_log, R.drawable.ic_delete_sweep, actions::clear)
        }
    }
}

private object NoLogActions : LogActions {
    override fun back() = Unit
    override fun setFilter(filter: LogFilter) = Unit
    override fun setQuery(query: String) = Unit
    override fun clear() = Unit
    override fun copy(text: String) = Unit
    override fun share(text: String) = Unit
}

@AppPreviews
@Composable
private fun LogScreenPreview() {
    AppTheme {
        LogScreen(
            LogUiState(
                lines = listOf(
                    LogLine.of(1, 0, VPNLog.LEVEL_INFO, "LIB: POST https://vpn.example.com/"),
                    LogLine.of(2, 0, VPNLog.LEVEL_INFO, "AUTH: message 'Please enter your password.'"),
                    LogLine.of(3, 0, VPNLog.LEVEL_ERR, "Error obtaining cookie"),
                ),
            ),
            NoLogActions,
        )
    }
}
