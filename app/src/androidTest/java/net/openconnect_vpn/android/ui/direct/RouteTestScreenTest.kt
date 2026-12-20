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
import net.openconnect_vpn.android.data.RouteProbe
import net.openconnect_vpn.android.ui.theme.AppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RouteTestScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val board = ProbeBoard()

    private val actions = object : RouteTestActions {
        override fun back() { calls += "back" }
        override fun setInput(text: String) { calls += "input $text" }
        override fun testPresets() { calls += "all" }
        override fun testInput() { calls += "custom" }
        override fun test(destination: String) { calls += "test $destination" }
        override fun addDirect(result: RouteProbe.Result) { calls += "direct ${result.destination}" }
    }

    @After
    fun stopCounting() {
        onSiteComposed = null
    }

    private fun show(state: RouteTestUiState = RouteTestUiState(connected = true)) =
        compose.setContent { AppTheme { RouteTestScreen(state, board, actions) } }

    private fun result(host: String, outcome: RouteProbe.Outcome) =
        RouteProbe.Result(host, "1.2.3.4", "10.0.0.2", outcome)

    @Test
    fun testingASiteAsksForJustThatSite() {
        show()
        compose.onAllNodesWithText("Test")[0].performScrollTo().performClick()
        assertEquals(listOf("test szshort.weixin.qq.com"), calls)
    }

    @Test
    fun theAnswerAppearsOnTheRowThatWasTested() {
        show()
        compose.runOnIdle { board.start(listOf("www.baidu.com")) }
        compose.onNodeWithContentDescription("Testing").performScrollTo().assertIsDisplayed()

        compose.runOnIdle { board.finish(result("www.baidu.com", RouteProbe.Outcome.Direct)) }
        compose.onNodeWithText("Direct").performScrollTo().assertIsDisplayed()
        // one row per site: no separate list of results
        compose.onAllNodesWithText("Results").assertCountEquals(0)
        compose.onAllNodesWithText("www.baidu.com").assertCountEquals(1)
    }

    @Test
    fun onlyAVpnAnswerOffersToSendTheSiteDirect() {
        show()
        compose.runOnIdle {
            board.finish(result("www.baidu.com", RouteProbe.Outcome.Direct))
            board.finish(result("m.taobao.com", RouteProbe.Outcome.Vpn))
        }
        compose.onAllNodesWithText("Send direct").assertCountEquals(1)
        compose.onNodeWithText("Send direct").performScrollTo().performClick()
        assertEquals(listOf("direct m.taobao.com"), calls)
    }

    @Test
    fun aSiteFinishingLeavesTheOtherRowsAlone() {
        val composed = mutableMapOf<String, Int>()
        onSiteComposed = { host -> composed[host] = (composed[host] ?: 0) + 1 }
        show()
        compose.waitForIdle()
        val before = composed.toMap()
        assertEquals(RouteProbe.presets.size, before.size)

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
        show(RouteTestUiState(connected = false))
        compose.onAllNodesWithText("Test")[0].assertIsNotEnabled()
    }
}
