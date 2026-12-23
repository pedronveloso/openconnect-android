package net.openconnect_vpn.android.ui.traffic

import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import net.openconnect_vpn.android.data.VpnRepository

@Composable
fun TrafficRoute(repository: VpnRepository, onBack: () -> Unit) {
    val packages = LocalContext.current.packageManager
    val states = remember(repository, packages) {
        val labelsByUid = mutableMapOf<Int, ImmutableList<String>>()
        repository.tunnelTraffic.map { snapshot ->
            if (snapshot == null) labelsByUid.clear()
            val missing = snapshot?.byApp?.apps?.keys.orEmpty() - labelsByUid.keys
            if (missing.isNotEmpty()) {
                labelsByUid.putAll(withContext(Dispatchers.IO) { missing.associateWith(packages::trafficAppLabels) })
            }
            trafficUiState(snapshot, labelsByUid)
        }
    }
    // The repository reads the activity's service binding on Main. Keep slow
    // package lookups on IO in a separate stage.
    val state by states.collectAsStateWithLifecycle(TrafficUiState.Disconnected)
    TrafficScreen(state, onBack)
}

private fun PackageManager.trafficAppLabels(uid: Int): ImmutableList<String> =
    getPackagesForUid(uid).orEmpty().sorted().map { name ->
        try {
            getApplicationInfo(name, 0).loadLabel(this).toString().ifBlank { name }
        } catch (_: PackageManager.NameNotFoundException) {
            name
        }
    }.toImmutableList()
