package net.openconnect_vpn.android.data

import androidx.compose.runtime.Immutable
import net.openconnect_vpn.android.core.VPNLog

/** Who a log message comes from, which the service notes as a prefix. */
enum class LogSource(val prefix: String, val tag: String) {
    Library("LIB: ", "lib"),
    Auth("AUTH: ", "auth"),
    Stats("STAT: ", "stats"),
    Callback("CALLBACK: ", "event"),
}

@Immutable
data class LogLine(
    val id: Long,
    val time: Long,
    val error: Boolean,
    val source: LogSource?,
    val message: String,
) {
    /** Chatter about the app's own workings rather than about the connection. */
    val internal: Boolean get() = source == LogSource.Stats || source == LogSource.Callback

    companion object {
        fun of(id: Long, time: Long, level: Int, text: String): LogLine {
            val source = LogSource.entries.firstOrNull { text.startsWith(it.prefix) }
            return LogLine(
                id = id,
                time = time,
                error = level == VPNLog.LEVEL_ERR,
                source = source,
                message = text.removePrefix(source?.prefix.orEmpty()).trimEnd(),
            )
        }
    }
}
