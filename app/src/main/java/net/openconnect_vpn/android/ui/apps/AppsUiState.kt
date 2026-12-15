package net.openconnect_vpn.android.ui.apps

import androidx.compose.runtime.Immutable
import net.openconnect_vpn.android.data.AppInfo
import net.openconnect_vpn.android.data.ChineseApps
import net.openconnect_vpn.android.data.LocalNetworkApps

enum class SplitMode(val pref: String) {
    /** The list is kept but not in effect. */
    All("all"),

    /** The listed apps go around the VPN. */
    Exclude("exclude"),

    /** Only the listed apps use the VPN. */
    Include("include"),
    ;

    companion object {
        fun of(pref: String?): SplitMode = entries.firstOrNull { it.pref == pref } ?: All
    }
}

/** A choice the user checks before it changes anything. */
@Immutable
data class Review(
    val source: Source,
    val apps: List<AppInfo>,
    val ticked: Set<String>,
    /** Listed in an imported file but not installed. */
    val notInstalled: Int = 0,
) {
    enum class Source { ChineseApps, LocalNetworkApps, Import }
}

@Immutable
data class AppsUiState(
    val loading: Boolean = true,
    val apps: List<AppInfo> = emptyList(),
    val mode: SplitMode = SplitMode.All,
    /** The saved list, which "all" mode keeps for when another mode is chosen. */
    val stored: Set<String> = emptySet(),
    /** Listed at the top. Changes on bulk edits only, so ticking does not move rows. */
    val pinned: Set<String> = emptySet(),
    val query: String = "",
    val showSystem: Boolean = false,
    /** Connected: nothing is saved until it is applied. */
    val live: Boolean = false,
    val originalMode: SplitMode = SplitMode.All,
    val original: Set<String> = emptySet(),
    val review: Review? = null,
) {
    /** Whether there is anything on this phone for "Add Chinese apps" to find. */
    val hasChineseApps: Boolean get() = apps.any { ChineseApps.kindOf(it.packageName) != null }

    val offerChineseApps: Boolean get() = mode != SplitMode.Include && hasChineseApps

    val offerLocalNetworkApps: Boolean get() = localNetworkCandidates.isNotEmpty()

    val localNetworkCandidates: List<AppInfo>
        get() {
            if (mode == SplitMode.Include) return emptyList()
            val excluded = selected
            return apps.filter { it.packageName !in excluded && LocalNetworkApps.contains(it.packageName) }
        }

    /** What is ticked. */
    val selected: Set<String> get() = if (mode == SplitMode.All) emptySet() else stored

    val selectedRows: List<AppInfo> get() = apps.filter { it.packageName in pinned && it.matches() }

    val otherRows: List<AppInfo>
        get() = apps.filter {
            it.packageName !in pinned && (showSystem || !it.system || it.packageName in selected) && it.matches()
        }

    val canApply: Boolean
        get() {
            val changed = mode != originalMode || (mode != SplitMode.All && stored != original)
            // an empty "only selected" list would send everything through the VPN
            val valid = mode != SplitMode.Include || apps.any { it.packageName in stored }
            return live && changed && valid
        }

    private fun AppInfo.matches(): Boolean {
        val wanted = query.trim()
        return label.contains(wanted, ignoreCase = true) || packageName.contains(wanted, ignoreCase = true)
    }
}

fun AppsUiState.withMode(mode: SplitMode): AppsUiState =
    copy(mode = mode, pinned = if (mode == SplitMode.All) emptySet() else stored)

/** Ticking an app while everything uses the VPN means it should go direct. */
fun AppsUiState.toggle(packageName: String): AppsUiState = if (mode == SplitMode.All) {
    copy(mode = SplitMode.Exclude, stored = setOf(packageName))
} else if (packageName in stored) {
    copy(stored = stored - packageName)
} else {
    copy(stored = stored + packageName)
}

fun AppsUiState.replaceSelection(packages: Set<String>): AppsUiState = copy(
    mode = if (mode == SplitMode.All) SplitMode.Exclude else mode,
    stored = packages,
    pinned = packages,
)

fun AppsUiState.addToSelection(packages: Set<String>): AppsUiState = replaceSelection(selected + packages)

fun AppsUiState.clearSelection(): AppsUiState =
    if (mode == SplitMode.All) this else copy(stored = emptySet(), pinned = emptySet())

/** The Chinese apps not ticked yet, with the domestic ones the user installed ticked. */
fun AppsUiState.reviewChineseApps(): Review {
    val found = apps.filter { it.packageName !in selected && ChineseApps.kindOf(it.packageName) != null }
    return Review(
        source = Review.Source.ChineseApps,
        apps = found,
        ticked = found
            .filter { !it.system && ChineseApps.kindOf(it.packageName) == ChineseApps.Kind.Domestic }
            .map { it.packageName }
            .toSet(),
    )
}

fun AppsUiState.reviewLocalNetworkApps(): Review {
    val found = localNetworkCandidates
    return Review(
        source = Review.Source.LocalNetworkApps,
        apps = found,
        ticked = found.map { it.packageName }.toSet(),
    )
}

fun AppsUiState.reviewImport(packages: Set<String>): Review {
    val installed = apps.filter { it.packageName in packages }
    return Review(
        source = Review.Source.Import,
        apps = installed,
        ticked = installed.map { it.packageName }.toSet(),
        notInstalled = packages.size - installed.size,
    )
}
