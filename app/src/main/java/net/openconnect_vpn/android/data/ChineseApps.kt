package net.openconnect_vpn.android.data

/**
 * Apps from Chinese companies, told apart by package name. It is a hand-written
 * list, so it cannot know every one.
 */
object ChineseApps {
    enum class Kind {
        /** A service used from or about China: better reached without the VPN. */
        Domestic,

        /** Chinese-owned but made for everywhere, so not an obvious one to send direct. */
        Global,
    }

    fun kindOf(packageName: String): Kind? = when {
        global.any { packageName.isOrIsUnder(it) } -> Kind.Global
        domestic.any { packageName.isOrIsUnder(it) } -> Kind.Domestic
        else -> null
    }

    /** Whole segments only: "com.jd" must not take "com.jdoe". */
    private fun String.isOrIsUnder(prefix: String) = this == prefix || startsWith("$prefix.")

    private val global = listOf(
        "cn.wps",
        "com.HoYoverse",
        "com.UCMobile.intl",
        "com.alibaba.aliexpresshd",
        "com.alibaba.intl",
        "com.bytedance.larksuite",
        "com.dji",
        "com.einnovation.temu",
        "com.huawei.health",
        "com.larksuite",
        "com.lemon.lemon8",
        "com.lemon.lvoverseas",
        "com.miHoYo",
        "com.ss.android.lark",
        "com.ss.android.ugc.trill",
        "com.tencent.ig",
        "com.tencent.iglite",
        "com.tplink",
        "com.xiaomi.smarthome",
        "com.xiaomi.wearable",
        "com.zhiliaoapp.musically",
        "com.zzkko",
        "dji",
    )

    private val domestic = listOf(
        // reverse domains under China's own country code
        "cn",
        // Tencent, Alibaba and Ant
        "com.tencent", "com.qq", "com.alibaba", "com.alipay", "com.eg.android.AlipayGphone", "com.taobao",
        "com.tmall", "com.wudaokou", "com.cainiao", "com.amap", "com.autonavi", "com.UCMobile",
        // search, social, video and audio
        "com.baidu", "com.sina", "com.weibo", "com.zhihu", "com.xingin", "com.ss.android", "com.bytedance",
        "com.smile.gifmaker", "com.kuaishou", "com.kwai", "tv.danmaku.bili", "com.bilibili", "com.youku",
        "com.qiyi", "com.sohu", "com.netease", "com.ximalaya", "com.kugou", "com.duowan", "air.tv.douyu",
        "com.immomo", "com.p1.mobile", "com.yy", "com.meitu", "com.mt.mtxx",
        // shopping, food, travel and everyday services
        "com.jingdong", "com.jd", "com.xunmeng", "com.sankuai", "com.dianping", "me.ele", "ctrip.android",
        "com.Qunar", "com.tongcheng", "com.sdu.didi", "com.MobileTicket", "com.sf.activity", "com.hpbr",
        "com.wuba", "com.ganji", "com.anjuke", "com.lianjia", "com.moji",
        // banks and carriers
        "com.unionpay", "com.icbc", "com.chinamworld", "com.ccb", "cmb.pb", "com.android.bankabc",
        "com.chinamobile", "com.greenpoint.android.mm10086", "com.sinovatech", "com.ct.client",
        // tools and device makers
        "com.qihoo", "com.qihoo360", "com.iflytek", "com.xunlei", "com.huawei", "com.hihonor", "com.xiaomi",
        "com.miui", "com.oppo", "com.coloros", "com.heytap", "com.vivo", "com.iqoo", "com.meizu",
    )
}
