package net.openconnect_vpn.android.ui.settings

import android.content.Context
import android.preference.PreferenceManager
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import net.openconnect_vpn.android.ui.theme.AppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class SettingsRouteTest {
    @get:Rule
    val compose = createComposeRule()

    private val prefs = PreferenceManager.getDefaultSharedPreferences(
        ApplicationProvider.getApplicationContext<Context>(),
    )

    @Before
    @After
    fun reset() {
        prefs.edit().remove("screenoff").remove("timestamp_format").commit()
    }

    private fun open() = compose.setContent { AppTheme { SettingsRoute(onClose = {}) } }

    @Test
    fun aSwitchIsSaved() {
        open()
        compose.onNodeWithText("Pause when asleep").assertIsOff().performClick().assertIsOn()

        assertEquals(true, prefs.getBoolean("screenoff", false))
    }

    @Test
    fun theLogTimeFormatIsSaved() {
        open()
        compose.onNodeWithText("Log timestamp format").performClick()
        compose.onNodeWithText("Date + time").performClick()

        assertEquals("long", prefs.getString("timestamp_format", null))
    }
}
