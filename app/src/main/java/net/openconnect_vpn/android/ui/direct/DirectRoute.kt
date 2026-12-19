package net.openconnect_vpn.android.ui.direct

import android.app.Application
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
// the screen gets DirectActions, not the view model, but the check follows it into them
@Suppress("ComposeViewModelForwarding")
@Composable
fun DirectRoute(
    uuid: String,
    live: Boolean,
    onClose: () -> Unit,
    onOpenTest: () -> Unit,
    modifier: Modifier = Modifier,
    application: Application = LocalContext.current.applicationContext as Application,
    viewModel: DirectViewModel = viewModel(key = "direct-$uuid-$live") { DirectViewModel(application, uuid, live) },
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

    val actions = remember(viewModel, onClose, onOpenTest) {
        object : DirectActions {
            override fun back() = onClose()
            override fun setEnabled(on: Boolean) = viewModel.setEnabled(on)
            override fun setBundled(on: Boolean) = viewModel.setBundled(on)
            override fun setChina(on: Boolean) = viewModel.setChina(on)
            override fun setInput(text: String) = viewModel.setInput(text)
            override fun add() = viewModel.add()
            override fun remove(host: String) = viewModel.remove(host)
            override fun refreshChina() = viewModel.refreshChina()
            override fun openTest() = onOpenTest()
            override fun apply() {
                viewModel.apply()
                onClose()
            }
        }
    }
    DirectScreen(state, actions, modifier, snackbar)
}
