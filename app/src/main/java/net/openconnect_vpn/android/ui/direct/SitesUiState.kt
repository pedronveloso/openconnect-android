package net.openconnect_vpn.android.ui.direct

import androidx.compose.runtime.Immutable
import net.openconnect_vpn.android.data.Cidr
import net.openconnect_vpn.android.data.DirectDomains
import net.openconnect_vpn.android.data.DirectSites
import net.openconnect_vpn.android.data.RouteProbe

/** One site of the list, as shown, and where it was found. */
@Immutable
data class SiteRow(
    val host: String,
    /** What the service is called, when the app knows. */
    val name: String?,
    /** The site is switched on. */
    val active: Boolean,
    /** What the last lookup found, or null if the site has no addresses yet. */
    val addresses: List<Cidr>?,
)

/** What the box under the list holds, and what each button would do with it. */
enum class InputKind {
    /** Nothing typed. */
    Empty,

    /** Not names, and not one address. */
    Invalid,

    /** Names, at least one of them not in the list yet. */
    New,

    /** Names, all of them in the list already. */
    Listed,

    /** One IP address: it can be tested, not listed. */
    Address,
}

/**
 * The sites of one profile, as stored, with what the screen needs around them. The lists are read
 * from the profile's settings, which every edit writes to at once, so there is nothing to apply.
 */
@Immutable
data class SitesUiState(
    val enabled: Boolean = false,
    /** The sites, in the order added. */
    val own: List<String> = emptyList(),
    /** The sites of the list that are switched off. */
    val off: Set<String> = emptySet(),
    /** What the last lookup found for each site. */
    val addresses: Map<String, List<Cidr>> = emptyMap(),
    /** When the addresses were looked up, or null if never. */
    val lookedUpAt: Long? = null,
    /** This profile is connected, so sites can be tried. */
    val connected: Boolean = false,
    /** This app is kept out of the VPN, so every test would say direct. */
    val appIsDirect: Boolean = false,
    /** Android 13 or newer can leave addresses out of a tunnel. */
    val supported: Boolean = true,
    /** The profile's routes make the lists pointless: the server sends its own. */
    val routesFollowServer: Boolean = false,
    val input: String = "",
    /** Sites tried from the box that are not in the list, newest first. */
    val tried: List<String> = emptyList(),
    /** The ranges the sites in use leave out of the tunnel. */
    val covered: List<Cidr> = emptyList(),
) {
    val canTest: Boolean get() = connected && !appIsDirect

    val rows: List<SiteRow>
        get() = own.map { SiteRow(it, DirectSites.nameOf(it), it !in off, addresses[it]) }

    /** How many addresses the sites in use have been found at. */
    val addressCount: Int get() = rows.filter { it.active }.sumOf { it.addresses?.size ?: 0 }

    /** The sites tried that are still not in the list. */
    val triedOutside: List<String> get() = tried.filter { it !in own }

    /** Whether the address is inside a range that goes direct. */
    fun covers(address: String): Boolean {
        val bytes = DirectDomains.literal(address) ?: return false
        return covered.any { DirectDomains.contains(it, bytes) }
    }

    private val words: List<String> get() = input.split(Regex("[\\s,;]+")).filter { it.isNotEmpty() }

    /** The names the box holds, in order, once each. */
    val typedHosts: List<String> get() = words.mapNotNull(DirectDomains::normalizeHost).distinct()

    /** The names to add: those typed that are not in the list yet. */
    val newHosts: List<String> get() = typedHosts.filter { it !in own }

    val inputKind: InputKind
        get() = when {
            words.isEmpty() -> InputKind.Empty
            words.size == 1 && DirectDomains.literal(words.first()) != null -> InputKind.Address
            words.any { DirectDomains.normalizeHost(it) == null } -> InputKind.Invalid
            newHosts.isEmpty() -> InputKind.Listed
            else -> InputKind.New
        }

    val canAdd: Boolean get() = inputKind == InputKind.New

    val inputInvalid: Boolean get() = inputKind == InputKind.Invalid

    /** What a test of the box would try, or null. */
    val testTarget: String? get() = words.singleOrNull()?.let(RouteProbe::destination)

    /** A pasted address, or several names, worth showing as what will be added. */
    val preview: String?
        get() = newHosts.takeIf { it.isNotEmpty() && inputKind == InputKind.New && it.joinToString(" ") != input.trim() }
            ?.joinToString(", ")
}
