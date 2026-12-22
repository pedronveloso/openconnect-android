package net.openconnect_vpn.android.ui.direct

import net.openconnect_vpn.android.data.Cidr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SitesUiStateTest {
    private fun typed(text: String, own: List<String> = emptyList()) = SitesUiState(own = own, input = text)

    @Test
    fun theListIsTheSitesInTheOrderAdded() {
        val state = SitesUiState(own = listOf("www.baidu.com", "a.cn"))

        assertEquals(listOf("www.baidu.com", "a.cn"), state.rows.map { it.host })
    }

    @Test
    fun aSiteThatShipsWithTheAppHasItsName() {
        val rows = SitesUiState(own = listOf("www.baidu.com", "a.cn")).rows

        assertEquals("Baidu", rows[0].name)
        assertNull(rows[1].name)
    }

    @Test
    fun addressesAreCountedPerSiteInUse() {
        val addresses = mapOf(
            "www.baidu.com" to listOf(Cidr("110.242.68.4", 32), Cidr("110.242.68.3", 32)),
            "m.taobao.com" to listOf(Cidr("155.102.4.43", 32)),
        )
        val state = SitesUiState(own = listOf("www.baidu.com", "m.taobao.com"), addresses = addresses)
        assertEquals(3, state.addressCount)

        val off = state.copy(off = setOf("www.baidu.com"))
        assertEquals(2, off.rows.size)
        assertFalse(off.rows.first().active)
        assertEquals(1, off.addressCount)
    }

    @Test
    fun aTypedAddressIsTurnedIntoAHostname() {
        val state = typed(" https://Baidu.com/s?q=1 ")

        assertEquals(InputKind.New, state.inputKind)
        assertEquals(listOf("baidu.com"), state.newHosts)
        assertEquals("baidu.com", state.preview)
    }

    @Test
    fun aPlainNameNeedsNoPreview() {
        assertNull(typed("baidu.com").preview)
    }

    @Test
    fun severalNamesCanBeAddedAtOnce() {
        val state = typed("a.cn, b.cn\nc.cn  a.cn", own = listOf("b.cn"))

        assertEquals(listOf("a.cn", "c.cn"), state.newHosts)
        assertTrue(state.canAdd)
    }

    @Test
    fun aSiteAlreadyListedCannotBeAddedAgain() {
        val state = typed("BAIDU.com", own = listOf("baidu.com"))

        assertEquals(InputKind.Listed, state.inputKind)
        assertFalse(state.canAdd)
    }

    @Test
    fun badInputIsFlaggedAndNotAdded() {
        val state = typed("a.cn not a host")

        assertEquals(InputKind.Invalid, state.inputKind)
        assertTrue(state.inputInvalid)
        assertFalse(state.canAdd)
        assertEquals(InputKind.Empty, typed("  ").inputKind)
    }

    @Test
    fun anAddressCanBeTestedButNotAdded() {
        val state = typed("1.2.3.4")

        assertEquals(InputKind.Address, state.inputKind)
        assertFalse(state.canAdd)
        assertEquals("1.2.3.4", state.testTarget)
    }

    @Test
    fun theBoxTestsOnlyOneThing() {
        assertEquals("baidu.com", typed("https://baidu.com/x").testTarget)
        assertNull(typed("a.cn b.cn").testTarget)
    }

    @Test
    fun aTriedSiteLeavesItsSectionOnceListed() {
        val state = SitesUiState(own = listOf("a.cn"), tried = listOf("a.cn", "b.cn"))

        assertEquals(listOf("b.cn"), state.triedOutside)
    }

    @Test
    fun onlyAConnectedProfileCanTest() {
        assertFalse(SitesUiState().canTest)
        assertTrue(SitesUiState(connected = true).canTest)
        assertFalse(SitesUiState(connected = true, appIsDirect = true).canTest)
    }

    private val covering = SitesUiState(covered = listOf(Cidr("110.242.68.0", 24), Cidr("240e:ff:f100::", 48)))

    @Test
    fun anAddressIsCoveredByTheRangeAroundIt() {
        assertTrue(covering.covers("110.242.68.200"))
        assertTrue(covering.covers("240e:ff:f100:43::20"))
    }

    @Test
    fun anAddressOutsideTheRangesIsNot() {
        assertFalse(covering.covers("45.113.192.102"))
        assertFalse(covering.covers("240e:ff:f101::1"))
        assertFalse(covering.covers("not an address"))
    }
}
