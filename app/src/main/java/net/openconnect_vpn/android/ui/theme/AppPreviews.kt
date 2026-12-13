package net.openconnect_vpn.android.ui.theme

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview

/** Every preview in the app renders in light, dark and with large text. */
@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large text", showBackground = true, fontScale = 1.5f)
annotation class AppPreviews
