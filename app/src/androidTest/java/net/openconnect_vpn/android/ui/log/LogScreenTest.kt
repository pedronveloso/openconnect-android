package net.openconnect_vpn.android.ui.log

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import net.openconnect_vpn.android.core.VPNLog
import net.openconnect_vpn.android.data.LogLine
import net.openconnect_vpn.android.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test

class LogScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val actions = object : LogActions {
        override fun back() = Unit
        override fun setFilter(filter: LogFilter) = Unit
        override fun setQuery(query: String) = Unit
        override fun clear() = Unit
        override fun copy(text: String) = Unit
        override fun share(text: String) = Unit
    }

    private fun lines(count: Int) =
        (1..count).map { LogLine.of(it.toLong(), 0, VPNLog.LEVEL_INFO, "line $it.") }

    private var state by mutableStateOf(LogUiState(lines = lines(200)))

    @Test
    fun followsNewLinesUntilScrolledAway() {
        compose.setContent { AppTheme { LogScreen(state, actions) } }
        compose.onNodeWithText("line 200.").assertIsDisplayed()

        state = state.copy(lines = lines(220))
        compose.onNodeWithText("line 220.").assertIsDisplayed()

        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeDown() }
        state = state.copy(lines = lines(240))
        compose.onNodeWithText("line 240.").assertDoesNotExist()

        compose.onNodeWithText("Jump to latest", useUnmergedTree = true).performClick()
        compose.onNodeWithText("line 240.").assertIsDisplayed()
    }
}
