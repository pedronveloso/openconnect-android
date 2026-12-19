package net.openconnect_vpn.android.ui.profile

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import net.openconnect_vpn.android.core.ProfileManager
import net.openconnect_vpn.android.data.ProfileRepository
import net.openconnect_vpn.android.data.ProfileSettings
import net.openconnect_vpn.android.ui.theme.AppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** The profile editor against a real profile. */
class ProfileRouteTest {
    @get:Rule
    val compose = createComposeRule()

    private val profile = ProfileRepository().create("editor.example.com")
    private val prefs = ProfileManager.get(profile.uuid)!!.mPrefs
    private var closed = false

    @After
    fun tearDown() {
        ProfileManager.delete(profile.uuid)
    }

    private fun open() = compose.setContent {
        AppTheme { ProfileRoute(profile.uuid, onClose = { closed = true }, onOpenApps = {}, onOpenDirect = {}) }
    }

    @Test
    fun choosingAProtocolSavesIt() {
        open()
        compose.onNodeWithText("VPN Protocol").performClick()
        compose.onNodeWithText("Palo Alto Networks GlobalProtect").performClick()

        assertEquals("gp", prefs.getString(ProfileSettings.PROTOCOL, null))
    }

    @Test
    fun theServerIsEditedInADialog() {
        open()
        compose.onNodeWithText("Server", substring = false).performClick()
        compose.onNodeWithText("Enter server address").performClick()
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNode(hasSetTextAction()).performTextInput("new.example.com")
        compose.onNodeWithText("Save").performClick()

        assertEquals("new.example.com", prefs.getString(ProfileSettings.SERVER, null))
    }

    @Test
    fun anEmptyNameCannotBeSaved() {
        open()
        compose.onNodeWithText("Profile name").performClick()
        compose.onNode(hasSetTextAction()).performTextClearance()

        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun advancedSettingsAreTuckedAway() {
        open()
        compose.onNodeWithText("Use DTLS").assertDoesNotExist()
        compose.onNodeWithText("Advanced").performScrollTo().performClick()

        compose.onNodeWithText("Use DTLS").performScrollTo().assertIsOn().performClick().assertIsOff()
        assertEquals(false, prefs.getBoolean(ProfileSettings.DTLS, true))
    }

    @Test
    fun deletingAsksFirst() {
        open()
        compose.onNodeWithContentDescription("Delete").performClick()
        assertEquals(false, closed)
        compose.onNodeWithText("Delete").performClick()

        compose.runOnIdle {
            assertEquals(true, closed)
            assertNull(ProfileManager.get(profile.uuid))
        }
    }
}
