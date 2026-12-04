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
package com.wolf.snapledger.feature.export.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.font.FontFamily
import com.wolf.snapledger.designsystem.component.SnapButton
import com.wolf.snapledger.designsystem.component.SnapButtonVariant
import com.wolf.snapledger.designsystem.component.SnapCard
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.feature.common.textClipEntry
import com.wolf.snapledger.feature.export.ExportUiState
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.export_copied_feedback
import com.wolf.snapledger.resources.export_copy_csv
import com.wolf.snapledger.resources.export_entry_count_format
import com.wolf.snapledger.resources.export_preview_title
import com.wolf.snapledger.resources.export_save_csv
import com.wolf.snapledger.resources.export_save_failed
import com.wolf.snapledger.resources.export_save_html
import com.wolf.snapledger.resources.export_saved_file
import com.wolf.snapledger.resources.export_summary_title
import com.wolf.snapledger.resources.export_total_format
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.openFileSaver
import io.github.vinceglb.filekit.writeString
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val PREVIEW_MAX_LINES = 10

private enum class ExportFeedback { COPIED, SAVED, FAILED }

/**
 * Export screen displaying active entry summary, monospace CSV preview, and Copy/Save actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportScreen(
    uiState: ExportUiState,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var feedback by remember { mutableStateOf<ExportFeedback?>(null) }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(SnapTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.lg),
    ) {
        SnapCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm)) {
                Text(
                    text = stringResource(Res.string.export_summary_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text =
                        stringResource(
                            Res.string.export_entry_count_format,
                            uiState.primaryCurrency,
                            uiState.entryCount,
                        ),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(Res.string.export_total_format, uiState.formattedTotal),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
                ) {
                    SnapButton(
                        text = stringResource(Res.string.export_copy_csv),
                        onClick = {
                            scope.launch {
                                clipboard.setClipEntry(textClipEntry(uiState.csvText))
                                feedback = ExportFeedback.COPIED
                            }
                        },
                        leadingIcon = Icons.Rounded.ContentCopy,
                    )
                    SnapButton(
                        text = stringResource(Res.string.export_save_csv),
                        onClick = {
                            scope.launch {
                                feedback = saveExportFile("snapledger-export", "csv", uiState.csvText)
                            }
                        },
                        variant = SnapButtonVariant.TONAL,
                        leadingIcon = Icons.Rounded.SaveAlt,
                    )
                    SnapButton(
                        text = stringResource(Res.string.export_save_html),
                        onClick = {
                            scope.launch {
                                feedback = saveExportFile("snapledger-report", "html", uiState.htmlReport)
                            }
                        },
                        variant = SnapButtonVariant.OUTLINED,
                        leadingIcon = Icons.Rounded.Description,
                    )
                }
                feedback?.let { status ->
                    val message =
                        when (status) {
                            ExportFeedback.COPIED -> stringResource(Res.string.export_copied_feedback)
                            ExportFeedback.SAVED -> stringResource(Res.string.export_saved_file)
                            ExportFeedback.FAILED -> stringResource(Res.string.export_save_failed)
                        }
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelLarge,
                        color =
                            if (status == ExportFeedback.FAILED) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                    )
                }
            }
        }

        SnapCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm)) {
                Text(
                    text = stringResource(Res.string.export_preview_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Surface(
                    shape = SnapTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val previewLines =
                        uiState.csvText
                            .lines()
                            .take(PREVIEW_MAX_LINES)
                            .joinToString("\n")
                    Text(
                        text = previewLines,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        modifier =
                            Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(SnapTheme.spacing.md),
                    )
                }
            }
        }
    }
}

private suspend fun saveExportFile(
    suggestedName: String,
    extension: String,
    content: String,
): ExportFeedback? =
    runCatching {
        val file =
            FileKit.openFileSaver(suggestedName = suggestedName, defaultExtension = extension) ?: return null
        file.writeString(content)
        ExportFeedback.SAVED
    }.getOrElse { ExportFeedback.FAILED }
