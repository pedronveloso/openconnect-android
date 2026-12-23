package net.openconnect_vpn.android.ui.log

import android.app.Application
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

// the screen gets LogActions, not the view model, but the check follows it into them
@Suppress("ComposeViewModelForwarding")
@Composable
fun LogRoute(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    application: Application = LocalContext.current.applicationContext as Application,
    viewModel: LogViewModel = viewModel { LogViewModel(application) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    val actions = remember(viewModel, context, clipboard, scope, onClose) {
        val shareLog = context::share
        object : LogActions {
            override fun back() = onClose()
            override fun setFilter(filter: LogFilter) = viewModel.setFilter(filter)
            override fun setQuery(query: String) = viewModel.setQuery(query)
            override fun clear() = viewModel.clear()
            override fun copy(text: String) {
                scope.launch { clipboard.setClipEntry(ClipData.newPlainText("log", text).toClipEntry()) }
            }

            override fun share(text: String) = shareLog(text)
        }
    }
    LogScreen(state, actions, modifier)
}

private fun Context.share(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, null))
}
