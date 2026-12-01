package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SampleDataRepository
import com.example.localization.LocalAppStrings
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun HqDashboardScreen(
    user: DemoUser,
    masjids: List<MasjidBranch>,
    incomes: List<IncomeEntry>,
    expenses: List<ExpenseEntry>,
    photoSubmissions: List<MonthlyPhotoSubmission>,
    auditLogs: List<ActivityLogEntry>,
    selectedMonth: String,
    stateFilter: String,
    statusFilter: RegistrationStatus?,
    onSelectMonth: (String) -> Unit,
    onSelectStateFilter: (String) -> Unit,
    onSelectStatusFilter: (RegistrationStatus?) -> Unit,
    onApproveMasjid: (String, RegistrationStatus) -> Unit,
    onSelectBranchForDrilldown: (String) -> Unit,
    onNavigate: (AppRoute) -> Unit,
    activeAlertsCount: Int = 0,
    criticalAlertsCount: Int = 0,
    topAlertTitle: String? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val states = remember(masjids) { listOf("All") + masjids.map { it.state }.distinct() }

    val filteredMasjids = remember(masjids, stateFilter, statusFilter) {
        masjids.filter { m ->
            (stateFilter == "All" || m.state == stateFilter) &&
                (statusFilter == null || m.status == statusFilter)
        }
    }

    val activeCount = masjids.count { it.status == RegistrationStatus.APPROVED }
    val pendingRegistrations = masjids.filter { it.status == RegistrationStatus.PENDING_HQ }
    val monthIncomes = incomes.filter { it.monthKey == selectedMonth }
    val monthExpenses = expenses.filter { it.monthKey == selectedMonth }
    val totalIncome = monthIncomes.sumOf { it.amountInr }
    val totalApprovedExpense = monthExpenses.filter { it.approvalStatus == ExpenseApprovalStatus.APPROVED }.sumOf { it.totalAmountInr }
    val pendingExpenseCount = monthExpenses.count { it.approvalStatus == ExpenseApprovalStatus.PENDING_COMMITTEE }
    val totalOpening = masjids.sumOf { it.openingBalanceInr }
    val consolidatedBalance = totalOpening + totalIncome - totalApprovedExpense
    val reportsReceived = masjids.count { m -> monthIncomes.any { it.masjidId == m.masjidId } }
    val missingReports = (activeCount - reportsReceived).coerceAtLeast(0)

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

        item {
            EmeraldGradientHeaderCard(
                title = strings.hqDashboard,
                subtitle = "${user.name} • ${user.role.hierarchyLevel}",
                badgeText = selectedMonth
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = strings.netBalance,
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald100
                        )
                        Text(
                            text = SampleDataRepository.formatInr(consolidatedBalance),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Gold300
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = strings.totalDonations,
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald100
                        )
                        Text(
                            text = "+${SampleDataRepository.formatInr(totalIncome)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = PureWhite
                        )
                    }
                }
            }
        }

        if (activeAlertsCount > 0) {
            item {
                Card(
                    onClick = { onNavigate(AppRoute.NOTIFICATIONS) },
                    modifier = Modifier.fillMaxWidth().testTag("hq_active_alerts_banner"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (criticalAlertsCount > 0) StatusRejectedBg else StatusPendingBg
                    ),
                    border = BorderStroke(
                        1.2.dp,
                        if (criticalAlertsCount > 0) StatusRejected else Gold500
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Active alerts",
                            tint = if (criticalAlertsCount > 0) StatusRejected else StatusPending
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$activeAlertsCount Active Admin Alert(s)${if (criticalAlertsCount > 0) " • $criticalAlertsCount Critical" else ""}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Emerald900
                            )
                            if (!topAlertTitle.isNullOrBlank()) {
                                Text(
                                    text = topAlertTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimaryLight
                                )
                            }
                        }
                        StatusBadge(
                            text = "Open Alerts",
                            tone = if (criticalAlertsCount > 0) BadgeTone.REJECTED else BadgeTone.PENDING
                        )
                    }
                }
            }
        }

        // Month & State Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SampleDataRepository.availableMonths.forEach { month ->
                        FilterChip(
                            selected = month == selectedMonth,
                            onClick = { onSelectMonth(month) },
                            label = { Text(month) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    states.forEach { st ->
                        FilterChip(
                            selected = st == stateFilter,
                            onClick = { onSelectStateFilter(st) },
                            label = { Text(st) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }
        }

        // KPI Grid (2x2 + 2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        label = strings.totalMasjids,
                        value = "${masjids.size}",
                        icon = Icons.Default.Mosque,
                        accentColor = Emerald800,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppRoute.MY_MASJID) }
                    )
                    KpiMetricCard(
                        label = strings.activeBranches,
                        value = "$activeCount",
                        icon = Icons.Default.Verified,
                        accentColor = StatusApproved,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        label = strings.monthlyReportsLabel,
                        value = "$reportsReceived / $activeCount",
                        icon = Icons.Default.ReceiptLong,
                        accentColor = Emerald600,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppRoute.REPORTS) }
                    )
                    KpiMetricCard(
                        label = strings.missingReportsLabel,
                        value = "$missingReports",
                        icon = Icons.Default.WarningAmber,
                        accentColor = StatusPending,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        label = strings.pendingApprovals,
                        value = "${pendingExpenseCount + pendingRegistrations.size}",
                        icon = Icons.Default.Approval,
                        accentColor = Gold600,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppRoute.ACCOUNTS) }
                    )
                    KpiMetricCard(
                        label = strings.totalExpenses,
                        value = SampleDataRepository.formatInr(totalApprovedExpense),
                        icon = Icons.Default.Payments,
                        accentColor = StatusInfo,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppRoute.ACCOUNTS) }
                    )
                }
            }
        }

        // Confidential summary notice (non-exposing)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Shield, contentDescription = "Privacy notice", tint = Emerald800)
                    Text(
                        text = "HQ Governance Summary: Construction, Maintenance & Emergency modules activate in Phase 3. Confidential Talaq case count (2 restricted, Phase 4) — details hidden from general dashboards.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Pending Registrations Approval Queue
        if (pendingRegistrations.isNotEmpty()) {
            item {
                SectionTitleRow(title = strings.pendingRegistrations)
            }
            items(pendingRegistrations, key = { it.masjidId }) { pending ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, Gold500)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pending.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${pending.masjidId} • ${pending.city}, ${pending.district}, ${pending.state}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(pending.status.label, BadgeTone.PENDING)
                        }
                        Text(
                            "Imam: ${pending.imamName} • Chairman: ${pending.chairmanName} • Capacity: ${pending.prayerHallCapacity}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (user.role.canApproveRegistrations) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onApproveMasjid(pending.masjidId, RegistrationStatus.APPROVED) },
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusApproved),
                                    modifier = Modifier.weight(1f).testTag("hq_approve_${pending.masjidId}")
                                ) {
                                    Text(strings.approve)
                                }
                                OutlinedButton(
                                    onClick = { onApproveMasjid(pending.masjidId, RegistrationStatus.NEEDS_CORRECTION) },
                                    modifier = Modifier.weight(1f).testTag("hq_clarify_${pending.masjidId}")
                                ) {
                                    Text(strings.requestCorrection)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Branch Status Directory & Financial Charts Shortcuts
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { onNavigate(AppRoute.FINANCE_DASHBOARD) },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("hq_open_finance_charts_button")
                ) {
                    Icon(Icons.Default.BarChart, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.openFinancialDashboard)
                }
                OutlinedButton(
                    onClick = { onNavigate(AppRoute.LOCATOR) },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("hq_open_branches_map_button")
                ) {
                    Icon(Icons.Default.TravelExplore, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${strings.masjidLocatorTitle} — Google Maps Pins & Filters")
                }
            }
        }

        item {
            SectionTitleRow(
                title = "Branch Status Overview (${filteredMasjids.size})",
                actionLabel = strings.registerMasjid,
                onActionClick = { onNavigate(AppRoute.MY_MASJID) }
            )
        }

        items(filteredMasjids, key = { it.masjidId }) { branch ->
            val photoSub = photoSubmissions.firstOrNull {
                it.masjidId == branch.masjidId && it.monthKey == selectedMonth
            }
            val mandatoryDone = photoSub?.records?.keys?.count { it.isMandatory } ?: 0
            val branchInc = monthIncomes.filter { it.masjidId == branch.masjidId }.sumOf { it.amountInr }
            val branchExp = monthExpenses.filter { it.masjidId == branch.masjidId && it.approvalStatus == ExpenseApprovalStatus.APPROVED }.sumOf { it.totalAmountInr }
            val branchBal = branch.openingBalanceInr + branchInc - branchExp

            Card(
                onClick = {
                    onSelectBranchForDrilldown(branch.masjidId)
                    onNavigate(AppRoute.ACCOUNTS)
                },
                modifier = Modifier.fillMaxWidth().testTag("hq_branch_card_${branch.masjidId}"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(branch.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${branch.masjidId} • ${branch.city}, ${branch.state}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusBadge(
                            text = branch.status.label,
                            tone = when (branch.status) {
                                RegistrationStatus.APPROVED -> BadgeTone.APPROVED
                                RegistrationStatus.PENDING_HQ -> BadgeTone.PENDING
                                RegistrationStatus.NEEDS_CORRECTION -> BadgeTone.REJECTED
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Photos: $mandatoryDone/4 sides (${photoSub?.status?.label ?: "Pending"})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (mandatoryDone == 4) StatusApproved else StatusPending
                        )
                        Text(
                            "Balance: ${SampleDataRepository.formatInr(branchBal)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Recent Audit Trail
        item {
            SectionTitleRow(
                title = strings.activityAuditLog,
                actionLabel = "View All",
                onActionClick = { onNavigate(AppRoute.SETTINGS) }
            )
        }
        items(auditLogs.take(4), key = { it.id }) { log ->
            AuditLogCard(entry = log)
        }
    }
}
