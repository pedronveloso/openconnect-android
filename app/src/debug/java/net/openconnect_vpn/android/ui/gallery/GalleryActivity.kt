package net.openconnect_vpn.android.ui.gallery

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.res.colorResource
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.ui.components.EmptyState
import net.openconnect_vpn.android.ui.components.NavigationRow
import net.openconnect_vpn.android.ui.components.RouteBadge
import net.openconnect_vpn.android.ui.components.SectionCard
import net.openconnect_vpn.android.ui.components.SwitchRow
import net.openconnect_vpn.android.ui.home.ConnectionUiState
import net.openconnect_vpn.android.ui.home.StatusCard
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

/** Debug builds only: the design system on one scrolling screen. "--ei page N" picks the page. */
class GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val page = intent.getIntExtra("page", 0)
        setContent { AppTheme { Gallery(page) } }
    }
}

@Composable
private fun Gallery(page: Int, modifier: Modifier = Modifier) {
    Scaffold(modifier.fillMaxSize()) { insets ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(insets),
        ) {
            val states = listOf(
                ConnectionUiState.Disconnected("Work"),
                ConnectionUiState.Connecting("Work", "Authenticating"),
                ConnectionUiState.Connected(
                    "Work", "01:23:45", "20.6 MB", "3.1 MB", "1.2 Mbit/s", "84 kbit/s",
                    "vpn.example.com", "10.8.0.14",
                ),
                ConnectionUiState.Failed("Work", "Error connecting to host."),
            )
            if (page == 0) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier
                                .size(72.dp)
                                .background(colorResource(R.color.ic_launcher_background), CircleShape),
                            contentScale = object : ContentScale {
                                override fun computeScaleFactor(srcSize: Size, dstSize: Size) =
                                    ContentScale.Fit.computeScaleFactor(srcSize, dstSize).let { ScaleFactor(it.scaleX * 1.5f, it.scaleY * 1.5f) }
                            },
                        )
                        Text("OpenConnect", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 16.dp))
                    }
                }
                items(2) { StatusCard(states[it], {}, {}, {}) }
                item {
                    SectionCard(title = "Rows") {
                        NavigationRow(title = "Apps", supportingText = "3 apps direct", icon = R.drawable.ic_shield, onClick = {})
                        SwitchRow(title = "Use DTLS", supportingText = "Connect over UDP", checked = true, onCheckedChange = {})
                    }
                }
                item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { RouteBadge(true); RouteBadge(false) } }
            } else if (page == 1) {
                items(2) { StatusCard(states[it + 2], {}, {}, {}) }
            } else {
                item { EmptyState(R.drawable.ic_shield, "No profiles yet", "Add your VPN server to get started.", "Add profile", {}) }
            }
        }
    }
}

@AppPreviews
@Composable
private fun GalleryPreview() {
    AppTheme { Gallery(0) }
}
