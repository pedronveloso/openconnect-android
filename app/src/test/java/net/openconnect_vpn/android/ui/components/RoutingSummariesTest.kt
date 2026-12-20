package net.openconnect_vpn.android.ui.components

import net.openconnect_vpn.android.R
import org.junit.Assert.assertEquals
import org.junit.Test

class RoutingSummariesTest {
    @Test
    fun anAppListCountsOnlyInTheModeThatUsesIt() {
        assertEquals(AppsSummary.All, appsSummary("all", 5))
        assertEquals(AppsSummary.All, appsSummary("exclude", 0))
        assertEquals(AppsSummary.Direct, appsSummary("exclude", 3))
        assertEquals(AppsSummary.Only, appsSummary("include", 1))
    }

    @Test
    fun directWebsitesAreOffUnlessSwitchedOn() {
        assertEquals(R.string.direct_summary_off, directSummaryRes(sites = false, china = true))
        assertEquals(R.string.direct_summary_sites, directSummaryRes(sites = true, china = false))
        assertEquals(R.string.direct_summary_china, directSummaryRes(sites = true, china = true))
    }
}
