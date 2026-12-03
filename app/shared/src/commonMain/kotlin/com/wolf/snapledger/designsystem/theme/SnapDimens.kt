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
@file:Suppress("MatchingDeclarationName")

package com.wolf.snapledger.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Consistent spacing scale for SnapLedger layouts and components.
 */
@Immutable
data class SnapSpacing(
    /** Extra-small spacing (`4.dp`). */
    val xs: Dp = 4.dp,
    /** Small spacing (`8.dp`). */
    val sm: Dp = 8.dp,
    /** Medium spacing (`12.dp`). */
    val md: Dp = 12.dp,
    /** Large spacing (`16.dp`). */
    val lg: Dp = 16.dp,
    /** Extra-large spacing (`24.dp`). */
    val xl: Dp = 24.dp,
    /** Double extra-large spacing (`32.dp`). */
    val xxl: Dp = 32.dp,
)

/** Default Material 3 shape tokens for SnapLedger. */
val SnapShapes: Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(24.dp),
    )

internal val LocalSnapSpacing = staticCompositionLocalOf { SnapSpacing() }
internal val LocalSnapShapes = staticCompositionLocalOf { SnapShapes }
