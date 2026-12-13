package net.openconnect_vpn.android.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

/** Says where a ticked app's traffic goes. */
@Composable
fun RouteBadge(direct: Boolean, modifier: Modifier = Modifier) {
    val colors = AppTheme.statusColors
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = if (direct) colors.warningContainer else colors.connectedContainer,
        contentColor = if (direct) colors.onWarningContainer else colors.onConnectedContainer,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(if (direct) R.string.per_app_route_direct else R.string.per_app_route_vpn),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@AppPreviews
@Composable
private fun RouteBadgePreview() {
    AppTheme {
        Surface { RouteBadge(direct = true, modifier = Modifier.padding(16.dp)) }
    }
}
