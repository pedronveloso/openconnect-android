package net.openconnect_vpn.android.ui.apps

import net.openconnect_vpn.android.data.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppsUiStateTest {
    private val wechat = AppInfo("com.tencent.mm", "WeChat")
    private val tiktok = AppInfo("com.zhiliaoapp.musically", "TikTok")
    private val mail = AppInfo("com.example.mail", "Mail")
    private val miui = AppInfo("com.miui.browser", "Browser", system = true)

    private val state = AppsUiState(loading = false, apps = listOf(miui, mail, tiktok, wechat))

    @Test
    fun aStoredListIsNotTickedWhileEverythingUsesTheVpn() {
        val all = state.copy(stored = setOf(mail.packageName))

        assertTrue(all.selected.isEmpty())
        assertEquals(setOf(mail.packageName), all.withMode(SplitMode.Exclude).selected)
    }

    @Test
    fun tickingInAllModeSendsThatAppDirect() {
        val next = state.copy(stored = setOf(mail.packageName)).toggle(wechat.packageName)

        assertEquals(SplitMode.Exclude, next.mode)
        assertEquals(setOf(wechat.packageName), next.selected)
    }

    @Test
    fun rowsStayPutWhenTickedAndMoveUpAfterABulkChange() {
        val ticked = state.withMode(SplitMode.Exclude).toggle(wechat.packageName)
        assertTrue(ticked.selectedRows.isEmpty())

        val added = ticked.addToSelection(setOf(mail.packageName))
        assertEquals(listOf(mail, wechat), added.selectedRows)
        assertEquals(listOf(tiktok), added.otherRows)
    }

    @Test
    fun systemAppsAreHiddenUnlessAskedForOrSelected() {
        assertFalse(miui in state.otherRows)
        assertTrue(miui in state.copy(showSystem = true).otherRows)
        assertEquals(listOf(miui), state.replaceSelection(setOf(miui.packageName)).selectedRows)
    }

    @Test
    fun searchMatchesNamesAndPackages() {
        assertEquals(listOf(wechat), state.copy(query = "tencent").otherRows)
        assertEquals(listOf(mail), state.copy(query = " mail ").otherRows)
    }

    @Test
    fun knowsWhetherThereAreChineseApps() {
        assertTrue(state.hasChineseApps)
        // a system app counts, as the review offers it too
        assertTrue(state.copy(apps = listOf(mail, miui)).hasChineseApps)
        assertFalse(state.copy(apps = listOf(mail)).hasChineseApps)
        assertFalse(AppsUiState().hasChineseApps)
    }

    @Test
    fun chineseReviewTicksOnlyDomesticAppsTheUserInstalled() {
        val review = state.reviewChineseApps()

        assertEquals(listOf(miui, tiktok, wechat), review.apps)
        assertEquals(setOf(wechat.packageName), review.ticked)
    }

    @Test
    fun chineseReviewLeavesOutWhatIsAlreadySelected() {
        val review = state.replaceSelection(setOf(wechat.packageName)).reviewChineseApps()

        assertEquals(listOf(miui, tiktok), review.apps)
    }

    @Test
    fun localNetworkReviewMatchesExactPackageNamesAndTicksAvailableApps() {
        val localApps = listOf(
            AppInfo("org.localsend.localsend_app", "LocalSend"),
            AppInfo("org.kde.kdeconnect_tp", "KDE Connect"),
            AppInfo("slowscript.warpinator", "Warpinator"),
            AppInfo("com.ismartcoding.plain", "PlainApp"),
            AppInfo("com.google.android.captiveportallogin", "Captive Portal Login"),
        )
        val similar = AppInfo("org.localsend.localsend_app.debug", "LocalSend debug")
        val available = state.copy(apps = localApps + similar + mail)
        val review = available.reviewLocalNetworkApps()

        assertEquals(Review.Source.LocalNetworkApps, review.source)
        assertEquals(localApps, review.apps)
        assertEquals(localApps.map { it.packageName }.toSet(), review.ticked)
        assertTrue(available.copy(apps = listOf(similar, mail)).localNetworkCandidates.isEmpty())

        val added = available.addToSelection(review.ticked)
        assertEquals(SplitMode.Exclude, added.mode)
        assertEquals(review.ticked, added.selected)
        assertTrue(added.localNetworkCandidates.isEmpty())
    }

    @Test
    fun localNetworkReviewAppendsToCurrentExclusions() {
        val localSend = AppInfo("org.localsend.localsend_app", "LocalSend")
        val kde = AppInfo("org.kde.kdeconnect_tp", "KDE Connect")
        val excluded = setOf(kde.packageName, mail.packageName)
        val available = state.copy(live = true, apps = listOf(localSend, kde, mail))
            .replaceSelection(excluded)
            .copy(originalMode = SplitMode.Exclude, original = excluded)
        val review = available.reviewLocalNetworkApps()

        assertEquals(listOf(localSend), review.apps)
        assertFalse(available.canApply)
        val added = available.addToSelection(review.ticked)
        assertEquals(excluded + localSend.packageName, added.selected)
        assertTrue(added.canApply)
        assertTrue(available.withMode(SplitMode.Include).localNetworkCandidates.isEmpty())
    }

    @Test
    fun importCountsWhatIsNotInstalled() {
        val review = state.reviewImport(setOf(mail.packageName, "com.gone", "com.also.gone"))

        assertEquals(listOf(mail), review.apps)
        assertEquals(2, review.notInstalled)
    }

    @Test
    fun applyNeedsAConnectionAndAChange() {
        val live = state.copy(live = true)

        assertFalse(live.canApply)
        assertTrue(live.toggle(mail.packageName).canApply)
        assertFalse(state.toggle(mail.packageName).canApply)
    }

    @Test
    fun anEmptyOnlySelectedListCannotBeApplied() {
        val include = state.copy(live = true).withMode(SplitMode.Include)

        assertFalse(include.canApply)
        assertFalse(include.copy(stored = setOf("com.gone")).canApply)
        assertTrue(include.toggle(mail.packageName).canApply)
    }
}
