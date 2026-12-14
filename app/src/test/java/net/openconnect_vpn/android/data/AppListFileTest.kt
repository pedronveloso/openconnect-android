package net.openconnect_vpn.android.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppListFileTest {
    @Test
    fun oneSortedPackagePerLine() {
        assertEquals("a.b\nc.d\n", AppListFile.format(setOf("c.d", "a.b")))
    }

    @Test
    fun skipsCommentsBlanksAndJunk() {
        val text = "\uFEFF# my apps\r\n  com.one  \r\n\r\ncom.two # chat\nnot a package\n<html>\ncom.one\n"

        assertEquals(setOf("com.one", "com.two"), AppListFile.parse(text))
    }

    @Test
    fun readsBackWhatItWrote() {
        val packages = setOf("com.tencent.mm", "tv.danmaku.bili")

        assertEquals(packages, AppListFile.parse(AppListFile.format(packages)))
    }
}
