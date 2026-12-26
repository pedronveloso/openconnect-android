package net.openconnect_vpn.android.logging

import android.util.Log
import org.infradead.libopenconnect.LibOpenConnect
import timber.log.Timber

/** What happens in a VPN session, as the service and libopenconnect report it. */
object SessionLog {
    /** Who a message comes from, which the sender notes as a prefix. The tag can be filtered on. */
    enum class Source(val prefix: String, val tag: String) {
        Library("LIB: ", "lib"),
        Auth("AUTH: ", "auth"),
        Stats("STAT: ", "stats"),
        Callback("CALLBACK: ", "event"),
        Service("", "vpn"),
    }

    data class Line(val priority: Int, val tag: String, val message: String)

    fun parse(level: Int, text: String): Line {
        val source = Source.entries.firstOrNull { it != Source.Service && text.startsWith(it.prefix) } ?: Source.Service
        val priority = when (level) {
            LibOpenConnect.PRG_ERR -> Log.ERROR
            LibOpenConnect.PRG_DEBUG -> Log.DEBUG
            LibOpenConnect.PRG_TRACE -> Log.VERBOSE
            else -> Log.INFO
        }
        return Line(priority, source.tag, text.removePrefix(source.prefix).trimEnd())
    }

    /** [level] is one of libopenconnect's PRG_ values. */
    @JvmStatic
    fun write(level: Int, text: String) {
        val line = parse(level, text)
        Timber.tag(line.tag).log(line.priority, line.message)
    }
}
