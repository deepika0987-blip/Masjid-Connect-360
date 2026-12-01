package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FinancialAnalytics
import com.example.data.FinancialCategorySlice
import com.example.data.MonthlyFinancialPoint
import com.example.data.PaymentChannelShare
import com.example.data.SampleDataRepository
import com.example.ui.theme.*
import java.util.Locale
import kotlin.math.max

@Composable
fun MonthlyIncomeExpenseBarChart(
    points: List<MonthlyFinancialPoint>,
    selectedMonth: String,
    onSelectMonth: (String) -> Unit,
    title: String,
    modifier: Modifier = Modifier
) {
    val incomeColor = Emerald700
    val expenseColor = Gold500
    val pendingColor = StatusPending.copy(alpha = 0.45f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val maxAmount = remember(points) {
        val peak = points.maxOfOrNull { max(it.totalIncome, it.approvedExpense + it.pendingExpense) } ?: 0.0
        if (peak <= 0.0) 10_000.0 else peak * 1.15
    }

    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "bar_chart_anim"
    )

    val selectedPoint = points.firstOrNull { it.monthKey == selectedMonth } ?: points.lastOrNull()

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_bar_chart_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "INR (₹)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Legend Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendChip(color = incomeColor, label = "Income")
                ChartLegendChip(color = expenseColor, label = "Approved Expense")
                ChartLegendChip(color = pendingColor, label = "Pending")
            }

            if (points.all { it.totalIncome == 0.0 && it.approvedExpense == 0.0 && it.pendingExpense == 0.0 }) {
                EmptyChartPlaceholder(
                    message = "No monthly income or expense entries recorded yet for this branch."
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Y-Axis Scale Column
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = FinancialAnalytics.formatCompactInr(maxAmount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = FinancialAnalytics.formatCompactInr(maxAmount * 0.5),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "₹0",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Bar Plot Canvas
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        val chartW = size.width
                        val chartH = size.height
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                        // Horizontal Gridlines (0%, 50%, 100%)
                        listOf(0.05f, 0.5f, 0.98f).forEach { yRatio ->
                            val y = chartH * yRatio
                            drawLine(
                                color = gridColor.copy(alpha = 0.7f),
                                start = Offset(0f, y),
                                end = Offset(chartW, y),
                                strokeWidth = 1.5f,
                                pathEffect = if (yRatio < 0.95f) dashEffect else null
                            )
                        }

                        if (points.isNotEmpty()) {
                            val slotWidth = chartW / points.size
                            val barWidth = (slotWidth * 0.24f).coerceIn(14f, 38f)
                            val pairGap = (slotWidth * 0.07f).coerceAtLeast(4f)
                            val cornerRadius = CornerRadius(8f, 8f)

                            points.forEachIndexed { index, pt ->
                                val centerX = slotWidth * index + slotWidth / 2f
                                val isSelected = pt.monthKey == selectedMonth

                                if (isSelected) {
                                    drawRoundRect(
                                        color = incomeColor.copy(alpha = 0.08f),
                                        topLeft = Offset(centerX - slotWidth * 0.42f, 0f),
                                        size = Size(slotWidth * 0.84f, chartH),
                                        cornerRadius = CornerRadius(14f, 14f)
                                    )
                                }

                                val usableH = chartH * 0.92f
                                val incHeight = ((pt.totalIncome / maxAmount).toFloat().coerceIn(0f, 1f) * usableH) * animProgress
                                val expTotal = pt.approvedExpense + pt.pendingExpense
                                val expApprovedHeight = ((pt.approvedExpense / maxAmount).toFloat().coerceIn(0f, 1f) * usableH) * animProgress
                                val expTotalHeight = ((expTotal / maxAmount).toFloat().coerceIn(0f, 1f) * usableH) * animProgress

                                // Income Bar
                                if (incHeight > 0f) {
                                    drawRoundRect(
                                        color = if (isSelected) Emerald800 else incomeColor,
                                        topLeft = Offset(centerX - barWidth - pairGap / 2f, chartH - incHeight),
                                        size = Size(barWidth, incHeight),
                                        cornerRadius = cornerRadius
                                    )
                                }

                                // Pending + Approved Expense Stacked Bar
                                if (expTotalHeight > expApprovedHeight && expTotalHeight > 0f) {
                                    drawRoundRect(
                                        color = pendingColor,
                                        topLeft = Offset(centerX + pairGap / 2f, chartH - expTotalHeight),
                                        size = Size(barWidth, expTotalHeight),
                                        cornerRadius = cornerRadius
                                    )
                                }
                                if (expApprovedHeight > 0f) {
                                    drawRoundRect(
                                        color = if (isSelected) Gold600 else expenseColor,
                                        topLeft = Offset(centerX + pairGap / 2f, chartH - expApprovedHeight),
                                        size = Size(barWidth, expApprovedHeight),
                                        cornerRadius = cornerRadius
                                    )
                                }
                            }
                        }
                    }
                }

                // Interactive Month X-Axis Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 40.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    points.forEach { pt ->
                        val isSelected = pt.monthKey == selectedMonth
                        Surface(
                            onClick = { onSelectMonth(pt.monthKey) },
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("chart_month_bar_${pt.monthKey}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                                Text(
                                    text = pt.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Selected Month Callout Summary Card
                if (selectedPoint != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chart_selected_month_callout")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${selectedPoint.shortLabel} Breakdown",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "In: ${SampleDataRepository.formatInr(selectedPoint.totalIncome)} • Out: ${SampleDataRepository.formatInr(selectedPoint.approvedExpense)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val surplus = selectedPoint.netSurplus
                            StatusBadge(
                                text = (if (surplus >= 0) "+" else "") + FinancialAnalytics.formatCompactInr(surplus),
                                tone = if (surplus >= 0) BadgeTone.APPROVED else BadgeTone.REJECTED
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryBreakdownDonutChart(
    incomeSlices: List<FinancialCategorySlice>,
    expenseSlices: List<FinancialCategorySlice>,
    title: String,
    modifier: Modifier = Modifier
) {
    var showExpenses by remember { mutableStateOf(false) }
    var highlightedIndex by remember { mutableIntStateOf(0) }

    val activeSlices = if (showExpenses) expenseSlices else incomeSlices
    val totalAmount = remember(activeSlices) { activeSlices.sumOf { it.amount } }

    val palette = if (showExpenses) {
        listOf(Gold600, StatusInfo, StatusPending, Emerald700, StatusRejected, Emerald900)
    } else {
        listOf(Emerald800, Emerald600, Gold500, StatusInfo, Gold600, StatusApproved)
    }

    val sweepFraction by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "donut_sweep"
    )

    LaunchedEffect(showExpenses, activeSlices.size) {
        if (highlightedIndex >= activeSlices.size) highlightedIndex = 0
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("category_donut_chart_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PieChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !showExpenses,
                    onClick = { showExpenses = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("donut_toggle_income")
                ) {
                    Text("Income Sources")
                }
                SegmentedButton(
                    selected = showExpenses,
                    onClick = { showExpenses = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("donut_toggle_expense")
                ) {
                    Text("Expense Mix")
                }
            }

            if (activeSlices.isEmpty()) {
                EmptyChartPlaceholder(
                    message = if (showExpenses) {
                        "No expenses recorded for this month."
                    } else {
                        "No donations or income recorded for this month."
                    }
                )
            } else {
                val focusedSlice = activeSlices.getOrNull(highlightedIndex) ?: activeSlices.first()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Donut Canvas with Center KPI
                    Box(
                        modifier = Modifier.size(144.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = 24.dp.toPx()
                            val inset = strokeW / 2f
                            val arcSize = Size(size.width - strokeW, size.height - strokeW)
                            val arcTopLeft = Offset(inset, inset)

                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW)
                            )

                            var startAngle = -90f
                            val gapDegrees = if (activeSlices.size > 1) 3f else 0f
                            activeSlices.forEachIndexed { idx, slice ->
                                val rawSweep = (slice.percentage / 100f) * 360f * sweepFraction
                                val drawSweep = (rawSweep - gapDegrees).coerceAtLeast(2f)
                                val sliceColor = palette[idx % palette.size]
                                val isHighlighted = idx == highlightedIndex
                                drawArc(
                                    color = sliceColor,
                                    startAngle = startAngle,
                                    sweepAngle = drawSweep,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = Stroke(
                                        width = if (isHighlighted) strokeW + 4.dp.toPx() else strokeW,
                                        cap = StrokeCap.Butt
                                    )
                                )
                                startAngle += rawSweep
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${String.format(Locale.US, "%.0f", focusedSlice.percentage)}%",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette[highlightedIndex % palette.size]
                            )
                            Text(
                                text = FinancialAnalytics.formatCompactInr(totalAmount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Interactive Category Legend Rows
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeSlices.take(5).forEachIndexed { idx, slice ->
                            val sliceColor = palette[idx % palette.size]
                            val isSelected = idx == highlightedIndex
                            Surface(
                                color = if (isSelected) sliceColor.copy(alpha = 0.12f) else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { highlightedIndex = idx }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("donut_legend_item_$idx")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(sliceColor)
                                            )
                                            Text(
                                                text = slice.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = FinancialAnalytics.formatCompactInr(slice.amount),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (slice.percentage / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CircleShape),
                                        color = sliceColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = true) {
                    Text(
                        text = "${focusedSlice.label}: ${SampleDataRepository.formatInr(focusedSlice.amount)} (${focusedSlice.entryCount} entries)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun NetCashflowAreaChart(
    points: List<MonthlyFinancialPoint>,
    title: String,
    modifier: Modifier = Modifier
) {
    val lineColor = Emerald700
    val deficitColor = StatusRejected
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("net_cashflow_area_chart"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ShowChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (points.size < 2) {
                EmptyChartPlaceholder("At least 2 months of data are needed to plot a surplus trend.")
            } else {
                val values = points.map { it.netSurplus }
                val minVal = (values.minOrNull() ?: 0.0).coerceAtMost(0.0)
                val maxVal = (values.maxOrNull() ?: 10_000.0).coerceAtLeast(1_000.0)
                val span = (maxVal - minVal).coerceAtLeast(1_000.0)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val padX = 24f
                    val padY = 18f
                    val plotW = (w - padX * 2).coerceAtLeast(10f)
                    val plotH = (h - padY * 2).coerceAtLeast(10f)

                    // Zero baseline
                    val zeroY = padY + ((maxVal - 0.0) / span).toFloat() * plotH
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, zeroY),
                        end = Offset(w, zeroY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    val coords = points.mapIndexed { i, pt ->
                        val x = padX + (i.toFloat() / (points.size - 1).coerceAtLeast(1)) * plotW
                        val y = padY + ((maxVal - pt.netSurplus) / span).toFloat() * plotH
                        Offset(x, y)
                    }

                    val areaPath = Path().apply {
                        moveTo(coords.first().x, zeroY)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, zeroY)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f))
                        )
                    )

                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        coords.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )

                    coords.forEachIndexed { idx, pt ->
                        val nodeColor = if (points[idx].netSurplus >= 0.0) lineColor else deficitColor
                        drawCircle(color = PureWhite, radius = 11f, center = pt)
                        drawCircle(color = nodeColor, radius = 7.5f, center = pt)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    points.forEach { pt ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = pt.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = (if (pt.netSurplus >= 0) "+" else "") + FinancialAnalytics.formatCompactInr(pt.netSurplus),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (pt.netSurplus >= 0) StatusApproved else StatusRejected
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentMethodDistributionBar(
    channels: List<PaymentChannelShare>,
    title: String,
    modifier: Modifier = Modifier
) {
    val colors = listOf(Emerald800, Gold500, StatusInfo, Emerald600)

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("payment_channels_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (channels.isEmpty()) {
                EmptyChartPlaceholder("No donation payment channel records for this month.")
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(50))
                ) {
                    channels.forEachIndexed { idx, ch ->
                        val w = (ch.percentage / 100f).coerceAtLeast(0.03f)
                        Box(
                            modifier = Modifier
                                .weight(w)
                                .fillMaxHeight()
                                .background(colors[idx % colors.size])
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    channels.forEachIndexed { idx, ch ->
                        val color = colors[idx % colors.size]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Text(ch.method.label, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = "${SampleDataRepository.formatInr(ch.amount)} (${String.format(Locale.US, "%.0f", ch.percentage)}%)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendChip(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyChartPlaceholder(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.BarChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
