package net.openconnect_vpn.android.ui.apps

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/** [live]: there is a connection, so changes wait for the Apply button. */
// the screen gets AppsActions, not the view model, but the check follows it into them
@Suppress("ComposeViewModelForwarding")
@Composable
fun AppsRoute(
    uuid: String,
    live: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    application: Application = LocalContext.current.applicationContext as Application,
    viewModel: AppsViewModel = viewModel(key = "apps-$uuid-$live") { AppsViewModel(application, uuid, live) },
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

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::import)
    }
    val exporter =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            uri?.let(viewModel::export)
        }

    val actions = remember(viewModel, importer, exporter, onClose) {
        object : AppsActions {
            override fun back() = onClose()
            override fun setMode(mode: SplitMode) = viewModel.setMode(mode)
            override fun toggle(packageName: String) = viewModel.toggle(packageName)
            override fun setQuery(query: String) = viewModel.setQuery(query)
            override fun setShowSystem(show: Boolean) = viewModel.setShowSystem(show)
            override fun findChineseApps() = viewModel.findChineseApps()
            override fun findLocalNetworkApps() = viewModel.findLocalNetworkApps()
            override fun import() = importer.launch(arrayOf("text/*", "application/octet-stream"))
            override fun export() = exporter.launch("split-tunnel-apps.txt")
            override fun clearSelection() = viewModel.clearSelection()
            override fun toggleReview(packageName: String) = viewModel.toggleReview(packageName)
            override fun confirmReview(replace: Boolean) = viewModel.confirmReview(replace)
            override fun dismissReview() = viewModel.dismissReview()
            override fun apply() {
                viewModel.apply()
                onClose()
            }
        }
    }
    AppsScreen(state, actions, modifier, snackbar)
}
