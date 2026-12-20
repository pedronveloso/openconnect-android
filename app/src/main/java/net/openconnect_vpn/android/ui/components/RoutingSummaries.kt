package net.openconnect_vpn.android.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import net.openconnect_vpn.android.R

/** How a profile's app list is used. */
enum class AppsSummary { All, Only, Direct }

/** [mode] is the profile's per-app mode: "all", "include" or "exclude". */
fun appsSummary(mode: String, count: Int): AppsSummary = when {
    mode == "include" -> AppsSummary.Only
    mode == "exclude" && count > 0 -> AppsSummary.Direct
    else -> AppsSummary.All
}

/** What the profile does with its apps, in a few words. */
@Composable
@ReadOnlyComposable
fun appsSummaryText(mode: String, count: Int): String = when (appsSummary(mode, count)) {
    AppsSummary.Only -> pluralStringResource(R.plurals.apps_summary_only, count, count)
    AppsSummary.Direct -> pluralStringResource(R.plurals.apps_summary_direct, count, count)
    AppsSummary.All -> stringResource(R.string.apps_summary_all)
}

@StringRes
fun directSummaryRes(sites: Boolean, china: Boolean): Int = when {
    !sites -> R.string.direct_summary_off
    china -> R.string.direct_summary_china
    else -> R.string.direct_summary_sites
}
