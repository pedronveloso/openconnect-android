package net.openconnect_vpn.android.ui.trackers

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.openconnect_vpn.android.data.trackers.TrackerListInfo
import net.openconnect_vpn.android.data.trackers.TrackerStore

@Composable
fun TrackersRoute(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember(context) { TrackerStore.get(context) }
    val settings by store.settings.collectAsStateWithLifecycle()
    val counts by store.counts.collectAsStateWithLifecycle()
    var labels by remember { mutableStateOf(emptyMap<String, String>()) }
    var list by remember { mutableStateOf<TrackerListInfo?>(null) }
    var update by remember { mutableStateOf<ListUpdate>(ListUpdate.Idle) }
    var privateDns by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val packages = counts.byApp.keys + counts.recent.map { it.packageName }
    LaunchedEffect(packages) {
        labels = withContext(Dispatchers.IO) { context.packageManager.labels(packages - "") }
    }
    LaunchedEffect(update) {
        list = withContext(Dispatchers.IO) { store.listInfo() }
    }
    // Private DNS is changed in the system's settings, so look again on return
    LifecycleResumeEffect(Unit) {
        privateDns = context.usesNamedPrivateDns()
        onPauseOrDispose {}
    }

    val actions = remember(store, scope, onBack) {
        object : TrackersActions {
            override fun back() = onBack()
            override fun setEnabled(on: Boolean) = store.setEnabled(on)
            override fun allow(domain: String) = store.allow(domain)
            override fun block(domain: String) = store.block(domain)
            override fun forget(domain: String) = store.forget(domain)
            override fun resetCounts() = store.resetCounts()

            override fun updateList() {
                if (update == ListUpdate.Running) return
                update = ListUpdate.Running
                scope.launch {
                    update = try {
                        withContext(Dispatchers.IO) { store.update() }
                        ListUpdate.Done
                    } catch (e: IOException) {
                        ListUpdate.Failed(e.localizedMessage ?: e.javaClass.simpleName)
                    }
                }
            }
        }
    }
    val state = trackersUiState(settings, counts, labels)
        .copy(privateDns = privateDns, list = list, update = update)
    TrackersScreen(state, actions, modifier)
}

private fun PackageManager.labels(names: Set<String>): Map<String, String> = names.associateWith { name ->
    try {
        getApplicationInfo(name, 0).loadLabel(this).toString().ifBlank { name }
    } catch (_: PackageManager.NameNotFoundException) {
        name
    }
}

/** A server named in Private DNS takes every lookup, past the tunnel's resolver. */
private fun Context.usesNamedPrivateDns(): Boolean {
    val connectivity = getSystemService(ConnectivityManager::class.java)
    return connectivity.getLinkProperties(connectivity.activeNetwork)?.privateDnsServerName != null
}
