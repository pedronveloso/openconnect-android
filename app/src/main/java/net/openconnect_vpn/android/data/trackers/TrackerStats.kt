package net.openconnect_vpn.android.data.trackers

/** A tracker lookup that was blocked. [packageName] is empty when the app is not known. */
data class BlockedLookup(val time: Long, val packageName: String, val domain: String)

/** What has been blocked since the counts were last reset. */
data class TrackerCounts(
    val total: Long = 0,
    /** By package name; the empty name stands for apps that are not known. */
    val byApp: Map<String, Long> = emptyMap(),
    /** The newest first, one entry for each app and name. */
    val recent: List<BlockedLookup> = emptyList(),
)

/**
 * Counts blocked lookups. One attempt to reach a tracker asks for several record types, and may ask again
 * at once, so the same app and name count once in [REPEAT_MS].
 */
internal class TrackerStats(start: TrackerCounts = TrackerCounts()) {
    private var total = start.total
    private val byApp = start.byApp.toMutableMap()
    private val recent = ArrayDeque(start.recent)

    /** When each app and name was last counted. */
    private val counted = object : LinkedHashMap<Pair<String, String>, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<Pair<String, String>, Long>) = size > MAX_REMEMBERED
    }

    /** True if this changed the counts. */
    @Synchronized
    fun record(lookup: BlockedLookup): Boolean {
        val key = lookup.packageName to lookup.domain
        val last = counted[key]
        if (last != null && lookup.time - last in 0 until REPEAT_MS) return false
        counted[key] = lookup.time
        total++
        byApp.merge(lookup.packageName, 1L, Long::plus)
        recent.removeAll { it.packageName == lookup.packageName && it.domain == lookup.domain }
        recent.addFirst(lookup)
        while (recent.size > MAX_RECENT) recent.removeLast()
        return true
    }

    @Synchronized
    fun reset() {
        total = 0
        byApp.clear()
        recent.clear()
        counted.clear()
    }

    @Synchronized
    fun snapshot() = TrackerCounts(total, byApp.toMap(), recent.toList())

    companion object {
        const val REPEAT_MS = 2_000L
        const val MAX_RECENT = 50
        private const val MAX_REMEMBERED = 512

        /** One line for each value, tab-separated. */
        fun format(counts: TrackerCounts): String = buildString {
            append("T\t").append(counts.total).append('\n')
            counts.byApp.forEach { (app, count) -> append("A\t").append(app).append('\t').append(count).append('\n') }
            counts.recent.forEach {
                append("R\t").append(it.time).append('\t').append(it.packageName).append('\t').append(it.domain).append('\n')
            }
        }

        /** Lines that cannot be read are left out. */
        fun parse(text: String): TrackerCounts {
            var total = 0L
            val byApp = mutableMapOf<String, Long>()
            val recent = mutableListOf<BlockedLookup>()
            text.lineSequence().map { it.split('\t') }.forEach { parts ->
                when {
                    parts.size == 2 && parts[0] == "T" -> total = parts[1].toLongOrNull() ?: 0
                    parts.size == 3 && parts[0] == "A" -> parts[2].toLongOrNull()?.let { byApp[parts[1]] = it }
                    parts.size == 4 && parts[0] == "R" ->
                        parts[1].toLongOrNull()?.let { recent += BlockedLookup(it, parts[2], parts[3]) }
                }
            }
            return TrackerCounts(total, byApp, recent)
        }
    }
}
