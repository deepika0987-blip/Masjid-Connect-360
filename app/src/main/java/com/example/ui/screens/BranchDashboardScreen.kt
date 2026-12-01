package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
fun BranchDashboardScreen(
    user: DemoUser,
    masjid: MasjidBranch,
    allMasjids: List<MasjidBranch>,
    incomes: List<IncomeEntry>,
    expenses: List<ExpenseEntry>,
    photoSubmission: MonthlyPhotoSubmission?,
    circulars: List<HqCircular>,
    selectedMonth: String,
    onSelectBranch: (String) -> Unit,
    onNavigate: (AppRoute) -> Unit,
    activeAlertsCount: Int = 0,
    criticalAlertsCount: Int = 0,
    topAlertTitle: String? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    val branchIncomes = incomes.filter { it.masjidId == masjid.masjidId && it.monthKey == selectedMonth }
    val branchExpenses = expenses.filter { it.masjidId == masjid.masjidId && it.monthKey == selectedMonth }

    val totalIncome = branchIncomes.sumOf { it.amountInr }
    val approvedExpenses = branchExpenses.filter { it.approvalStatus == ExpenseApprovalStatus.APPROVED }.sumOf { it.totalAmountInr }
    val pendingExpensesCount = branchExpenses.count { it.approvalStatus == ExpenseApprovalStatus.PENDING_COMMITTEE }
    val closingBalance = masjid.openingBalanceInr + totalIncome - approvedExpenses

    val mandatorySidesUploaded = photoSubmission?.records?.keys?.count { it.isMandatory } ?: 0
    val photoProgress = mandatorySidesUploaded / 4f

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
            BranchSelectorStrip(
                masjids = allMasjids,
                selectedBranchId = masjid.masjidId,
                canSwitchBranches = user.role.canViewAllBranches,
                onSelectBranch = onSelectBranch
            )
        }

        // Branch Hero Financial Card
        item {
            EmeraldGradientHeaderCard(
                title = masjid.name,
                subtitle = "${masjid.masjidId} • ${masjid.city}, ${masjid.state}",
                badgeText = selectedMonth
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
                            text = SampleDataRepository.formatInr(closingBalance),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Gold300
                        )
                    }
                    StatusBadge(
                        text = masjid.status.label,
                        tone = if (masjid.status == RegistrationStatus.APPROVED) BadgeTone.APPROVED else BadgeTone.PENDING
                    )
                }
            }
        }

        if (activeAlertsCount > 0) {
            item {
                Card(
                    onClick = { onNavigate(AppRoute.NOTIFICATIONS) },
                    modifier = Modifier.fillMaxWidth().testTag("branch_active_alerts_banner"),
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
                                text = "$activeAlertsCount Active Branch Alert(s)${if (criticalAlertsCount > 0) " • $criticalAlertsCount Critical" else ""}",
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
                            text = "Review",
                            tone = if (criticalAlertsCount > 0) BadgeTone.REJECTED else BadgeTone.PENDING
                        )
                    }
                }
            }
        }

        // 4 Simple KPI Tiles
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        label = strings.openingBalance,
                        value = SampleDataRepository.formatInr(masjid.openingBalanceInr),
                        icon = Icons.Default.AccountBalance,
                        accentColor = Emerald800,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = strings.totalDonations,
                        value = SampleDataRepository.formatInr(totalIncome),
                        icon = Icons.Default.TrendingUp,
                        accentColor = StatusApproved,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppRoute.ACCOUNTS) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        label = strings.totalExpenses,
                        value = SampleDataRepository.formatInr(approvedExpenses),
                        icon = Icons.Default.Receipt,
                        accentColor = StatusInfo,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppRoute.ACCOUNTS) }
                    )
                    KpiMetricCard(
                        label = strings.pendingApprovals,
                        value = "$pendingExpensesCount",
                        icon = Icons.Default.PendingActions,
                        accentColor = StatusPending,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppRoute.ACCOUNTS) }
                    )
                }
            }
        }

        // 4-Side Photo Submission Progress Card
        item {
            Card(
                onClick = { onNavigate(AppRoute.PHOTOS) },
                modifier = Modifier.fillMaxWidth().testTag("branch_photo_status_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.monthlyPhotoInspection,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        StatusBadge(
                            text = photoSubmission?.status?.label ?: "Pending",
                            tone = when (photoSubmission?.status) {
                                InspectionStatus.APPROVED -> BadgeTone.APPROVED
                                InspectionStatus.REJECTED -> BadgeTone.REJECTED
                                else -> BadgeTone.PENDING
                            }
                        )
                    }
                    LinearProgressIndicator(
                        progress = { photoProgress },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = if (mandatorySidesUploaded == 4) StatusApproved else Gold500
                    )
                    Text(
                        text = "$mandatorySidesUploaded of 4 mandatory exterior sides uploaded for $selectedMonth.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Quick Actions (Big accessible buttons for non-technical committee users)
        item {
            SectionTitleRow(title = "Quick Branch Actions")
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onNavigate(AppRoute.ACCOUNTS) },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                        modifier = Modifier.weight(1f).height(52.dp).testTag("branch_quick_accounts")
                    ) {
                        Icon(Icons.Default.AddCard, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.navAccounts, maxLines = 1)
                    }
                    Button(
                        onClick = { onNavigate(AppRoute.PHOTOS) },
                        colors = ButtonDefaults.buttonColors(containerColor = Gold600),
                        modifier = Modifier.weight(1f).height(52.dp).testTag("branch_quick_photos")
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.navPhotos, maxLines = 1)
                    }
                }
                FilledTonalButton(
                    onClick = { onNavigate(AppRoute.FINANCE_DASHBOARD) },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("branch_quick_finance_charts")
                ) {
                    Icon(Icons.Default.BarChart, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.openFinancialDashboard)
                }
                OutlinedButton(
                    onClick = { onNavigate(AppRoute.LOCATOR) },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("branch_quick_locator")
                ) {
                    Icon(Icons.Default.TravelExplore, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${strings.masjidLocatorTitle} (Google Maps)")
                }
                OutlinedButton(
                    onClick = { onNavigate(AppRoute.REPORTS) },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("branch_quick_reports")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${strings.exportPdf} / ${strings.exportExcel}")
                }
            }
        }

        // HQ Circulars
        item {
            SectionTitleRow(title = "HQ Circulars & Reminders")
        }
        items(circulars, key = { it.id }) { circular ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = circular.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        StatusBadge(
                            text = circular.priority,
                            tone = if (circular.priority == "High") BadgeTone.PENDING else BadgeTone.INFO
                        )
                    }
                    Text(
                        text = circular.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${circular.id} • ${circular.date}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
