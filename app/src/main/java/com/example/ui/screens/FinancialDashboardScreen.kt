package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FinancialAnalytics
import com.example.data.SampleDataRepository
import com.example.localization.LocalAppStrings
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.Locale

private enum class TransactionFeedFilter(val label: String) {
    ALL("All"),
    INCOME("Income"),
    EXPENSES("Expenses")
}

@Composable
fun FinancialDashboardScreen(
    user: DemoUser,
    masjid: MasjidBranch,
    allMasjids: List<MasjidBranch>,
    incomes: List<IncomeEntry>,
    expenses: List<ExpenseEntry>,
    selectedMonth: String,
    isExporting: Boolean = false,
    onSelectBranch: (String) -> Unit,
    onSelectMonth: (String) -> Unit,
    onAddIncome: (String, String, IncomeCategory, Double, PaymentMethod, String, String, String?) -> Unit,
    onAddExpense: (String, String, ExpenseCategory, String, String, Double, String, Double, String, String?) -> Unit,
    onOpenFullCashbook: () -> Unit,
    onExportPdf: (Context, Boolean) -> Unit = { _, _ -> },
    onExportXlsx: (Context, Boolean) -> Unit = { _, _ -> },
    onOpenExportCenter: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var consolidateAllBranches by remember(user.id) {
        mutableStateOf(user.role.canViewAllBranches)
    }
    var feedFilter by remember { mutableStateOf(TransactionFeedFilter.ALL) }
    var showAddIncomeDialog by remember { mutableStateOf(false) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }

    val scopedMasjidId = if (consolidateAllBranches && user.role.canViewAllBranches) null else masjid.masjidId

    val summary = remember(allMasjids, scopedMasjidId, selectedMonth, incomes, expenses) {
        FinancialAnalytics.computeSummarySnapshot(
            masjids = allMasjids,
            selectedMasjidId = scopedMasjidId,
            monthKey = selectedMonth,
            incomes = incomes,
            expenses = expenses
        )
    }

    val monthlyPoints = remember(scopedMasjidId, incomes, expenses) {
        FinancialAnalytics.buildMonthlyTrend(
            monthsNewestFirst = SampleDataRepository.availableMonths,
            selectedMasjidId = scopedMasjidId,
            incomes = incomes,
            expenses = expenses
        )
    }

    val incomeSlices = remember(incomes, scopedMasjidId, selectedMonth) {
        FinancialAnalytics.buildIncomeCategorySlices(incomes, scopedMasjidId, selectedMonth)
    }

    val expenseSlices = remember(expenses, scopedMasjidId, selectedMonth) {
        FinancialAnalytics.buildExpenseCategorySlices(expenses, scopedMasjidId, selectedMonth)
    }

    val paymentChannels = remember(incomes, scopedMasjidId, selectedMonth) {
        FinancialAnalytics.buildPaymentBreakdown(incomes, scopedMasjidId, selectedMonth)
    }

    val monthIncomes = remember(incomes, scopedMasjidId, selectedMonth) {
        incomes.filter { it.monthKey == selectedMonth && (scopedMasjidId == null || it.masjidId == scopedMasjidId) }
    }
    val monthExpenses = remember(expenses, scopedMasjidId, selectedMonth) {
        expenses.filter { it.monthKey == selectedMonth && (scopedMasjidId == null || it.masjidId == scopedMasjidId) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DemoPrototypeBanner()
        }

        // Scope Controls (All Branches vs Single Branch for HQ; Branch Banner for Local Roles)
        if (user.role.canViewAllBranches) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = consolidateAllBranches,
                            onClick = { consolidateAllBranches = true },
                            label = { Text(strings.allBranchesScope) },
                            leadingIcon = {
                                Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("finance_scope_all_branches")
                        )
                        FilterChip(
                            selected = !consolidateAllBranches,
                            onClick = { consolidateAllBranches = false },
                            label = { Text(strings.selectedBranchScope) },
                            leadingIcon = {
                                Icon(Icons.Default.Mosque, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("finance_scope_single_branch")
                        )
                    }
                    if (!consolidateAllBranches) {
                        BranchSelectorStrip(
                            masjids = allMasjids,
                            selectedBranchId = masjid.masjidId,
                            canSwitchBranches = true,
                            onSelectBranch = onSelectBranch
                        )
                    }
                }
            }
        } else {
            item {
                BranchSelectorStrip(
                    masjids = allMasjids,
                    selectedBranchId = masjid.masjidId,
                    canSwitchBranches = false,
                    onSelectBranch = onSelectBranch
                )
            }
        }

        // Month Filter Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SampleDataRepository.availableMonths.forEach { month ->
                    FilterChip(
                        selected = month == selectedMonth,
                        onClick = { onSelectMonth(month) },
                        label = { Text(FinancialAnalytics.shortMonthLabel(month)) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("finance_month_chip_$month")
                    )
                }
            }
        }

        // Hero Financial Summary Card
        item {
            val scopeSubtitle = if (consolidateAllBranches && user.role.canViewAllBranches) {
                "Consolidated (${allMasjids.size} Branches) • ${FinancialAnalytics.shortMonthLabel(selectedMonth)}"
            } else {
                "${masjid.name} • ${FinancialAnalytics.shortMonthLabel(selectedMonth)}"
            }
            EmeraldGradientHeaderCard(
                title = strings.financialDashboardTitle,
                subtitle = scopeSubtitle,
                badgeText = if (summary.netMonthlySurplus >= 0) "Net Surplus" else "Net Deficit"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = strings.closingBalance,
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald100
                        )
                        Text(
                            text = SampleDataRepository.formatInr(summary.closingBalance),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Gold300
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Monthly Net",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald100
                        )
                        Text(
                            text = (if (summary.netMonthlySurplus >= 0) "+" else "") +
                                SampleDataRepository.formatInr(summary.netMonthlySurplus),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                    }
                }
                val ratioPct = (summary.expenseToIncomeRatio * 100f).coerceIn(0f, 100f)
                LinearProgressIndicator(
                    progress = { (summary.expenseToIncomeRatio).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp),
                    color = Gold300,
                    trackColor = PureWhite.copy(alpha = 0.2f)
                )
                Text(
                    text = "Expense Utilization: ${String.format(Locale.US, "%.0f", ratioPct)}% of monthly income spent",
                    style = MaterialTheme.typography.labelSmall,
                    color = Emerald100
                )
            }
        }

        // 2x2 Summary KPI Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        label = strings.totalDonations,
                        value = SampleDataRepository.formatInr(summary.totalIncome),
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        accentColor = StatusApproved,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("finance_kpi_income")
                    )
                    KpiMetricCard(
                        label = "Approved Expenses",
                        value = SampleDataRepository.formatInr(summary.approvedExpenses),
                        icon = Icons.Default.ReceiptLong,
                        accentColor = Gold600,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("finance_kpi_expense")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        label = "Pending Bills (${summary.pendingBillCount})",
                        value = SampleDataRepository.formatInr(summary.pendingExpenses),
                        icon = Icons.Default.PendingActions,
                        accentColor = StatusPending,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("finance_kpi_pending"),
                        onClick = onOpenFullCashbook
                    )
                    KpiMetricCard(
                        label = strings.openingBalance,
                        value = SampleDataRepository.formatInr(summary.openingBalance),
                        icon = Icons.Default.AccountBalance,
                        accentColor = Emerald800,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("finance_kpi_opening")
                    )
                }
            }
        }

        // Quick Income & Expense Tracking Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (user.role.canSubmitAccounts) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { showAddIncomeDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("finance_record_income_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addIncome, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { showAddExpenseDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Gold600),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("finance_submit_expense_button")
                        ) {
                            Icon(Icons.Default.RemoveCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addExpense, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                OutlinedButton(
                    onClick = onOpenFullCashbook,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("finance_open_cashbook_button")
                ) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Full Cashbook & Committee Approvals")
                }
                if (isExporting) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("finance_export_progress_indicator"),
                        color = Emerald700
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val isConsolidatedScope = consolidateAllBranches && user.role.canViewAllBranches
                    FilledTonalButton(
                        enabled = !isExporting,
                        onClick = { onExportPdf(context, isConsolidatedScope) },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("finance_export_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportPdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        enabled = !isExporting,
                        onClick = { onExportXlsx(context, isConsolidatedScope) },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("finance_export_xlsx_button")
                    ) {
                        Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportExcel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                TextButton(
                    onClick = onOpenExportCenter,
                    modifier = Modifier
                        .align(Alignment.End)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("finance_open_export_center_button")
                ) {
                    Icon(Icons.Default.IosShare, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Export Center (PDF / XLSX / CSV)")
                }
            }
        }

        // Chart 1: Monthly Income vs Expense Grouped Bar Chart
        item {
            MonthlyIncomeExpenseBarChart(
                points = monthlyPoints,
                selectedMonth = selectedMonth,
                onSelectMonth = onSelectMonth,
                title = strings.monthlyTrendChartTitle
            )
        }

        // Chart 2: Interactive Category Donut Chart
        item {
            CategoryBreakdownDonutChart(
                incomeSlices = incomeSlices,
                expenseSlices = expenseSlices,
                title = strings.categoryBreakdownTitle
            )
        }

        // Chart 3: Monthly Net Surplus Area Trend Chart
        item {
            NetCashflowAreaChart(
                points = monthlyPoints,
                title = strings.netCashflowTrendTitle
            )
        }

        // Chart 4: Payment Channels Stacked Bar
        item {
            PaymentMethodDistributionBar(
                channels = paymentChannels,
                title = strings.paymentChannelsTitle
            )
        }

        // Filterable Income & Expense Activity Feed
        item {
            SectionTitleRow(
                title = "Tracked Transactions (${FinancialAnalytics.shortMonthLabel(selectedMonth)})",
                actionLabel = "Cashbook",
                onActionClick = onOpenFullCashbook
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionFeedFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = feedFilter == filter,
                        onClick = { feedFilter = filter },
                        label = { Text(filter.label) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("finance_feed_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        val showIncomes = feedFilter == TransactionFeedFilter.ALL || feedFilter == TransactionFeedFilter.INCOME
        val showExpenses = feedFilter == TransactionFeedFilter.ALL || feedFilter == TransactionFeedFilter.EXPENSES

        val displayedIncomes = if (showIncomes) monthIncomes else emptyList()
        val displayedExpenses = if (showExpenses) monthExpenses else emptyList()

        if (displayedIncomes.isEmpty() && displayedExpenses.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No transactions recorded for ${FinancialAnalytics.shortMonthLabel(selectedMonth)}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(displayedIncomes.take(5), key = { "inc_${it.id}" }) { inc ->
                TrackedTransactionCard(
                    title = inc.category.label,
                    subtitle = "${inc.date} • ${inc.paymentMethod.label} • ${inc.donorName}",
                    amountText = "+${SampleDataRepository.formatInr(inc.amountInr)}",
                    isIncome = true,
                    badgeText = inc.receiptNumber
                )
            }
            items(displayedExpenses.take(5), key = { "exp_${it.id}" }) { exp ->
                TrackedTransactionCard(
                    title = exp.itemName,
                    subtitle = "${exp.date} • ${exp.category.label} • ${exp.vendorName}",
                    amountText = "-${SampleDataRepository.formatInr(exp.totalAmountInr)}",
                    isIncome = false,
                    badgeText = exp.approvalStatus.label
                )
            }
        }
    }

    if (showAddIncomeDialog) {
        AddIncomeDialog(
            onDismiss = { showAddIncomeDialog = false },
            onSave = { cat, amt, method, receipt, donor, photoUri ->
                onAddIncome(masjid.masjidId, selectedMonth, cat, amt, method, receipt, donor, photoUri)
                showAddIncomeDialog = false
            }
        )
    }

    if (showAddExpenseDialog) {
        AddExpenseDialog(
            onDismiss = { showAddExpenseDialog = false },
            onSave = { cat, item, desc, qty, unit, unitPrice, vendor, photoUri ->
                onAddExpense(masjid.masjidId, selectedMonth, cat, item, desc, qty, unit, unitPrice, vendor, photoUri)
                showAddExpenseDialog = false
            }
        )
    }
}

@Composable
private fun TrackedTransactionCard(
    title: String,
    subtitle: String,
    amountText: String,
    isIncome: Boolean,
    badgeText: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isIncome) StatusApproved else MaterialTheme.colorScheme.primary
            )
        }
    }
}
