package net.openconnect_vpn.android.ui.prompt

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.data.CertificateResponder
import net.openconnect_vpn.android.data.Prompt
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

/** The server's certificate could not be verified. Dismissing it says no. */
@Composable
fun CertificateDialog(prompt: Prompt.Certificate, modifier: Modifier = Modifier) {
    val responder = prompt.responder
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        modifier = modifier,
        onDismissRequest = responder::reject,
        icon = {
            Icon(painterResource(R.drawable.ic_error), null, tint = MaterialTheme.colorScheme.error)
        },
        title = { Text(stringResource(R.string.cert_warning_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.cert_warning_body, prompt.host, prompt.reason))
                Text(prompt.sha1, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                TextButton(
                    onClick = {
                        scope.launch {
                            clipboard.setClipEntry(ClipData.newPlainText("SHA1", prompt.sha1).toClipEntry())
                        }
                    },
                ) {
                    Icon(painterResource(R.drawable.ic_content_copy), null)
                    Text(stringResource(R.string.copy_fingerprint))
                }
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                TextButton(onClick = responder::acceptOnce) {
                    Text(stringResource(R.string.cert_warning_just_once))
                }
                TextButton(onClick = responder::acceptAlways) {
                    Text(stringResource(R.string.cert_warning_always_connect))
                }
                TextButton(onClick = responder::reject) { Text(stringResource(R.string.cert_do_not_connect)) }
            }
        },
    )
}

@AppPreviews
@Composable
private fun CertificateDialogPreview() {
    AppTheme {
        CertificateDialog(
            Prompt.Certificate(
                "vpn.example.com",
                "signer not found",
                "c8e8a9ba3daf51c2b92b23ad2746d5fab52ba054",
                object : CertificateResponder {
                    override fun reject() = Unit
                    override fun acceptOnce() = Unit
                    override fun acceptAlways() = Unit
                },
            ),
        )
    }
}
