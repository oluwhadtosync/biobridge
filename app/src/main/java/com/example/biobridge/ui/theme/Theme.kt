package com.example.biobridge.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val ClinicalLightColorScheme = lightColorScheme(
    primary = DeepTeal,
    onPrimary = PureWhite,
    primaryContainer = MintWash,
    onPrimaryContainer = ForestEmerald,
    secondary = RoyalCobalt,
    onSecondary = PureWhite,
    secondaryContainer = SkyWash,
    onSecondaryContainer = RoyalCobalt,
    background = AlabasterBg,
    onBackground = CharcoalInk,
    surface = PureWhite,
    onSurface = CharcoalInk,
    surfaceVariant = SoftMist,
    onSurfaceVariant = SlateBody,
    outline = BorderMist,
    error = ClinicalCrimson,
    onError = PureWhite,
    errorContainer = RoseWash,
    onErrorContainer = ClinicalCrimson
)

@Composable
fun BioBridgeTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = AlabasterBg.toArgb()
                window.navigationBarColor = PureWhite.toArgb()
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = true
                    isAppearanceLightNavigationBars = true
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = ClinicalLightColorScheme,
        typography = Typography,
        content = content
    )
}
