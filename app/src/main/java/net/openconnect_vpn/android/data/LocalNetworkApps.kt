package net.openconnect_vpn.android.data

/** Apps with device discovery, sharing, or access over the local network, or a login on its gateway. */
object LocalNetworkApps {
    private val packages = setOf(
        "org.localsend.localsend_app", // LocalSend
        "org.kde.kdeconnect_tp", // KDE Connect
        "slowscript.warpinator", // Warpinator
        "com.ismartcoding.plain", // PlainApp
        "com.google.android.captiveportallogin", // Captive Portal Login (Wi-Fi sign-in pages)
    )

    fun contains(packageName: String): Boolean = packageName in packages
}
