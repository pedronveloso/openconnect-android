package net.openconnect_vpn.android.ui.direct

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.data.RouteProbe

/** Direct websites: the switch and the way into the sites. */
// the screen gets SitesActions, not the view model, but the check follows it into them
@Suppress("ComposeViewModelForwarding")
@Composable
fun DirectRoute(
    uuid: String,
    onClose: () -> Unit,
    onOpenSites: () -> Unit,
    modifier: Modifier = Modifier,
    application: Application = LocalContext.current.applicationContext as Application,
    viewModel: SitesViewModel = viewModel(key = "sites-$uuid") { SitesViewModel(application, uuid) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions = remember(viewModel, onClose, onOpenSites) {
        object : SitesActions by NoActions {
            override fun back() = onClose()
            override fun openSites() = onOpenSites()
            override fun setEnabled(on: Boolean) = viewModel.setEnabled(on)
        }
    }
    DirectScreen(state, actions, modifier)
}

// the screen gets SitesActions, not the view model, but the check follows it into them
@Suppress("ComposeViewModelForwarding")
@Composable
fun SitesRoute(
    uuid: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    application: Application = LocalContext.current.applicationContext as Application,
    viewModel: SitesViewModel = viewModel(key = "sites-$uuid") { SitesViewModel(application, uuid) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val snackbar = remember { SnackbarHostState() }
    val turnOn = stringResource(R.string.route_test_turn_on)
    LaunchedEffect(message) {
        message?.let { notice ->
            viewModel.messageShown()
            val answer = snackbar.showSnackbar(notice.text, actionLabel = turnOn.takeIf { notice.turnOn })
            if (answer == SnackbarResult.ActionPerformed) viewModel.turnOn()
        }
    }

    val actions = remember(viewModel, onClose) {
        object : SitesActions {
            override fun back() = onClose()
            override fun openSites() = Unit
            override fun setEnabled(on: Boolean) = viewModel.setEnabled(on)
            override fun setSite(host: String, on: Boolean) = viewModel.setSite(host, on)
            override fun setInput(text: String) = viewModel.setInput(text)
            override fun add() = viewModel.add()
            override fun addToList(host: String) = viewModel.addToList(host)
            override fun remove(host: String) = viewModel.remove(host)
            override fun testAll() = viewModel.testAll()
            override fun testInput() = viewModel.testInput()
            override fun test(host: String) = viewModel.test(listOf(host))
            override fun addDirect(result: RouteProbe.Result) = viewModel.addDirect(result)
            override fun addDirect(results: List<RouteProbe.Result>) = viewModel.addDirect(results)
        }
    }
    SitesScreen(state, viewModel.board, actions, modifier, snackbar)
}
