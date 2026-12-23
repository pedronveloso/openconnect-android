package net.openconnect_vpn.android.ui.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.data.ChineseApps

/** The inside of the sheet: what was found, to be checked before it is taken. */
@Composable
fun ReviewContent(
    review: Review,
    onToggle: (String) -> Unit,
    onConfirm: (replace: Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = review.ticked.size
    Column(modifier) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text(
                stringResource(
                    when (review.source) {
                        Review.Source.ChineseApps -> R.string.apps_review_chinese
                        Review.Source.LocalNetworkApps -> R.string.apps_review_local_network
                        Review.Source.Import -> R.string.apps_review_import
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                pluralStringResource(R.plurals.apps_review_count, review.apps.size, count, review.apps.size),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (review.source == Review.Source.LocalNetworkApps) {
                Text(
                    stringResource(R.string.apps_review_local_network_summary),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (review.notInstalled > 0) {
                Text(
                    pluralStringResource(R.plurals.apps_not_installed, review.notInstalled, review.notInstalled),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(review.apps, key = { it.packageName }) { app ->
                val global = review.source == Review.Source.ChineseApps &&
                    ChineseApps.kindOf(app.packageName) == ChineseApps.Kind.Global
                val note = when {
                    global -> R.string.apps_global
                    app.system -> R.string.apps_system
                    else -> null
                }
                AppRow(
                    app = app,
                    checked = app.packageName in review.ticked,
                    onToggle = { onToggle(app.packageName) },
                    content = note?.let {
                        { Text(stringResource(it), style = MaterialTheme.typography.labelSmall) }
                    },
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            if (review.source == Review.Source.Import) {
                TextButton(onClick = { onConfirm(true) }, enabled = count > 0) {
                    Text(stringResource(R.string.apps_replace))
                }
            }
            Button(onClick = { onConfirm(false) }, enabled = count > 0) {
                Text(stringResource(R.string.apps_add, count))
            }
        }
    }
}
