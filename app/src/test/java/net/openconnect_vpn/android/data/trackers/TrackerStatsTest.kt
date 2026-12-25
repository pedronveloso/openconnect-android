package net.openconnect_vpn.android.data.trackers

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackerStatsTest {
    @Test
    fun theRecordsOfOneAttemptCountOnce() {
        val stats = TrackerStats()
        stats.record(BlockedLookup(0, "a", "tracker.com"))
        stats.record(BlockedLookup(10, "a", "tracker.com"))
        stats.record(BlockedLookup(10, "b", "tracker.com"))
        stats.record(BlockedLookup(TrackerStats.REPEAT_MS, "a", "tracker.com"))

        val counts = stats.snapshot()
        assertEquals(3, counts.total)
        assertEquals(mapOf("a" to 2L, "b" to 1L), counts.byApp)
        assertEquals(listOf("a", "b"), counts.recent.map { it.packageName })
    }

    @Test
    fun countsSurviveBeingSaved() {
        val stats = TrackerStats()
        stats.record(BlockedLookup(1, "", "tracker.com"))
        stats.record(BlockedLookup(2, "a", "other.com"))

        val counts = stats.snapshot()
        assertEquals(counts, TrackerStats.parse(TrackerStats.format(counts)))
        stats.reset()
        assertEquals(TrackerCounts(), stats.snapshot())
    }

    @Test
    fun onlyTheNewestAreKept() {
        val stats = TrackerStats()
        repeat(TrackerStats.MAX_RECENT + 5) { stats.record(BlockedLookup(it.toLong(), "a", "d$it.com")) }

        assertEquals(TrackerStats.MAX_RECENT, stats.snapshot().recent.size)
        assertEquals("d54.com", stats.snapshot().recent.first().domain)
    }
}
