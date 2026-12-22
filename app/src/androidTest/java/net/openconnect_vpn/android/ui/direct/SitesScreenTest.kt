package net.openconnect_vpn.android.ui.direct

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import net.openconnect_vpn.android.data.Cidr
import net.openconnect_vpn.android.data.RouteProbe
import net.openconnect_vpn.android.ui.theme.AppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SitesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val board = ProbeBoard()

    private val actions = object : SitesActions {
        override fun back() { calls += "back" }
        override fun openSites() { calls += "sites" }
        override fun setEnabled(on: Boolean) { calls += "enabled $on" }
        override fun setSite(host: String, on: Boolean) { calls += "site $host $on" }
        override fun setInput(text: String) { calls += "input $text" }
        override fun add() { calls += "add" }
        override fun addToList(host: String) { calls += "list $host" }
        override fun remove(host: String) { calls += "remove $host" }
        override fun testAll() { calls += "all" }
        override fun testInput() { calls += "custom" }
        override fun test(host: String) { calls += "test $host" }
        override fun addDirect(result: RouteProbe.Result) { calls += "direct ${result.destination}" }
        override fun addDirect(results: List<RouteProbe.Result>) { calls += "all ${results.map { it.destination }}" }
    }

    @After
    fun stopCounting() {
        onSiteComposed = null
    }

    private val sites = listOf("www.baidu.com", "m.taobao.com", "im.qq.com")

    private fun state(vararg changes: (SitesUiState) -> SitesUiState) =
        changes.fold(SitesUiState(own = sites, connected = true)) { state, change -> change(state) }

    private fun show(state: SitesUiState = state()) =
        compose.setContent { AppTheme { SitesScreen(state, board, actions) } }

    private fun result(host: String, outcome: RouteProbe.Outcome) =
        RouteProbe.Result(host, "1.2.3.4", "10.0.0.2", outcome)

    @Test
    fun theRowsAreTheSitesOfTheList() {
        show(state({ it.copy(own = listOf("a.cn", "b.cn")) }))
        compose.onNodeWithText("a.cn").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("b.cn").performScrollTo().assertIsDisplayed()
        // nothing comes from outside the list
        compose.onAllNodesWithText("Baidu").assertCountEquals(0)
        compose.onNodeWithText("Test all 2").assertIsDisplayed()
    }

    @Test
    fun testingASiteAsksForJustThatSite() {
        show()
        compose.onNodeWithContentDescription("Test www.baidu.com").performScrollTo().performClick()
        assertEquals(listOf("test www.baidu.com"), calls)
    }

    @Test
    fun testAllAsksForEverySite() {
        show()
        compose.onNodeWithText("Test all 3").performScrollTo().performClick()
        assertEquals(listOf("all"), calls)
    }

    @Test
    fun theAnswerAppearsOnTheRowThatWasTested() {
        show()
        compose.runOnIdle { board.start(listOf("www.baidu.com")) }
        compose.onNodeWithContentDescription("Testing").performScrollTo().assertIsDisplayed()

        compose.runOnIdle { board.finish(result("www.baidu.com", RouteProbe.Outcome.Direct)) }
        compose.onNodeWithText("Direct").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("www.baidu.com").assertCountEquals(1)
    }

    @Test
    fun onlyAVpnAnswerOffersToSendTheSiteDirect() {
        show()
        compose.runOnIdle {
            board.finish(result("www.baidu.com", RouteProbe.Outcome.Direct))
            board.finish(result("m.taobao.com", RouteProbe.Outcome.Vpn))
        }
        compose.onAllNodesWithText("Add 1.2.3.4 to direct").assertCountEquals(1)
        compose.onNodeWithText("Add 1.2.3.4 to direct").performScrollTo().performClick()
        assertEquals(listOf("direct m.taobao.com"), calls)
    }

    @Test
    fun anAddressInTheListSaysSoInsteadOfOfferingItAgain() {
        show(state({ it.copy(enabled = true, covered = listOf(Cidr("1.2.3.0", 24))) }))
        compose.runOnIdle { board.finish(result("www.baidu.com", RouteProbe.Outcome.Vpn)) }
        compose.onNodeWithText("1.2.3.4 is in your direct list", substring = true).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Add 1.2.3.4 to direct").assertCountEquals(0)
    }

    @Test
    fun everyAddressThroughTheVpnCanBeAddedAtOnce() {
        show()
        compose.runOnIdle {
            board.finish(result("www.baidu.com", RouteProbe.Outcome.Vpn))
            board.finish(result("m.taobao.com", RouteProbe.Outcome.Vpn))
            board.finish(result("im.qq.com", RouteProbe.Outcome.Direct))
        }
        compose.onNodeWithText("Add all 2 through the VPN to direct").performScrollTo().performClick()
        assertEquals(listOf("all [www.baidu.com, m.taobao.com]"), calls)
    }

    @Test
    fun aSiteFinishingLeavesTheOtherRowsAlone() {
        val composed = mutableMapOf<String, Int>()
        onSiteComposed = { host -> composed[host] = (composed[host] ?: 0) + 1 }
        show()
        compose.waitForIdle()
        val before = composed.toMap()
        assertEquals(sites.size, before.size)

        compose.runOnIdle { board.start(listOf("www.baidu.com")) }
        compose.waitForIdle()
        compose.runOnIdle { board.finish(result("www.baidu.com", RouteProbe.Outcome.Vpn)) }
        compose.waitForIdle()

        val others = composed.filterKeys { it != "www.baidu.com" }
        assertEquals(before.filterKeys { it != "www.baidu.com" }, others)
        assertEquals((before["www.baidu.com"] ?: 0) + 2, composed["www.baidu.com"])
    }

    @Test
    fun nothingCanBeTestedUntilConnected() {
        show(state({ it.copy(connected = false) }))
        compose.onNodeWithContentDescription("Test www.baidu.com").assertIsNotEnabled()
        compose.onNodeWithText("Connect this profile to test.").assertIsDisplayed()
    }

    @Test
    fun aSiteIsSwitchedFromItsRow() {
        show(state({ it.copy(off = setOf("im.qq.com")) }))
        compose.onNodeWithContentDescription("Send www.baidu.com direct").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Send im.qq.com direct").performScrollTo().performClick()
        assertEquals(listOf("site www.baidu.com false", "site im.qq.com true"), calls)
    }

    @Test
    fun aSiteIsRemovedOnlyAfterConfirming() {
        show()
        compose.onNodeWithText("Baidu").performScrollTo().performClick()
        compose.onNodeWithText("Remove").performScrollTo().performClick()
        compose.onNodeWithText("Remove www.baidu.com?").assertIsDisplayed()
        assertEquals(emptyList<String>(), calls)
        compose.onAllNodesWithText("Remove")[1].performClick()
        assertEquals(listOf("remove www.baidu.com"), calls)
    }

    @Test
    fun aListedSiteSaysWhyItCannotBeAddedAgain() {
        show(state({ it.copy(input = "www.baidu.com") }))
        compose.onNodeWithText("Already in your list").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aSiteTriedFromTheBoxCanJoinTheList() {
        show(state({ it.copy(tried = listOf("down.example.cn")) }))
        compose.onNodeWithText("Tried, not in the list").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Add to list").performScrollTo().performClick()
        assertEquals(listOf("list down.example.cn"), calls)
    }
}
