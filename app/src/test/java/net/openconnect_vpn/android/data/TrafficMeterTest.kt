package net.openconnect_vpn.android.data

import org.infradead.libopenconnect.LibOpenConnect.VPNStats
import org.junit.Assert.assertEquals
import org.junit.Test

class TrafficMeterTest {
    private val meter = TrafficMeter()

    private fun stats(rx: Long, tx: Long = 0) = VPNStats().also {
        it.rxBytes = rx
        it.txBytes = tx
    }

    /** What the service has on hand when a screen attaches may be minutes old. */
    @Test
    fun theStaleSampleAndTheFirstFreshOneShowNoSpeed() {
        val cached = stats(5_000)
        assertEquals(Rates(), meter.rates(cached, 0))
        assertEquals(Rates(), meter.rates(cached, 500))
        assertEquals(Rates(), meter.rates(stats(900_000), 1_000))
        assertEquals(Rates(1_000, 200), meter.rates(stats(901_000, 200), 2_000))
    }

    @Test
    fun speedIsPerSecondOfElapsedTime() {
        meter.rates(stats(0), 0)
        meter.rates(stats(0), 1_000)
        assertEquals(Rates(1_000, 0), meter.rates(stats(3_000), 4_000))
    }

    @Test
    fun samplesCloseTogetherDoNotDistortTheSpeed() {
        meter.rates(stats(0), 0)
        meter.rates(stats(0), 1_000)
        meter.rates(stats(1_000), 2_000)
        assertEquals(Rates(1_000, 0), meter.rates(stats(1_001), 2_010))
        assertEquals(Rates(1_000, 0), meter.rates(stats(2_000), 3_000))
    }

    @Test
    fun anIdleLinkAndAResetCounterReadZero() {
        meter.rates(stats(0), 0)
        meter.rates(stats(5_000), 1_000)
        assertEquals(Rates(), meter.rates(stats(5_000), 2_000))
        assertEquals(Rates(), meter.rates(stats(10), 3_000))
    }
}
