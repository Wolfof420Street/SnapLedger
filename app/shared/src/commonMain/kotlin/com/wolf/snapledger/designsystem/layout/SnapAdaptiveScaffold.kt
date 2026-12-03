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
package com.wolf.snapledger.designsystem.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.app_name
import com.wolf.snapledger.resources.cd_brand_logo
import org.jetbrains.compose.resources.stringResource

private val EXPANDED_BREAKPOINT_DP = 600.dp

/**
 * Adaptive navigation shell switching between a bottom [NavigationBar] below 600dp and a
 * [NavigationRail] with header branding at or above 600dp.
 *
 * @param currentDestination Currently active [SnapDestination].
 * @param onDestinationSelected Callback invoked when the user selects a destination.
 * @param modifier Optional [Modifier] for the root container.
 * @param topBar Optional top bar composable rendered above the screen content.
 * @param content Main screen body receiving scaffold [PaddingValues].
 */
@Composable
fun SnapAdaptiveScaffold(
    currentDestination: SnapDestination,
    onDestinationSelected: (SnapDestination) -> Unit,
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpandedWidth = maxWidth >= EXPANDED_BREAKPOINT_DP
        if (isExpandedWidth) {
            Row(modifier = Modifier.fillMaxSize()) {
                SnapNavigationRail(
                    currentDestination = currentDestination,
                    onDestinationSelected = onDestinationSelected,
                )
                Scaffold(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    topBar = topBar,
                    content = content,
                )
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                topBar = topBar,
                bottomBar = {
                    SnapBottomNavigationBar(
                        currentDestination = currentDestination,
                        onDestinationSelected = onDestinationSelected,
                    )
                },
                content = content,
            )
        }
    }
}

@Composable
private fun SnapBottomNavigationBar(
    currentDestination: SnapDestination,
    onDestinationSelected: (SnapDestination) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        SnapDestination.entries.forEach { destination ->
            val label = stringResource(destination.labelRes)
            val isSelected = destination == currentDestination
            NavigationBarItem(
                selected = isSelected,
                onClick = { onDestinationSelected(destination) },
                modifier = Modifier.semantics { selected = isSelected },
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                    )
                },
                label = { Text(text = label) },
            )
        }
    }
}

@Composable
private fun SnapNavigationRail(
    currentDestination: SnapDestination,
    onDestinationSelected: (SnapDestination) -> Unit,
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        header = {
            SnapRailHeader()
        },
    ) {
        Spacer(modifier = Modifier.height(SnapTheme.spacing.sm))
        SnapDestination.entries.forEach { destination ->
            val label = stringResource(destination.labelRes)
            val isSelected = destination == currentDestination
            NavigationRailItem(
                selected = isSelected,
                onClick = { onDestinationSelected(destination) },
                modifier = Modifier.semantics { selected = isSelected },
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                    )
                },
                label = { Text(text = label) },
            )
        }
    }
}

@Composable
private fun SnapRailHeader() {
    Column(
        modifier = Modifier.padding(vertical = SnapTheme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = SnapTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Box(
                modifier = Modifier.padding(SnapTheme.spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalanceWallet,
                    contentDescription = stringResource(Res.string.cd_brand_logo),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(SnapTheme.spacing.xs))
        Text(
            text = stringResource(Res.string.app_name),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
