package net.openconnect_vpn.android.ui.direct

import androidx.compose.runtime.Immutable
import net.openconnect_vpn.android.data.DirectDomains

/** The direct websites of one profile, as edited. */
@Immutable
data class DirectUiState(
    val enabled: Boolean = false,
    val bundled: Boolean = true,
    val china: Boolean = false,
    /** The profile's own sites, in the order added. */
    val own: List<String> = emptyList(),
    val bundledHosts: List<String> = emptyList(),
    /** There is a connection, so changes wait for the Apply button. */
    val live: Boolean = false,
    /** When the China ranges were last downloaded, or null for the ones in the app. */
    val chinaUpdatedAt: Long? = null,
    val refreshing: Boolean = false,
    val input: String = "",
    /** Android 13 or newer can leave addresses out of a tunnel. */
    val supported: Boolean = true,
    /** The profile's routes make the lists pointless: the server sends its own. */
    val routesFollowServer: Boolean = false,
    val original: Saved = Saved(),
) {
    /** What is stored for the profile. */
    @Immutable
    data class Saved(
        val enabled: Boolean = false,
        val bundled: Boolean = true,
        val china: Boolean = false,
        val own: List<String> = emptyList(),
    )

    val saved: Saved get() = Saved(enabled, bundled, china, own)

    val canApply: Boolean get() = saved != original

    /** What the input holds as a hostname, or null. */
    val parsedInput: String? get() = DirectDomains.normalizeHost(input)

    val inputInvalid: Boolean get() = input.isNotBlank() && parsedInput == null

    val canAdd: Boolean get() = parsedInput.let { it != null && it !in own }

    fun withInput(text: String) = copy(input = text)

    fun add(): DirectUiState {
        val host = parsedInput ?: return this
        return if (host in own) copy(input = "") else copy(own = own + host, input = "")
    }

    fun remove(host: String) = copy(own = own - host)
}
