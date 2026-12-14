package net.openconnect_vpn.android.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ChineseAppsTest {
    @Test
    fun domesticServices() {
        listOf("com.tencent.mm", "com.eg.android.AlipayGphone", "com.taobao.taobao", "com.ss.android.ugc.aweme", "cn.gov.tax.its")
            .forEach { assertEquals(it, ChineseApps.Kind.Domestic, ChineseApps.kindOf(it)) }
    }

    @Test
    fun globalAppsWinOverTheDomesticPrefixTheySitUnder() {
        listOf("com.zhiliaoapp.musically", "com.einnovation.temu", "com.alibaba.aliexpresshd", "com.tencent.ig", "cn.wps.moffice_eng")
            .forEach { assertEquals(it, ChineseApps.Kind.Global, ChineseApps.kindOf(it)) }
    }

    @Test
    fun lookAlikesDoNotMatch() {
        listOf("com.jdoe.app", "com.tencentfake.mm", "com.sinatra.player", "com.alien.game", "com.mxtech.videoplayer", "com.google.android.gm")
            .forEach { assertEquals(it, null, ChineseApps.kindOf(it)) }
    }
}
