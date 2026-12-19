package net.openconnect_vpn.android.ui.direct

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectUiStateTest {
    @Test
    fun addingTurnsWhatWasTypedIntoAHostname() {
        val state = DirectUiState().withInput(" https://Baidu.com/s?q=1 ").add()

        assertEquals(listOf("baidu.com"), state.own)
        assertEquals("", state.input)
    }

    @Test
    fun aSiteAlreadyListedCannotBeAddedAgain() {
        val state = DirectUiState(own = listOf("baidu.com")).withInput("BAIDU.com")

        assertFalse(state.canAdd)
        assertEquals(listOf("baidu.com"), state.add().own)
    }

    @Test
    fun badInputIsFlaggedAndIgnored() {
        val state = DirectUiState().withInput("not a host")

        assertTrue(state.inputInvalid)
        assertFalse(state.canAdd)
        assertEquals(emptyList<String>(), state.add().own)
        assertFalse(DirectUiState().withInput("").inputInvalid)
    }

    @Test
    fun applyWaitsForAChange() {
        val saved = DirectUiState.Saved(enabled = true, own = listOf("a.cn"))
        val state = DirectUiState(enabled = true, own = listOf("a.cn"), original = saved)

        assertFalse(state.canApply)
        assertTrue(state.remove("a.cn").canApply)
        assertTrue(state.copy(china = true).canApply)
    }
}
