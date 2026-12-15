package net.openconnect_vpn.android.ui.home

import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import net.openconnect_vpn.android.data.Profile
import net.openconnect_vpn.android.data.ProfileServer
import net.openconnect_vpn.android.ui.theme.AppTheme
import org.junit.Assert.assertEquals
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
        override fun openApps() { calls += "apps" }
        override fun openLog() { calls += "log" }
        override fun openSettings() { calls += "settings" }
        override fun openAbout() { calls += "about" }
    }

    private val profiles = listOf(Profile("a", "Work", "vpn.example.com"), Profile("b", "Lab", "lab.example.org"))

    private fun show(state: HomeUiState) = compose.setContent { AppTheme { HomeScreen(state, actions) } }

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
}
