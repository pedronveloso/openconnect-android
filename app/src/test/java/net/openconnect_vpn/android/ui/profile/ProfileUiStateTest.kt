package net.openconnect_vpn.android.ui.profile

import net.openconnect_vpn.android.data.ProfileSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileUiStateTest {
    private fun state(vararg text: Pair<String, String>) =
        ProfileUiState(text = ProfileSettings.textDefaults + text)

    @Test
    fun aNewProfileUsesDtls() {
        assertTrue(ProfileUiState().isOn(ProfileSettings.DTLS))
        assertEquals("anyconnect", ProfileUiState().text(ProfileSettings.PROTOCOL))
    }

    @Test
    fun dependentSettingsStartDisabled() {
        val state = ProfileUiState()
        listOf(
            ProfileSettings.TOKEN,
            ProfileSettings.ROUTE_NETWORKS,
            ProfileSettings.USER_AGENT,
            ProfileSettings.DPD_VALUE,
        ).forEach { assertFalse(it, state.isEnabled(it)) }
        assertTrue(state.isEnabled(ProfileSettings.NO_XML_POST))
    }

    @Test
    fun dependentSettingsFollowTheOneTheyDependOn() {
        val state = state(ProfileSettings.SOFTWARE_TOKEN to "totp", ProfileSettings.ROUTES to "on_vpn_dns")
            .copy(
                switches = mapOf(
                    ProfileSettings.USER_AGENT_OVERRIDE to true,
                    ProfileSettings.DPD_OVERRIDE to true,
                ),
            )
        listOf(
            ProfileSettings.TOKEN,
            ProfileSettings.ROUTE_NETWORKS,
            ProfileSettings.USER_AGENT,
            ProfileSettings.DPD_VALUE,
        ).forEach { assertTrue(it, state.isEnabled(it)) }
    }

    @Test
    fun xmlPostIsOnlyForAnyConnect() {
        assertFalse(state(ProfileSettings.PROTOCOL to "gp").isEnabled(ProfileSettings.NO_XML_POST))
    }
}
