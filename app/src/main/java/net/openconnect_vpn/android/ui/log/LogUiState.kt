package net.openconnect_vpn.android.ui.log

import androidx.compose.runtime.Immutable
import net.openconnect_vpn.android.data.LogLine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogFilter { All, Errors, HideInternal }

/** The "Log timestamp format" setting. */
enum class LogTime(val pattern: String?) {
    Hidden(null),
    Short("HH:mm:ss"),
    Long("yyyy-MM-dd HH:mm:ss"),
    ;

    fun format(time: kotlin.Long): String? = pattern?.let { SimpleDateFormat(it, Locale.getDefault()).format(Date(time)) }

    companion object {
        fun of(setting: String?): LogTime = when (setting) {
            "none" -> Hidden
            "long" -> Long
            else -> Short
        }
    }
}

@Immutable
data class LogUiState(
    val lines: List<LogLine> = emptyList(),
    val filter: LogFilter = LogFilter.All,
    val query: String = "",
    val timeFormat: LogTime = LogTime.Short,
) {
    val shown: List<LogLine>
        get() = lines.filter { line ->
            val kept = when (filter) {
                LogFilter.All -> true
                LogFilter.Errors -> line.error
                LogFilter.HideInternal -> !line.internal
            }
            kept && line.message.contains(query.trim(), ignoreCase = true)
        }
}

/** The whole log as text, with full dates, for copying or sharing. */
fun List<LogLine>.asText(): String = joinToString("\n") { line ->
    "${LogTime.Long.format(line.time)} ${line.source?.prefix.orEmpty()}${line.message}"
}
