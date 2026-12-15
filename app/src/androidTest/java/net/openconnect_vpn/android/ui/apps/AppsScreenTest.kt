package net.openconnect_vpn.android.ui.apps

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import net.openconnect_vpn.android.data.AppInfo
import net.openconnect_vpn.android.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AppsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(AppsUiState(loading = false))

    private val actions = object : AppsActions {
        override fun back() = Unit
        override fun setMode(mode: SplitMode) = Unit
        override fun toggle(packageName: String) = Unit
        override fun setQuery(query: String) = Unit
        override fun setShowSystem(show: Boolean) = Unit
        override fun findChineseApps() = Unit
        override fun findLocalNetworkApps() {
            state = state.copy(review = state.reviewLocalNetworkApps())
        }
        override fun import() = Unit
        override fun export() = Unit
        override fun clearSelection() = Unit
        override fun toggleReview(packageName: String) {
            val review = checkNotNull(state.review)
            val ticked = if (packageName in review.ticked) review.ticked - packageName else review.ticked + packageName
            state = state.copy(review = review.copy(ticked = ticked))
        }

        override fun confirmReview(replace: Boolean) {
            val review = checkNotNull(state.review)
            state = state.addToSelection(review.ticked).copy(review = null)
        }

        override fun dismissReview() {
            state = state.copy(review = null)
        }
        override fun apply() = Unit
    }

    private val others = List(40) { AppInfo("com.example.app$it", "App $it") }
    private val localSend = AppInfo("org.localsend.localsend_app", "LocalSend")

    private fun show(apps: List<AppInfo>, mode: SplitMode = SplitMode.All, query: String = "") {
        state = AppsUiState(loading = false, apps = apps, mode = mode, query = query)
        compose.setContent { AppTheme { AppsScreen(state, actions) } }
    }

    @Test
    fun chineseAppsAreOfferedWhenThereAreSome() {
        show(others + AppInfo("com.tencent.mm", "WeChat"))

        compose.onNodeWithText("Add Chinese apps").assertIsDisplayed()
    }

    @Test
    fun chineseAppsAreNotOfferedWhenThereAreNone() {
        show(others)

        compose.onNodeWithText("Add Chinese apps").assertDoesNotExist()
    }

    @Test
    fun localNetworkAppsAreNotOfferedWithoutMatches() {
        show(others)

        compose.onNodeWithText("Add local network apps").assertDoesNotExist()
    }

    @Test
    fun localNetworkAppsAreNotOfferedInOnlySelectedMode() {
        show(listOf(localSend), mode = SplitMode.Include)

        compose.onNodeWithText("Add local network apps").assertDoesNotExist()
    }

    @Test
    fun localNetworkReviewCanBeChangedCancelledAndConfirmed() {
        show(listOf(localSend), query = "unrelated search")
        val suggestion = compose.onNodeWithText("Add local network apps")
        suggestion.performClick()
        compose.onNodeWithText("Local network apps found").assertIsDisplayed()
        compose.onNodeWithText("All traffic from the apps you add will bypass the VPN.").assertIsDisplayed()
        compose.onNodeWithText("1 of 1 ticked").assertIsDisplayed()

        compose.onNodeWithText("LocalSend").performClick()
        compose.onNodeWithText("Add 0").assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(SplitMode.All, state.mode) }

        suggestion.performClick()
        compose.onNodeWithText("Add 1").performClick()
        compose.runOnIdle {
            assertEquals(SplitMode.Exclude, state.mode)
            assertEquals(setOf(localSend.packageName), state.selected)
        }
        suggestion.assertDoesNotExist()
    }

    @Test
    fun aLongListOffersTheWayBackUp() {
        show(others)
        compose.onNodeWithContentDescription("Back to top").assertDoesNotExist()

        compose.onNodeWithTag(APP_LIST_TAG).performScrollToIndex(30)
        compose.onNodeWithContentDescription("Back to top").performClick()

        compose.onNodeWithText("All apps use the VPN").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back to top").assertDoesNotExist()
    }
}
