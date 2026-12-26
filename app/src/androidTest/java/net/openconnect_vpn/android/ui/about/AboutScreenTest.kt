package net.openconnect_vpn.android.ui.about

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import net.openconnect_vpn.android.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AboutScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<String>()

    private fun show() = compose.setContent {
        AppTheme {
            AboutScreen("1.0", { opened += it }, { opened += "disclosures" }, {})
        }
    }

    @Test
    fun aboutLinksOpenTheirUrls() {
        show()
        compose.onNodeWithText("Created by Pedro Veloso").performScrollTo().performClick()
        compose.onNodeWithText("OpenVPN for Android").performScrollTo().performClick()
        compose.onNodeWithText("Website").performScrollTo().performClick()
        compose.onNodeWithText("Privacy Policy").performScrollTo().performClick()

        assertEquals(
            listOf(
                "https://pedronveloso.com/",
                "https://github.com/schwabe/ics-openvpn",
                "https://tunnel.pnvdigital.com/",
                "https://tunnel.pnvdigital.com/privacy/",
            ),
            opened,
        )
    }

    @Test
    fun theRestIsBehindOtherDisclosures() {
        show()
        compose.onNodeWithText("Version 1.0").assertIsDisplayed()
        compose.onNodeWithText("Other disclosures").performScrollTo().performClick()

        assertEquals(listOf("disclosures"), opened)
    }
}
