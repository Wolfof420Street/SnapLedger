/*
 * Copyright (c) 2026 Bill Odida
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package com.wolf.snapledger

import androidx.compose.ui.graphics.Color
import com.wolf.snapledger.designsystem.theme.SnapDarkColorScheme
import com.wolf.snapledger.designsystem.theme.SnapDarkStatusColors
import com.wolf.snapledger.designsystem.theme.SnapLightColorScheme
import com.wolf.snapledger.designsystem.theme.SnapLightStatusColors
import com.wolf.snapledger.designsystem.theme.SnapStatusColors
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue

class ThemeContrastTest {
    @Test
    fun when_checking_light_theme_container_pairs_then_all_meet_wcag_aa() {
        // Given
        val pairs = buildColorPairs(SnapLightColorScheme, SnapLightStatusColors)

        // When / Then
        assertAllMeetWcagAa("Light", pairs)
    }

    @Test
    fun when_checking_dark_theme_container_pairs_then_all_meet_wcag_aa() {
        // Given
        val pairs = buildColorPairs(SnapDarkColorScheme, SnapDarkStatusColors)

        // When / Then
        assertAllMeetWcagAa("Dark", pairs)
    }

    private fun buildColorPairs(
        scheme: androidx.compose.material3.ColorScheme,
        status: SnapStatusColors,
    ): List<Triple<String, Color, Color>> =
        listOf(
            Triple("onPrimary/primary", scheme.onPrimary, scheme.primary),
            Triple("onPrimaryContainer/primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer),
            Triple("onSecondaryContainer/secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer),
            Triple("onTertiaryContainer/tertiaryContainer", scheme.onTertiaryContainer, scheme.tertiaryContainer),
            Triple("onErrorContainer/errorContainer", scheme.onErrorContainer, scheme.errorContainer),
            Triple("onBackground/background", scheme.onBackground, scheme.background),
            Triple("onSurface/surface", scheme.onSurface, scheme.surface),
            Triple("onSurfaceVariant/surfaceVariant", scheme.onSurfaceVariant, scheme.surfaceVariant),
            Triple("onSyncedContainer/syncedContainer", status.onSyncedContainer, status.syncedContainer),
            Triple("onPendingContainer/pendingContainer", status.onPendingContainer, status.pendingContainer),
            Triple("onLocalOnlyContainer/localOnlyContainer", status.onLocalOnlyContainer, status.localOnlyContainer),
        )

    private fun assertAllMeetWcagAa(
        themeName: String,
        pairs: List<Triple<String, Color, Color>>,
    ) {
        pairs.forEach { (label, foreground, background) ->
            val ratio = contrastRatio(foreground, background)
            assertTrue(
                ratio >= WCAG_AA_MINIMUM,
                "$themeName theme pair '$label' has contrast $ratio (expected >= $WCAG_AA_MINIMUM)",
            )
        }
    }

    private fun contrastRatio(
        foreground: Color,
        background: Color,
    ): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        val r = linearize(color.red.toDouble())
        val g = linearize(color.green.toDouble())
        val b = linearize(color.blue.toDouble())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearize(channel: Double): Double =
        if (channel <= 0.03928) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)

    companion object {
        private const val WCAG_AA_MINIMUM = 4.5
    }
}
