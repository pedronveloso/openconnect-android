package net.openconnect_vpn.android.ui.home

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.data.LoginField
import net.openconnect_vpn.android.data.LoginResponder
import net.openconnect_vpn.android.data.Profile
import net.openconnect_vpn.android.data.ProfileServer
import net.openconnect_vpn.android.data.Prompt
import net.openconnect_vpn.android.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private val actions = object : HomeActions {
        override fun connect(uuid: String) { calls += "connect $uuid" }
        override fun disconnect() { calls += "disconnect" }
        override fun addProfile(server: ProfileServer) { calls += "add ${server.selected.address}" }
        override fun editProfile(profile: Profile) { calls += "edit" }
        override fun deleteProfile(uuid: String) { calls += "delete $uuid" }
        override fun openApps(uuid: String) { calls += "apps $uuid" }
        override fun openDirect(uuid: String) { calls += "direct $uuid" }
        override fun openTraffic() { calls += "traffic" }
        override fun openTrackers() = Unit
        override fun openLog() { calls += "log" }
        override fun openSettings() { calls += "settings" }
        override fun openAbout() { calls += "about" }
        override fun openLink(url: String) { calls += url }
    }

    private val profiles = listOf(Profile("a", "Work", "vpn.example.com"), Profile("b", "Lab", "lab.example.org"))

    private fun show(state: HomeUiState, modifier: Modifier = Modifier) =
        compose.setContent { AppTheme { HomeScreen(state, actions, modifier) } }

    @Test
    fun emptyStateOffersToAddAProfile() {
        show(HomeUiState())
        compose.onNodeWithText("No profiles yet").assertIsDisplayed()
    }

    @Test
    fun connectUsesTheCurrentProfile() {
        show(HomeUiState(ConnectionUiState.Disconnected("Work"), profiles, "a"))
        compose.onNodeWithText("Connect").performClick()
        assertEquals(listOf("connect a"), calls)
    }

    @Test
    fun eachProfileHasItsOwnShortcuts() {
        show(HomeUiState(ConnectionUiState.Disconnected("Work"), profiles, "a"))
        // the second profile's rows come after the first one's
        compose.onAllNodesWithText("Apps Tunneling")[1].performScrollTo().performClick()
        compose.onAllNodesWithText("Direct websites")[1].performScrollTo().performClick()
        assertEquals(listOf("apps b", "direct b"), calls)
    }

    @Test
    fun switchingWhileConnectedAsksFirst() {
        val connected = ConnectionUiState.Connected("Work", "00:10", "1 KB", "1 KB", "0 bit/s", "0 bit/s", "vpn", "10.0.0.2")
        show(HomeUiState(connected, profiles, "a", connected = true, busy = true))
        compose.onNodeWithText("Lab").performClick()
        assertEquals(emptyList<String>(), calls)
        compose.onNodeWithText("Switch").performClick()
        assertEquals(listOf("connect b"), calls)
    }

    @Test
    fun addingAProfileAsksForTheServerInASheet() {
        show(HomeUiState())
        compose.onNodeWithText("Add profile").performClick()
        compose.onNodeWithText("Enter server address").performClick()
        compose.onNodeWithText("Add").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("vpn.example.net ")
        compose.onNodeWithText("Add").performClick()

        assertEquals(listOf("add vpn.example.net"), calls)
    }

    @Test
    fun networkChecksAreReachableWithoutProfiles() {
        show(HomeUiState(), Modifier.height(300.dp))
        checkNetworkLinks()
    }

    @Test
    fun networkChecksAreReachableWithProfiles() {
        show(HomeUiState(ConnectionUiState.Disconnected("Work"), profiles, "a"), Modifier.height(300.dp))
        checkNetworkLinks()
        compose.onNodeWithText("Traffic by app").assertDoesNotExist()
    }

    @Test
    fun appTrafficOpensFromBelowNetworkChecksWhenConnected() {
        val connected = ConnectionUiState.Connected("Work", "00:10", "1 KB", "1 KB", "0 bit/s", "0 bit/s", "vpn", "10.0.0.2")
        show(HomeUiState(connected, profiles, "a", connected = true, busy = true))

        val traffic = compose.onNodeWithText("Traffic by app").performScrollTo()
        val speedTest = compose.onNodeWithText("Run speed test")
        assertTrue(traffic.getUnclippedBoundsInRoot().top > speedTest.getUnclippedBoundsInRoot().bottom)
        traffic.assertIsDisplayed().performClick()
        assertEquals(listOf("traffic"), calls)
    }

    @Test
    fun loginPromptScrollsIntoViewAndKeepsEnteredTextWhileScrolling() {
        val state = mutableStateOf(HomeUiState(ConnectionUiState.Disconnected("Work"), profiles, "a"))
        compose.setContent {
            AppTheme { HomeScreen(state.value, actions, Modifier.height(300.dp)) }
        }

        val speedTest = compose.onNodeWithText("Run speed test")
        speedTest.performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Connect").assertIsNotDisplayed()

        val responder = object : LoginResponder {
            override fun edit(id: String, value: String) = Unit
            override fun choose(id: String, index: Int) = Unit
            override fun setSavePassword(save: Boolean) = Unit
            override fun submit() = Unit
            override fun cancel() = Unit
        }
        compose.runOnIdle {
            state.value = state.value.copy(
                prompt = Prompt.Login(
                    profileName = "Work",
                    fields = listOf(LoginField("0", "Username", "", secret = false, name = "username")),
                    selects = emptyList(),
                    savePassword = null,
                    responder = responder,
                ),
            )
        }
        compose.onNodeWithText("Work login").assertIsDisplayed()
        compose.onNodeWithText("Username").performTextInput("jane")
        speedTest.performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Username").assertIsNotDisplayed()
        compose.onNodeWithText("Username").performScrollTo()
        compose.onNodeWithText("jane").assertIsDisplayed()
    }

    private fun checkNetworkLinks() {
        val speedTest = compose.onNodeWithText("Run speed test")
        speedTest.assertIsNotDisplayed()
        compose.onNodeWithText("Check IP and location").performScrollTo().assertIsDisplayed().performClick()
        speedTest.performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("More options").assertIsDisplayed()
        assertEquals(listOf("https://www.whatismyip.com/", "https://speed.cloudflare.com/"), calls)
    }
}
