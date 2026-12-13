package net.openconnect_vpn.android.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

internal val LightColors = lightColorScheme(
    primary = Color(0xFF00677D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB3EBFF),
    onPrimaryContainer = Color(0xFF001F27),
    secondary = Color(0xFF4C626A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFE6F0),
    onSecondaryContainer = Color(0xFF071E25),
    background = Color(0xFFF7FAFC),
    onBackground = Color(0xFF171C1F),
    surface = Color(0xFFF7FAFC),
    onSurface = Color(0xFF171C1F),
    surfaceVariant = Color(0xFFDBE4E8),
    onSurfaceVariant = Color(0xFF40484C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F4F6),
    surfaceContainer = Color(0xFFEBEEF0),
    surfaceContainerHigh = Color(0xFFE5E9EB),
    surfaceContainerHighest = Color(0xFFDFE3E5),
    outline = Color(0xFF70787D),
    outlineVariant = Color(0xFFBFC8CC),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFF59D5F7),
    onPrimary = Color(0xFF003642),
    primaryContainer = Color(0xFF004E5F),
    onPrimaryContainer = Color(0xFFB3EBFF),
    secondary = Color(0xFFB3CAD3),
    onSecondary = Color(0xFF1E333B),
    secondaryContainer = Color(0xFF354A52),
    onSecondaryContainer = Color(0xFFCFE6F0),
    background = Color(0xFF0F1416),
    onBackground = Color(0xFFDFE3E5),
    surface = Color(0xFF0F1416),
    onSurface = Color(0xFFDFE3E5),
    surfaceVariant = Color(0xFF40484C),
    onSurfaceVariant = Color(0xFFBFC8CC),
    surfaceContainerLowest = Color(0xFF0A0F11),
    surfaceContainerLow = Color(0xFF171C1F),
    surfaceContainer = Color(0xFF1B2023),
    surfaceContainerHigh = Color(0xFF252B2D),
    surfaceContainerHighest = Color(0xFF303638),
    outline = Color(0xFF899296),
    outlineVariant = Color(0xFF40484C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

/** Colors Material 3 has no role for. */
@Immutable
data class StatusColors(
    val connected: Color,
    val connectedContainer: Color,
    val onConnectedContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

internal val LightStatusColors = StatusColors(
    connected = Color(0xFF146C43),
    connectedContainer = Color(0xFFB7F1CC),
    onConnectedContainer = Color(0xFF00210F),
    warning = Color(0xFF8A5100),
    warningContainer = Color(0xFFFFDCBE),
    onWarningContainer = Color(0xFF2C1600),
)

internal val DarkStatusColors = StatusColors(
    connected = Color(0xFF7FDAA4),
    connectedContainer = Color(0xFF00522F),
    onConnectedContainer = Color(0xFFB7F1CC),
    warning = Color(0xFFFFB870),
    warningContainer = Color(0xFF693C00),
    onWarningContainer = Color(0xFFFFDCBE),
)
