package net.openconnect_vpn.android.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

/** A row that opens another screen. */
@Composable
fun NavigationRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    @DrawableRes icon: Int? = null,
) {
    ListItem(
        supportingContent = supportingText?.let { { Text(it) } },
        leadingContent = icon?.let { { Icon(painterResource(it), contentDescription = null) } },
        trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
        colors = rowColors(),
        contentPadding = RowContentPadding,
        modifier = modifier.clickable(onClick = onClick),
    ) { Text(title) }
}

/** A row that is one big switch. */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    enabled: Boolean = true,
) {
    ListItem(
        supportingContent = supportingText?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        colors = rowColors(),
        contentPadding = RowContentPadding,
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
    ) { Text(title) }
}

@AppPreviews
@Composable
private fun RowsPreview() {
    AppTheme {
        Surface {
            Column(Modifier.padding(vertical = 8.dp)) {
                NavigationRow(title = "Log", icon = R.drawable.ic_log, onClick = {})
                SwitchRow(title = "Pause when asleep", checked = false, onCheckedChange = {})
                SwitchRow(title = "Unavailable", checked = false, enabled = false, onCheckedChange = {})
            }
        }
    }
}
