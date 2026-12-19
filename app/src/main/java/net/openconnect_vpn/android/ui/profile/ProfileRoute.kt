package net.openconnect_vpn.android.ui.profile

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import net.openconnect_vpn.android.ui.server.ServerSheet

// the screen gets ProfileActions, not the view model, but the check follows it into them
@Suppress("ComposeViewModelForwarding")
@Composable
fun ProfileRoute(
    uuid: String,
    onClose: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenDirect: () -> Unit,
    modifier: Modifier = Modifier,
    connected: Boolean = false,
    application: Application = LocalContext.current.applicationContext as Application,
    viewModel: ProfileViewModel = viewModel(key = "profile-$uuid") { ProfileViewModel(application, uuid) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        if (!viewModel.exists) onClose() else viewModel.refresh()
    }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    // which setting the file being picked is for
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val key = picking
        picking = null
        if (uri != null && key != null) viewModel.importFile(key, uri)
    }

    var editingServer by rememberSaveable { mutableStateOf(false) }
    val actions = remember(viewModel, picker, onClose, onOpenApps, onOpenDirect) {
        object : ProfileActions {
            override fun back() = onClose()
            override fun setText(key: String, value: String) = viewModel.setText(key, value)
            override fun setSwitch(key: String, on: Boolean) = viewModel.setSwitch(key, on)
            override fun importFile(key: String) {
                picking = key
                picker.launch(arrayOf("*/*"))
            }

            override fun removeFile(key: String) = viewModel.removeFile(key)
            override fun openApps() = onOpenApps()
            override fun openDirect() = onOpenDirect()
            override fun editServer() { editingServer = true }
            override fun forgetSaved() = viewModel.forgetSaved()
            override fun delete() {
                viewModel.delete()
                onClose()
            }
        }
    }
    ProfileScreen(state.copy(connected = connected), actions, modifier, snackbar)
    if (editingServer) {
        ServerSheet(
            onChoose = {
                viewModel.setServer(it)
                editingServer = false
            },
            onDismiss = { editingServer = false },
            current = state.server,
            connected = connected,
            onRefresh = viewModel::setServer,
        )
    }
}
