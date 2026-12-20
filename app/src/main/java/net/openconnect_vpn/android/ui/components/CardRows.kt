package net.openconnect_vpn.android.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

/** The inset of every row in a card, so that all cards line up. */
val RowContentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)

@Composable
internal fun rowColors() = ListItemDefaults.colors(containerColor = Color.Transparent)

/** A line between two groups of rows in one card. */
@Composable
fun CardDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/** A row that is a link: it opens something outside the app. */
@Composable
fun LinkRow(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ListItem(
        colors = rowColors(),
        contentPadding = RowContentPadding,
        modifier = modifier.clickable(onClick = onClick),
    ) { Text(text, color = MaterialTheme.colorScheme.primary) }
}

@AppPreviews
@Composable
private fun CardRowsPreview() {
    AppTheme {
        Surface {
            SectionCard(Modifier.padding(16.dp), title = "Network checks") {
                LinkRow("Check IP and location", onClick = {})
                CardDivider()
                LinkRow("Run speed test", onClick = {})
            }
        }
    }
}
