package net.openconnect_vpn.android

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import net.openconnect_vpn.android.core.ProfileManager
import net.openconnect_vpn.android.ui.apps.APP_ROW_TAG
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The split tunnel screen as the profile editor opens it. */
@OptIn(ExperimentalTestApi::class)
class AppListActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val profile = ProfileManager.create("apps.example.com")
    private val prefs = context.getSharedPreferences(
        ProfileManager.getPrefsName(profile.uuidString), Context.MODE_PRIVATE,
    )

    @After
    fun tearDown() {
        ProfileManager.delete(profile.uuidString)
    }

    private fun open(then: () -> Unit) {
        val intent = Intent(context, AppListActivity::class.java)
            .putExtra(AppListActivity.EXTRA_PROFILE_UUID, profile.uuidString)
        ActivityScenario.launch<AppListActivity>(intent).use {
            compose.waitUntilAtLeastOneExists(hasTestTag(APP_ROW_TAG), 10_000)
            then()
            compose.waitForIdle()
        }
    }

    @Test
    fun tickingAnAppOnADefaultProfileSendsItDirect() {
        open { compose.onAllNodesWithTag(APP_ROW_TAG).onFirst().performClick() }

        assertEquals("exclude", prefs.getString("per_app_mode", "all"))
        assertEquals(1, prefs.getStringSet("per_app_list", emptySet())!!.size)
    }

    @Test
    fun onlyLookingChangesNothing() {
        prefs.edit().putStringSet("per_app_list", setOf("com.android.chrome")).commit()

        open {}

        assertEquals("all", prefs.getString("per_app_mode", "all"))
        assertEquals(setOf("com.android.chrome"), prefs.getStringSet("per_app_list", null))
    }

    @Test
    fun choosingAModeSavesItAndKeepsTheList() {
        prefs.edit().putStringSet("per_app_list", setOf("com.android.chrome")).commit()

        open { compose.onNodeWithText("Only selected apps use the VPN").performClick() }

        assertEquals("include", prefs.getString("per_app_mode", "all"))
        assertEquals(setOf("com.android.chrome"), prefs.getStringSet("per_app_list", null))
    }
}
