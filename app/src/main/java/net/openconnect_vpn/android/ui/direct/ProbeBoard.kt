package net.openconnect_vpn.android.ui.direct

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import net.openconnect_vpn.android.data.RouteProbe

/** Where one site stands: not tried, being tried, or tried. */
@Immutable
sealed interface Probe {
    data object Idle : Probe

    data object Testing : Probe

    data class Done(val result: RouteProbe.Result) : Probe
}

/**
 * One observable cell per site. A row reads only its own cell, so when one site
 * finishes, that row is recomposed and no other. Use from the main thread.
 */
class ProbeBoard {
    private val cells = HashMap<String, MutableState<Probe>>()

    private fun cell(host: String) = cells.getOrPut(host) { mutableStateOf(Probe.Idle) }

    /** Hand this to the row; read its value there, not in the screen. */
    fun state(host: String): State<Probe> = cell(host)

    /** Marks the sites as being tried. A site already being tried stays so. */
    fun start(hosts: Collection<String>) = hosts.forEach { cell(it).value = Probe.Testing }

    fun finish(result: RouteProbe.Result) {
        cell(result.destination).value = Probe.Done(result)
    }

    fun isTesting(host: String): Boolean = cells[host]?.value == Probe.Testing

    val running: Int get() = cells.values.count { it.value == Probe.Testing }

    fun done(hosts: Collection<String>): List<RouteProbe.Result> =
        hosts.mapNotNull { (cells[it]?.value as? Probe.Done)?.result }
}

/** The sites tried from the box, newest first, each once. */
fun List<String>.withCustom(host: String): List<String> = listOf(host) + (this - host)
