package net.openconnect_vpn.android.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

/** A titled group of rows. */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = 16.dp, bottom = 8.dp)
                    .semantics { heading() },
            )
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

@AppPreviews
@Composable
private fun SectionCardPreview() {
    AppTheme {
        Surface {
            SectionCard(Modifier.padding(16.dp), title = "Connection") {
                NavigationRow(title = "Apps", supportingText = "3 apps direct", onClick = {})
                SwitchRow(title = "Use DTLS", supportingText = "Connect over UDP", checked = true, onCheckedChange = {})
            }
        }
    }
}
