package net.openconnect_vpn.android.ui.direct

import net.openconnect_vpn.android.data.RouteProbe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProbeBoardTest {
    private fun result(host: String, outcome: RouteProbe.Outcome = RouteProbe.Outcome.Direct) =
        RouteProbe.Result(host, "1.2.3.4", "10.0.0.2", outcome)

    @Test
    fun aSiteStartsNotTried() {
        assertEquals(Probe.Idle, ProbeBoard().state("a.com").value)
    }

    @Test
    fun startingSitesChangesOnlyThoseSites() {
        val board = ProbeBoard()
        board.start(listOf("a.com", "b.com"))

        assertEquals(Probe.Testing, board.state("a.com").value)
        assertEquals(Probe.Testing, board.state("b.com").value)
        assertEquals(Probe.Idle, board.state("c.com").value)
        assertEquals(2, board.running)
    }

    @Test
    fun aResultLandsOnItsOwnSiteWhateverTheOrder() {
        val board = ProbeBoard()
        board.start(listOf("a.com", "b.com"))
        board.finish(result("b.com"))

        assertEquals(Probe.Testing, board.state("a.com").value)
        assertEquals(Probe.Done(result("b.com")), board.state("b.com").value)
        assertEquals(1, board.running)
        assertFalse(board.isTesting("b.com"))
        assertTrue(board.isTesting("a.com"))
    }

    @Test
    fun testingASiteAgainReplacesItsOldResult() {
        val board = ProbeBoard()
        board.finish(result("a.com", RouteProbe.Outcome.Vpn))
        board.start(listOf("a.com"))
        assertEquals(Probe.Testing, board.state("a.com").value)
        board.finish(result("a.com", RouteProbe.Outcome.Direct))

        assertEquals(RouteProbe.Outcome.Direct, (board.state("a.com").value as Probe.Done).result.outcome)
    }

    @Test
    fun doneListsOnlyTheFinishedSitesAsked() {
        val board = ProbeBoard()
        board.start(listOf("a.com", "b.com"))
        board.finish(result("a.com"))

        assertEquals(listOf("a.com"), board.done(listOf("a.com", "b.com", "c.com")).map { it.destination })
    }

    @Test
    fun customSitesAreNewestFirstAndListedOnce() {
        val sites = emptyList<String>().withCustom("a.com").withCustom("b.com").withCustom("a.com")

        assertEquals(listOf("a.com", "b.com"), sites)
    }
}
