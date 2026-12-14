package net.openconnect_vpn.android.ui.prompt

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import net.openconnect_vpn.android.data.LoginField
import net.openconnect_vpn.android.data.LoginResponder
import net.openconnect_vpn.android.data.Prompt
import net.openconnect_vpn.android.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LoginCardTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private val responder = object : LoginResponder {
        override fun edit(id: String, value: String) {
            calls += "edit $id $value"
        }

        override fun choose(id: String, index: Int) = Unit

        override fun setSavePassword(save: Boolean) {
            calls += "save $save"
        }

        override fun submit() {
            calls += "submit"
        }

        override fun cancel() {
            calls += "cancel"
        }
    }

    private fun show() {
        compose.setContent {
            AppTheme {
                LoginCard(
                    Prompt.Login(
                        profileName = "Work",
                        fields = listOf(
                            LoginField("0", "Username", "", secret = false, name = "username"),
                            LoginField("1", "Passcode", "", secret = true),
                        ),
                        selects = emptyList(),
                        savePassword = true,
                        error = "Login failed.",
                        responder = responder,
                    ),
                )
            }
        }
    }

    @Test
    fun usernamePasswordAndSaveAreOneForm() {
        show()

        compose.onNodeWithText("Login failed.").assertIsDisplayed()
        compose.onNodeWithText("Username").performTextInput("jane")
        compose.onNodeWithText("Passcode").performTextInput("s3")
        compose.onNodeWithText("Save password").performClick()
        compose.onNodeWithText("Connect").performClick()

        assertEquals(listOf("edit 0 jane", "edit 1 s3", "save false", "submit"), calls)
    }

    @Test
    fun passwordCanBeShownAndTheLoginCancelled() {
        show()

        compose.onNodeWithContentDescription("Show password").performClick()
        compose.onNodeWithContentDescription("Hide password").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()

        assertEquals(listOf("cancel"), calls)
    }
}
