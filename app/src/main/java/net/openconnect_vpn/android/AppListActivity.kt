package net.openconnect_vpn.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import net.openconnect_vpn.android.ui.apps.AppsRoute
import net.openconnect_vpn.android.ui.theme.AppTheme

/** The split tunnel screen for the profile editor, which is not Compose yet. */
class AppListActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uuid = intent.getStringExtra(EXTRA_PROFILE_UUID)
        if (uuid == null) {
            finish()
            return
        }
        enableEdgeToEdge()
        setContent { AppTheme { AppsRoute(uuid, live = false, onClose = ::finish) } }
    }

    companion object {
        const val EXTRA_PROFILE_UUID = "net.openconnect_vpn.android.profileUUID"
    }
}
