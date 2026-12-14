package net.openconnect_vpn.android.ui.log

import net.openconnect_vpn.android.core.VPNLog
import net.openconnect_vpn.android.data.LogLine
import net.openconnect_vpn.android.data.LogSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogUiStateTest {
    private val post = LogLine.of(1, 0, VPNLog.LEVEL_INFO, "LIB: POST https://vpn.example.com/\n")
    private val stats = LogLine.of(2, 0, VPNLog.LEVEL_INFO, "STAT: rx 10")
    private val failed = LogLine.of(3, 0, VPNLog.LEVEL_ERR, "Error obtaining cookie")
    private val state = LogUiState(lines = listOf(post, stats, failed))

    @Test
    fun thePrefixBecomesTheSource() {
        assertEquals(LogSource.Library, post.source)
        assertEquals("POST https://vpn.example.com/", post.message)
        assertEquals(null, failed.source)
        assertTrue(failed.error)
    }

    @Test
    fun filters() {
        assertEquals(listOf(failed), state.copy(filter = LogFilter.Errors).shown)
        assertEquals(listOf(post, failed), state.copy(filter = LogFilter.HideInternal).shown)
        assertEquals(listOf(failed), state.copy(query = "COOKIE").shown)
    }

    @Test
    fun timeSetting() {
        assertEquals(null, LogTime.of("none").format(0))
        assertEquals(LogTime.Long, LogTime.of("long"))
        assertEquals(LogTime.Short, LogTime.of(null))
    }

    @Test
    fun textKeepsTheSourcePrefix() {
        assertTrue(listOf(post).asText().endsWith(" LIB: POST https://vpn.example.com/"))
    }
}
