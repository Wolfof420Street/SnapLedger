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

package com.wolf.snapledger.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.action_loading
import org.jetbrains.compose.resources.stringResource

/**
 * Visual hierarchy variants for [SnapButton].
 */
enum class SnapButtonVariant {
    /** High-emphasis filled primary action button. */
    PRIMARY,

    /** Medium-emphasis tonal action button. */
    TONAL,

    /** Low-emphasis outlined secondary action button. */
    OUTLINED,
}

/**
 * Accessible Material 3 action button enforcing a 48dp minimum touch target and loading state.
 *
 * @param text Localized label displayed inside the button.
 * @param onClick Callback invoked when clicked while [enabled] and not [isLoading].
 * @param modifier Optional [Modifier] for the button.
 * @param variant Visual emphasis variant of the button.
 * @param enabled Whether the button accepts user interaction.
 * @param isLoading When true, disables clicks, shows a progress indicator, and exposes loading semantics.
 * @param leadingIcon Optional icon rendered before [text] when not loading.
 */
@Composable
fun SnapButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: SnapButtonVariant = SnapButtonVariant.PRIMARY,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null,
) {
    val loadingDescription = stringResource(Res.string.action_loading)
    val isInteractive = enabled && !isLoading
    val buttonModifier =
        modifier
            .defaultMinSize(minHeight = 48.dp)
            .semantics {
                if (isLoading) {
                    stateDescription = loadingDescription
                }
            }
    val shape = SnapTheme.shapes.small

    when (variant) {
        SnapButtonVariant.PRIMARY -> {
            Button(
                onClick = onClick,
                modifier = buttonModifier,
                enabled = isInteractive,
                shape = shape,
            ) {
                SnapButtonContent(text = text, isLoading = isLoading, leadingIcon = leadingIcon)
            }
        }

        SnapButtonVariant.TONAL -> {
            FilledTonalButton(
                onClick = onClick,
                modifier = buttonModifier,
                enabled = isInteractive,
                shape = shape,
            ) {
                SnapButtonContent(text = text, isLoading = isLoading, leadingIcon = leadingIcon)
            }
        }

        SnapButtonVariant.OUTLINED -> {
            OutlinedButton(
                onClick = onClick,
                modifier = buttonModifier,
                enabled = isInteractive,
                shape = shape,
            ) {
                SnapButtonContent(text = text, isLoading = isLoading, leadingIcon = leadingIcon)
            }
        }
    }
}

@Composable
private fun SnapButtonContent(
    text: String,
    isLoading: Boolean,
    leadingIcon: ImageVector?,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
            )
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
