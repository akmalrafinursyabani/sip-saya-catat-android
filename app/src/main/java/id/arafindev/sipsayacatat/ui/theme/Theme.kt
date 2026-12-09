package id.arafindev.sipsayacatat.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

val SipSayaCatatLightColorScheme = lightColorScheme(
    primary = SoftGreenPrimaryLight,
    onPrimary = SoftGreenOnPrimaryLight,
    primaryContainer = SoftGreenPrimaryContainerLight,
    onPrimaryContainer = SoftGreenOnPrimaryContainerLight,
    secondary = SoftGreenSecondaryLight,
    onSecondary = SoftGreenOnSecondaryLight,
    secondaryContainer = SoftGreenSecondaryContainerLight,
    onSecondaryContainer = SoftGreenOnSecondaryContainerLight,
    tertiary = SoftGreenTertiaryLight,
    onTertiary = SoftGreenOnTertiaryLight,
    tertiaryContainer = SoftGreenTertiaryContainerLight,
    onTertiaryContainer = SoftGreenOnTertiaryContainerLight,
    background = SoftGreenBackgroundLight,
    onBackground = SoftGreenOnBackgroundLight,
    surface = SoftGreenSurfaceLight,
    onSurface = SoftGreenOnSurfaceLight,
    surfaceVariant = SoftGreenSurfaceVariantLight,
    onSurfaceVariant = SoftGreenOnSurfaceVariantLight,
    outline = SoftGreenOutlineLight,
    outlineVariant = SoftGreenOutlineVariantLight,
    error = SoftGreenErrorLight,
    onError = SoftGreenOnErrorLight,
    errorContainer = SoftGreenErrorContainerLight,
    onErrorContainer = SoftGreenOnErrorContainerLight
)

val SipSayaCatatDarkColorScheme = darkColorScheme(
    primary = SoftGreenPrimaryDark,
    onPrimary = SoftGreenOnPrimaryDark,
    primaryContainer = SoftGreenPrimaryContainerDark,
    onPrimaryContainer = SoftGreenOnPrimaryContainerDark,
    secondary = SoftGreenSecondaryDark,
    onSecondary = SoftGreenOnSecondaryDark,
    secondaryContainer = SoftGreenSecondaryContainerDark,
    onSecondaryContainer = SoftGreenOnSecondaryContainerDark,
    tertiary = SoftGreenTertiaryDark,
    onTertiary = SoftGreenOnTertiaryDark,
    tertiaryContainer = SoftGreenTertiaryContainerDark,
    onTertiaryContainer = SoftGreenOnTertiaryContainerDark,
    background = SoftGreenBackgroundDark,
    onBackground = SoftGreenOnBackgroundDark,
    surface = SoftGreenSurfaceDark,
    onSurface = SoftGreenOnSurfaceDark,
    surfaceVariant = SoftGreenSurfaceVariantDark,
    onSurfaceVariant = SoftGreenOnSurfaceVariantDark,
    outline = SoftGreenOutlineDark,
    outlineVariant = SoftGreenOutlineVariantDark,
    error = SoftGreenErrorDark,
    onError = SoftGreenOnErrorDark,
    errorContainer = SoftGreenErrorContainerDark,
    onErrorContainer = SoftGreenOnErrorContainerDark
)

@Composable
fun SipSayaCatatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Disabled by default so our WCAG 2.1 AA Soft Green brand palette always applies
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> SipSayaCatatDarkColorScheme
        else -> SipSayaCatatLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SipSayaCatatTypography,
        content = content
    )
}
