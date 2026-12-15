package net.openconnect_vpn.android.data

/** Apps with device discovery, sharing, or access over the local network. */
object LocalNetworkApps {
    private val packages = setOf(
        "org.localsend.localsend_app", // LocalSend
        "org.kde.kdeconnect_tp", // KDE Connect
        "slowscript.warpinator", // Warpinator
        "com.ismartcoding.plain", // PlainApp
    )

    fun contains(packageName: String): Boolean = packageName in packages
}
