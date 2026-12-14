package net.openconnect_vpn.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.preference.PreferenceManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import net.openconnect_vpn.android.core.OpenVpnService
import net.openconnect_vpn.android.ui.AppNavigation
import net.openconnect_vpn.android.ui.home.HomeViewModel
import net.openconnect_vpn.android.ui.theme.AppTheme

/** The app's one screen host. Other screens move in here as they are rebuilt. */
class MainActivity : ComponentActivity() {
    private val home: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { AppNavigation(home) } }
        if (savedInstanceState == null) {
            requestNotificationPermission()
        }
    }

    override fun onResume() {
        super.onResume()
        // the other screens may have changed the profiles
        home.profiles.refresh()
        home.vpn.attach(this)
    }

    override fun onPause() {
        home.vpn.detach()
        super.onPause()
    }

    /** The connection notification is on by default, so ask as soon as we open. */
    private fun requestNotificationPermission() {
        val wanted = PreferenceManager.getDefaultSharedPreferences(this)
            .getBoolean(OpenVpnService.PREF_STATUS_NOTIFICATION, true)
        if (wanted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
    }
}
