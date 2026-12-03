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
package com.wolf.snapledger.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val EmeraldLight = Color(0xFF047857)
private val EmeraldLightContainer = Color(0xFFD1FAE5)
private val OnEmeraldLightContainer = Color(0xFF064E3B)

private val EmeraldDark = Color(0xFF34D399)
private val OnEmeraldDark = Color(0xFF022C22)
private val EmeraldDarkContainer = Color(0xFF064E3B)
private val OnEmeraldDarkContainer = Color(0xFFD1FAE5)

private val TealLight = Color(0xFF0F766E)
private val TealLightContainer = Color(0xFFCCFBF1)
private val OnTealLightContainer = Color(0xFF134E4A)

private val TealDark = Color(0xFF2DD4BF)
private val OnTealDark = Color(0xFF042F2E)
private val TealDarkContainer = Color(0xFF115E59)
private val OnTealDarkContainer = Color(0xFFCCFBF1)

private val AmberLight = Color(0xFFB45309)
private val AmberLightContainer = Color(0xFFFEF3C7)
private val OnAmberLightContainer = Color(0xFF78350F)

private val AmberDark = Color(0xFFFBBF24)
private val OnAmberDark = Color(0xFF451A03)
private val AmberDarkContainer = Color(0xFF78350F)
private val OnAmberDarkContainer = Color(0xFFFEF3C7)

private val CrimsonLight = Color(0xFFB91C1C)
private val CrimsonLightContainer = Color(0xFFFEE2E2)
private val OnCrimsonLightContainer = Color(0xFF7F1D1D)

private val CrimsonDark = Color(0xFFF87171)
private val OnCrimsonDark = Color(0xFF450A0A)
private val CrimsonDarkContainer = Color(0xFF7F1D1D)
private val OnCrimsonDarkContainer = Color(0xFFFEE2E2)

private val Slate50 = Color(0xFFF8FAFC)
private val Slate100 = Color(0xFFF1F5F9)
private val Slate200 = Color(0xFFE2E8F0)
private val Slate300 = Color(0xFFCBD5E1)
private val Slate600 = Color(0xFF475569)
private val Slate700 = Color(0xFF334155)
private val Slate800 = Color(0xFF1E293B)
private val Slate900 = Color(0xFF0F172A)

private val SyncedLight = Color(0xFF15803D)
private val SyncedLightContainer = Color(0xFFDCFCE7)
private val OnSyncedLightContainer = Color(0xFF14532D)

private val SyncedDark = Color(0xFF4ADE80)
private val OnSyncedDark = Color(0xFF052E16)
private val SyncedDarkContainer = Color(0xFF064E3B)
private val OnSyncedDarkContainer = Color(0xFFD1FAE5)

/**
 * Extended semantic colors for ledger synchronization states.
 */
@Immutable
data class SnapStatusColors(
    /** Accent color for synced state. */
    val synced: Color,
    /** Foreground color on [synced]. */
    val onSynced: Color,
    /** Container background color for synced state. */
    val syncedContainer: Color,
    /** Text and icon color on [syncedContainer]. */
    val onSyncedContainer: Color,
    /** Accent color for pending sync state. */
    val pending: Color,
    /** Foreground color on [pending]. */
    val onPending: Color,
    /** Container background color for pending sync state. */
    val pendingContainer: Color,
    /** Text and icon color on [pendingContainer]. */
    val onPendingContainer: Color,
    /** Accent color for local-only state. */
    val localOnly: Color,
    /** Foreground color on [localOnly]. */
    val onLocalOnly: Color,
    /** Container background color for local-only state. */
    val localOnlyContainer: Color,
    /** Text and icon color on [localOnlyContainer]. */
    val onLocalOnlyContainer: Color,
)

/** Light Material 3 color scheme for SnapLedger. */
val SnapLightColorScheme: ColorScheme =
    lightColorScheme(
        primary = EmeraldLight,
        onPrimary = Color.White,
        primaryContainer = EmeraldLightContainer,
        onPrimaryContainer = OnEmeraldLightContainer,
        secondary = TealLight,
        onSecondary = Color.White,
        secondaryContainer = TealLightContainer,
        onSecondaryContainer = OnTealLightContainer,
        tertiary = AmberLight,
        onTertiary = Color.White,
        tertiaryContainer = AmberLightContainer,
        onTertiaryContainer = OnAmberLightContainer,
        error = CrimsonLight,
        onError = Color.White,
        errorContainer = CrimsonLightContainer,
        onErrorContainer = OnCrimsonLightContainer,
        background = Slate50,
        onBackground = Slate900,
        surface = Color.White,
        onSurface = Slate900,
        surfaceVariant = Slate100,
        onSurfaceVariant = Slate600,
        outline = Slate300,
        outlineVariant = Slate200,
    )

/** Dark Material 3 color scheme for SnapLedger. */
val SnapDarkColorScheme: ColorScheme =
    darkColorScheme(
        primary = EmeraldDark,
        onPrimary = OnEmeraldDark,
        primaryContainer = EmeraldDarkContainer,
        onPrimaryContainer = OnEmeraldDarkContainer,
        secondary = TealDark,
        onSecondary = OnTealDark,
        secondaryContainer = TealDarkContainer,
        onSecondaryContainer = OnTealDarkContainer,
        tertiary = AmberDark,
        onTertiary = OnAmberDark,
        tertiaryContainer = AmberDarkContainer,
        onTertiaryContainer = OnAmberDarkContainer,
        error = CrimsonDark,
        onError = OnCrimsonDark,
        errorContainer = CrimsonDarkContainer,
        onErrorContainer = OnCrimsonDarkContainer,
        background = Slate900,
        onBackground = Slate50,
        surface = Slate800,
        onSurface = Slate50,
        surfaceVariant = Slate700,
        onSurfaceVariant = Slate300,
        outline = Slate600,
        outlineVariant = Slate700,
    )

/** Extended status colors for the light theme. */
val SnapLightStatusColors =
    SnapStatusColors(
        synced = SyncedLight,
        onSynced = Color.White,
        syncedContainer = SyncedLightContainer,
        onSyncedContainer = OnSyncedLightContainer,
        pending = AmberLight,
        onPending = Color.White,
        pendingContainer = AmberLightContainer,
        onPendingContainer = OnAmberLightContainer,
        localOnly = Slate600,
        onLocalOnly = Color.White,
        localOnlyContainer = Slate200,
        onLocalOnlyContainer = Slate800,
    )

/** Extended status colors for the dark theme. */
val SnapDarkStatusColors =
    SnapStatusColors(
        synced = SyncedDark,
        onSynced = OnSyncedDark,
        syncedContainer = SyncedDarkContainer,
        onSyncedContainer = OnSyncedDarkContainer,
        pending = AmberDark,
        onPending = OnAmberDark,
        pendingContainer = AmberDarkContainer,
        onPendingContainer = OnAmberDarkContainer,
        localOnly = Slate300,
        onLocalOnly = Slate900,
        localOnlyContainer = Slate700,
        onLocalOnlyContainer = Slate100,
    )

internal val LocalSnapStatusColors = staticCompositionLocalOf { SnapLightStatusColors }
