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
package com.wolf.snapledger.feature.ledger.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wolf.snapledger.designsystem.component.SnapCard
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.domain.model.CategorySlice
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.SpendAnalytics
import com.wolf.snapledger.domain.util.MoneyFormatter
import com.wolf.snapledger.feature.common.labelResource
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.analytics_billable_ratio_format
import com.wolf.snapledger.resources.analytics_chart_cd
import com.wolf.snapledger.resources.analytics_collapse
import com.wolf.snapledger.resources.analytics_empty
import com.wolf.snapledger.resources.analytics_expand
import com.wolf.snapledger.resources.analytics_legend_item_format
import com.wolf.snapledger.resources.analytics_title
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val EXPANDED_BREAKPOINT = 840.dp
private val DONUT_SIZE = 132.dp
private val DONUT_STROKE = 20.dp
private val LEGEND_DOT_SIZE = 10.dp
private const val FULL_CIRCLE_DEGREES = 360f
private const val START_ANGLE_DEGREES = -90f
private const val MIN_SLICE_DEGREES = 3f
private const val PERCENT_SCALE = 100f
private const val TOP_CATEGORIES_CD_COUNT = 3

/**
 * Collapsible Material 3 Canvas donut chart & billable-ratio card for [SpendAnalytics].
 */
@Composable
fun SpendAnalyticsCard(
    analytics: SpendAnalytics,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val defaultExpanded = maxWidth >= EXPANDED_BREAKPOINT
        var userOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
        val isExpanded = userOverride ?: defaultExpanded

        SnapCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm)) {
                AnalyticsHeader(
                    isExpanded = isExpanded,
                    onToggle = { userOverride = !isExpanded },
                )
                if (isExpanded) {
                    AnalyticsBody(analytics = analytics)
                }
            }
        }
    }
}

@Composable
private fun AnalyticsHeader(
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.analytics_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Icon(
            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription =
                stringResource(if (isExpanded) Res.string.analytics_collapse else Res.string.analytics_expand),
        )
    }
}

@Composable
private fun AnalyticsBody(analytics: SpendAnalytics) {
    val nonZeroSlices = analytics.categorySlices.filter { it.amountCents > 0L }
    if (analytics.entryCount == 0 || nonZeroSlices.isEmpty()) {
        Text(
            text = stringResource(Res.string.analytics_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val totalText = MoneyFormatter.formatCents(analytics.totalSpentCents, analytics.primaryCurrency)
    val billableText = MoneyFormatter.formatCents(analytics.billableCents, analytics.primaryCurrency)
    val topSummary =
        nonZeroSlices
            .take(TOP_CATEGORIES_CD_COUNT)
            .joinToString(", ") { slice ->
                "${slice.category.name} ${(slice.percentage * PERCENT_SCALE).roundToInt()}%"
            }
    val chartCd = stringResource(Res.string.analytics_chart_cd, analytics.primaryCurrency, totalText, topSummary)

    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = chartCd },
        horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DonutRing(
            slices = nonZeroSlices,
            centerLabel = totalText,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
        ) {
            nonZeroSlices.forEach { slice ->
                LegendRow(slice = slice, currency = analytics.primaryCurrency)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs)) {
        LinearProgressIndicator(
            progress = { analytics.billableRatio },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text =
                stringResource(
                    Res.string.analytics_billable_ratio_format,
                    (analytics.billableRatio * PERCENT_SCALE).roundToInt(),
                    billableText,
                    totalText,
                ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DonutRing(
    slices: List<CategorySlice>,
    centerLabel: String,
) {
    val sweeps = computeDonutSweeps(slices)
    val colors = slices.map { categoryColor(it.category) }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = Modifier.size(DONUT_SIZE),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(DONUT_SIZE)) {
            val stroke = Stroke(width = DONUT_STROKE.toPx(), cap = StrokeCap.Butt)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = FULL_CIRCLE_DEGREES,
                useCenter = false,
                style = stroke,
            )
            var currentStart = START_ANGLE_DEGREES
            sweeps.forEachIndexed { index, sweep ->
                drawArc(
                    color = colors[index],
                    startAngle = currentStart,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = stroke,
                )
                currentStart += sweep
            }
        }
        Text(
            text = centerLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun LegendRow(
    slice: CategorySlice,
    currency: String,
) {
    val amount = MoneyFormatter.formatCents(slice.amountCents, currency)
    val percent = (slice.percentage * PERCENT_SCALE).roundToInt()
    Row(
        horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(LEGEND_DOT_SIZE)
                    .clip(CircleShape)
                    .background(categoryColor(slice.category)),
        )
        Text(
            text =
                stringResource(
                    Res.string.analytics_legend_item_format,
                    stringResource(slice.category.labelResource()),
                    amount,
                    percent,
                ),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun categoryColor(category: ExpenseCategory): Color =
    when (category) {
        ExpenseCategory.MEALS -> MaterialTheme.colorScheme.primary
        ExpenseCategory.TRAVEL -> MaterialTheme.colorScheme.secondary
        ExpenseCategory.SOFTWARE -> MaterialTheme.colorScheme.tertiary
        ExpenseCategory.EQUIPMENT -> MaterialTheme.colorScheme.primaryContainer
        ExpenseCategory.OFFICE -> MaterialTheme.colorScheme.secondaryContainer
        ExpenseCategory.AIRTIME_AND_DATA -> MaterialTheme.colorScheme.tertiaryContainer
        ExpenseCategory.OTHER -> MaterialTheme.colorScheme.outline
    }

internal fun computeDonutSweeps(slices: List<CategorySlice>): List<Float> {
    if (slices.isEmpty()) return emptyList()
    if (slices.size == 1) return listOf(FULL_CIRCLE_DEGREES)

    val rawSweeps = slices.map { (it.percentage * FULL_CIRCLE_DEGREES).coerceAtLeast(MIN_SLICE_DEGREES) }
    val total = rawSweeps.sum()
    return if (total <= 0f) {
        List(slices.size) { FULL_CIRCLE_DEGREES / slices.size }
    } else {
        rawSweeps.map { it / total * FULL_CIRCLE_DEGREES }
    }
}
