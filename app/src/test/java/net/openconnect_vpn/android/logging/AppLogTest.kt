package net.openconnect_vpn.android.logging

import android.util.Log
import org.infradead.libopenconnect.LibOpenConnect
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLogTest {
    @Test
    fun aPrefixBecomesTheTag() {
        assertEquals(
            SessionLog.Line(Log.INFO, "lib", "Connected to server"),
            SessionLog.parse(LibOpenConnect.PRG_INFO, "LIB: Connected to server\n"),
        )
        assertEquals(
            SessionLog.Line(Log.ERROR, "vpn", "Error obtaining cookie"),
            SessionLog.parse(LibOpenConnect.PRG_ERR, "Error obtaining cookie"),
        )
    }

    @Test
    fun sessionCookiesAreRedacted() {
        assertEquals("Set-Cookie: <redacted>", AppLog.redact("Set-Cookie: webvpn=0A1B2C; path=/"))
        assertEquals("got webvpn=<redacted>; secure", AppLog.redact("got webvpn=0A1B2C; secure"))
    }

    @Test
    fun everyPrefixHasItsTag() {
        SessionLog.Source.entries.forEach { source ->
            val line = SessionLog.parse(LibOpenConnect.PRG_INFO, "${source.prefix}text")

            assertEquals(source.tag, line.tag)
            assertEquals("text", line.message)
        }
    }

    @Test
    fun levelsBecomePriorities() {
        val priorities = listOf(
            LibOpenConnect.PRG_ERR,
            LibOpenConnect.PRG_INFO,
            LibOpenConnect.PRG_DEBUG,
            LibOpenConnect.PRG_TRACE,
        ).map { SessionLog.parse(it, "text").priority }

        assertEquals(listOf(Log.ERROR, Log.INFO, Log.DEBUG, Log.VERBOSE), priorities)
    }

    @Test
    fun everyKindOfSessionCookieIsRedacted() {
        listOf("DSID", "MRHSession", "SVPNCOOKIE", "portal-userauthcookie", "WebVPNc").forEach { name ->
            assertEquals("got $name=<redacted>", AppLog.redact("got $name=0A1B2C"))
        }
        assertEquals("cookie: <redacted>", AppLog.redact("cookie: a=1; b=2"))
    }
}
