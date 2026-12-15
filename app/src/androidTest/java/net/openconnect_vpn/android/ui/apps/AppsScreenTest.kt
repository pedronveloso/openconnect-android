package net.openconnect_vpn.android.ui.apps

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import net.openconnect_vpn.android.data.AppInfo
import net.openconnect_vpn.android.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test

class AppsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val actions = object : AppsActions {
        override fun back() = Unit
        override fun setMode(mode: SplitMode) = Unit
        override fun toggle(packageName: String) = Unit
        override fun setQuery(query: String) = Unit
        override fun setShowSystem(show: Boolean) = Unit
        override fun findChineseApps() = Unit
        override fun import() = Unit
        override fun export() = Unit
        override fun clearSelection() = Unit
        override fun toggleReview(packageName: String) = Unit
        override fun confirmReview(replace: Boolean) = Unit
        override fun dismissReview() = Unit
        override fun apply() = Unit
    }

    private val others = List(40) { AppInfo("com.example.app$it", "App $it") }

    private fun show(apps: List<AppInfo>, mode: SplitMode = SplitMode.All) = compose.setContent {
        AppTheme { AppsScreen(AppsUiState(loading = false, apps = apps, mode = mode), actions) }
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
    fun aLongListOffersTheWayBackUp() {
        show(others)
        compose.onNodeWithContentDescription("Back to top").assertDoesNotExist()

        compose.onNodeWithTag(APP_LIST_TAG).performScrollToIndex(30)
        compose.onNodeWithContentDescription("Back to top").performClick()

        compose.onNodeWithText("All apps use the VPN").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back to top").assertDoesNotExist()
    }
}
