package net.openconnect_vpn.android.logging

import android.content.Context
import com.pedronveloso.logviewer.StandardLogRedactor
import com.pedronveloso.logviewer.TimberLogCapture
import timber.log.Timber

/** Plants the two Timber trees: logcat, and the capture behind the log screen. */
object AppLog {
    private val cookieHeader = Regex("""\b((?:set-)?cookie:[ \t]*)[^\r\n]+""", RegexOption.IGNORE_CASE)
    private val sessionCookie = Regex(
        """\b(webvpn\w*|DSID|MRHSession|SVPNCOOKIE|portal-userauthcookie)=[^;\s'"]+""",
        RegexOption.IGNORE_CASE,
    )

    @JvmStatic
    fun install(context: Context): TimberLogCapture {
        Timber.plant(LogcatTree())
        return TimberLogCapture.Builder(context)
            .persistAcrossCrashes(true)
            .redact(::redact)
            .build()
            .also { it.install() }
    }

    /** The library's rules, plus the cookies that would let someone take over a VPN session. */
    fun redact(text: String): String {
        val headers = cookieHeader.replace(text) { "${it.groupValues[1]}<redacted>" }
        val cookies = sessionCookie.replace(headers) { "${it.groupValues[1]}=<redacted>" }
        return StandardLogRedactor.redact(cookies)
    }

    /** The connection's own log stays out of logcat, where it would be neither redacted nor expected. */
    private class LogcatTree : Timber.DebugTree() {
        override fun isLoggable(tag: String?, priority: Int): Boolean = SessionLog.Source.entries.none { it.tag == tag }
    }
}
