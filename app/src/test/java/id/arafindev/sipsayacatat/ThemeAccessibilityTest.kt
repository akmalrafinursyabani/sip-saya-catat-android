package id.arafindev.sipsayacatat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatDarkColorScheme
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatLightColorScheme
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTypography
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies WCAG 2.1 AA accessibility invariants for our Soft Green Material 3 palette
 * and scalable H1–H3 / Body typography hierarchy.
 */
class ThemeAccessibilityTest {

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = foreground.luminance().toDouble()
        val l2 = background.luminance().toDouble()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun assertWcagAA(label: String, foreground: Color, background: Color) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            "$label contrast ratio was %.2f:1, expected >= 4.5:1 for WCAG 2.1 AA".format(ratio),
            ratio >= 4.5
        )
    }

    @Test
    fun lightColorScheme_meetsWcagAAContrast() {
        val scheme = SipSayaCatatLightColorScheme
        assertWcagAA("Light primary/onPrimary", scheme.onPrimary, scheme.primary)
        assertWcagAA("Light primaryContainer/onPrimaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer)
        assertWcagAA("Light secondary/onSecondary", scheme.onSecondary, scheme.secondary)
        assertWcagAA(
            "Light secondaryContainer/onSecondaryContainer",
            scheme.onSecondaryContainer,
            scheme.secondaryContainer
        )
        assertWcagAA("Light background/onBackground", scheme.onBackground, scheme.background)
        assertWcagAA("Light surface/onSurface", scheme.onSurface, scheme.surface)
        assertWcagAA("Light background/onSurfaceVariant", scheme.onSurfaceVariant, scheme.background)
        assertWcagAA("Light error/onError", scheme.onError, scheme.error)
        assertWcagAA("Light errorContainer/onErrorContainer", scheme.onErrorContainer, scheme.errorContainer)
    }

    @Test
    fun darkColorScheme_meetsWcagAAContrast() {
        val scheme = SipSayaCatatDarkColorScheme
        assertWcagAA("Dark primary/onPrimary", scheme.onPrimary, scheme.primary)
        assertWcagAA("Dark primaryContainer/onPrimaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer)
        assertWcagAA("Dark secondary/onSecondary", scheme.onSecondary, scheme.secondary)
        assertWcagAA(
            "Dark secondaryContainer/onSecondaryContainer",
            scheme.onSecondaryContainer,
            scheme.secondaryContainer
        )
        assertWcagAA("Dark background/onBackground", scheme.onBackground, scheme.background)
        assertWcagAA("Dark surface/onSurface", scheme.onSurface, scheme.surface)
        assertWcagAA("Dark background/onSurfaceVariant", scheme.onSurfaceVariant, scheme.background)
        assertWcagAA("Dark error/onError", scheme.onError, scheme.error)
        assertWcagAA("Dark errorContainer/onErrorContainer", scheme.onErrorContainer, scheme.errorContainer)
    }

    @Test
    fun typographyScale_preservesHeadingHierarchyAndReadableBody() {
        val h1 = SipSayaCatatTypography.headlineLarge.fontSize.value
        val h2 = SipSayaCatatTypography.headlineMedium.fontSize.value
        val h3 = SipSayaCatatTypography.headlineSmall.fontSize.value
        val body = SipSayaCatatTypography.bodyLarge.fontSize.value

        assertTrue("Expected H1 ($h1) > H2 ($h2)", h1 > h2)
        assertTrue("Expected H2 ($h2) > H3 ($h3)", h2 > h3)
        assertTrue("Expected H3 ($h3) > Body ($body)", h3 > body)
        assertTrue("Expected Body ($body sp) >= 16sp for A11y readability", body >= 16f)
    }
}
