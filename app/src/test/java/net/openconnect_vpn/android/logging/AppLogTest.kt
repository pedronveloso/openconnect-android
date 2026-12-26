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
}
