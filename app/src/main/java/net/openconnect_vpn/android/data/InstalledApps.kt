package net.openconnect_vpn.android.data

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.runtime.Immutable

/** An installed app that can use the network. */
@Immutable
data class AppInfo(
    val packageName: String,
    val label: String,
    /** Shipped with the system and never updated. */
    val system: Boolean = false,
)

object InstalledApps {
    /** Slow: call off the main thread. This app itself is left out. */
    fun load(context: Context): List<AppInfo> {
        val packages = context.packageManager
        return packages.getInstalledApplications(0)
            .filter {
                it.packageName != context.packageName &&
                    packages.checkPermission(Manifest.permission.INTERNET, it.packageName) ==
                    PackageManager.PERMISSION_GRANTED
            }
            .map {
                AppInfo(
                    packageName = it.packageName,
                    label = it.loadLabel(packages).toString(),
                    system = it.flags and ApplicationInfo.FLAG_SYSTEM != 0 &&
                        it.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP == 0,
                )
            }
            .sortedBy { it.label.lowercase() }
    }
}
