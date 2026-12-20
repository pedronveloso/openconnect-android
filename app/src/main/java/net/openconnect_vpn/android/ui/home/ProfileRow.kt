package net.openconnect_vpn.android.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.data.Profile
import net.openconnect_vpn.android.ui.components.RowContentPadding
import net.openconnect_vpn.android.ui.components.rowColors
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

/** Tap to connect; the menu edits or deletes. */
@Composable
fun ProfileRow(
    profile: Profile,
    selected: Boolean,
    canDelete: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    ListItem(
        modifier = modifier.clickable(onClick = onClick),
        colors = rowColors(),
        contentPadding = RowContentPadding,
        supportingContent = {
            Text(listOf(
                profile.serverName.takeUnless { it == profile.server },
                profile.server,
                profile.serverLocation.ifBlank { stringResource(R.string.location_not_provided) },
            ).filterNotNull().joinToString(" · "))
        },
        leadingContent = {
            Icon(
                painterResource(R.drawable.ic_shield),
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            )
        },
        trailingContent = {
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(
                        painterResource(R.drawable.ic_more),
                        stringResource(R.string.profile_options, profile.name),
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.edit)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_edit), contentDescription = null) },
                        onClick = {
                            menu = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
                        enabled = canDelete,
                        onClick = {
                            menu = false
                            onDelete()
                        },
                    )
                }
            }
        },
    ) { Text(profile.name) }
}

@AppPreviews
@Composable
private fun ProfileRowPreview() {
    AppTheme {
        Surface {
            ProfileRow(Profile("1", "Work", "vpn.example.com"), true, true, {}, {}, {})
        }
    }
}
