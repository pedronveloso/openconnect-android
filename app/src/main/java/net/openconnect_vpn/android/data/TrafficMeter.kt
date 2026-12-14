package net.openconnect_vpn.android.data

import org.infradead.libopenconnect.LibOpenConnect.VPNStats

/** Bytes per second. */
data class Rates(val rx: Long = 0, val tx: Long = 0)

/**
 * Turns the service's traffic totals into speeds.
 *
 * The service hands out the same object until new totals arrive. The one it has
 * when the meter starts can be minutes old, so speeds are measured from the
 * first fresh one.
 */
class TrafficMeter {
    private var stale: VPNStats? = null
    private var previous: VPNStats? = null
    private var previousMillis = 0L
    private var rates = Rates()

    fun rates(stats: VPNStats, nowMillis: Long): Rates {
        if (stale == null) {
            stale = stats
        }
        val before = previous
        val elapsed = nowMillis - previousMillis
        if (stats === stale || stats === before || (before != null && elapsed < MIN_INTERVAL_MILLIS)) {
            return rates
        }
        if (before != null) {
            rates = Rates(
                perSecond(stats.rxBytes - before.rxBytes, elapsed),
                perSecond(stats.txBytes - before.txBytes, elapsed),
            )
        }
        previous = stats
        previousMillis = nowMillis
        return rates
    }

    /* the counters start over on a new session */
    private fun perSecond(bytes: Long, millis: Long) = bytes.coerceAtLeast(0) * 1000 / millis

    private companion object {
        const val MIN_INTERVAL_MILLIS = 500L
    }
}
