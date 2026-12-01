package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BranchThresholdStatus
import com.example.data.NotificationAlertEngine
import com.example.data.SampleDataRepository
import com.example.localization.LocalAppStrings
import com.example.model.*
import com.example.notifications.MasjidNotificationHelper
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private enum class AlertFilterOption(val label: String) {
    ALL("All"),
    CRITICAL("Critical"),
    THRESHOLDS("Thresholds"),
    PAYMENTS("Due Payments"),
    OTHER("Other")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    user: DemoUser,
    masjid: MasjidBranch,
    allMasjids: List<MasjidBranch>,
    expenses: List<ExpenseEntry>,
    selectedMonth: String,
    alerts: List<AdminNotificationAlert>,
    thresholdRules: List<ExpenseThresholdRule>,
    paymentObligations: List<CriticalPaymentObligation>,
    osNotificationsEnabled: Boolean,
    onToggleOsNotifications: (Boolean) -> Unit,
    onPushToOsTray: (Context) -> Unit,
    onMarkAlertRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDismissAlert: (String) -> Unit,
    onNavigateToRoute: (AppRoute) -> Unit,
    onSaveThreshold: (
        masjidId: String?,
        monthlyLimitInr: Double,
        warningRatio: Double,
        includePendingBills: Boolean,
        isEnabled: Boolean
    ) -> Unit,
    onAddPaymentObligation: (
        masjidId: String,
        title: String,
        category: ExpenseCategory,
        vendorOrPayee: String,
        amountInr: Double,
        dueDate: String,
        reminderDaysBefore: Int,
        isCritical: Boolean,
        notes: String
    ) -> Unit,
    onMarkPaymentPaid: (String) -> Unit,
    onIssueCustomAlert: (
        masjidId: String?,
        title: String,
        message: String,
        severity: AlertSeverity,
        category: AlertCategory,
        targetRoute: AppRoute
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedFilter by remember { mutableStateOf(AlertFilterOption.ALL) }

    var hasOsPermission by remember {
        mutableStateOf(MasjidNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasOsPermission = granted
        if (granted) {
            onToggleOsNotifications(true)
            onPushToOsTray(context)
        }
    }

    var editingThresholdTarget by remember { mutableStateOf<BranchThresholdStatus?>(null) }
    var showThresholdDialog by remember { mutableStateOf(false) }
    var showAddPaymentDialog by remember { mutableStateOf(false) }
    var showCustomAlertDialog by remember { mutableStateOf(false) }

    val activeAlerts = remember(alerts) { alerts.filter { !it.isDismissed } }
    val unreadCount = remember(activeAlerts) { activeAlerts.count { !it.isRead } }
    val criticalCount = remember(activeAlerts) { activeAlerts.count { it.severity == AlertSeverity.CRITICAL } }

    val filteredAlerts = remember(activeAlerts, selectedFilter) {
        when (selectedFilter) {
            AlertFilterOption.ALL -> activeAlerts
            AlertFilterOption.CRITICAL -> activeAlerts.filter { it.severity == AlertSeverity.CRITICAL }
            AlertFilterOption.THRESHOLDS -> activeAlerts.filter { it.category == AlertCategory.EXPENSE_THRESHOLD }
            AlertFilterOption.PAYMENTS -> activeAlerts.filter { it.category == AlertCategory.PAYMENT_DUE }
            AlertFilterOption.OTHER -> activeAlerts.filter {
                it.category != AlertCategory.EXPENSE_THRESHOLD && it.category != AlertCategory.PAYMENT_DUE
            }
        }
    }

    val scopedMasjids = remember(user, masjid, allMasjids) {
        if (user.role.canViewAllBranches) allMasjids else listOf(masjid)
    }

    val thresholdStatuses = remember(scopedMasjids, expenses, thresholdRules, selectedMonth, user.role) {
        NotificationAlertEngine.evaluateThresholdStatuses(
            masjids = scopedMasjids,
            expenses = expenses,
            thresholdRules = thresholdRules,
            monthKey = selectedMonth,
            includeConsolidatedHq = user.role.canViewAllBranches
        )
    }

    val scopedObligations = remember(paymentObligations, user.role, masjid.masjidId) {
        if (user.role.canViewAllBranches) {
            paymentObligations
        } else {
            paymentObligations.filter { it.masjidId == masjid.masjidId }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            EmeraldGradientHeaderCard(
                title = strings.notificationsCenterTitle,
                subtitle = if (user.role.canViewAllBranches) {
                    "All Branches • Thresholds, Due Dates & Admin Notices"
                } else {
                    "${masjid.name} (${masjid.masjidId}) • $selectedMonth"
                },
                badgeText = "$unreadCount Unread"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Active Priority Alerts",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald100
                        )
                        Text(
                            text = "${activeAlerts.size} Total • $criticalCount Critical",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (criticalCount > 0) Gold300 else PureWhite
                        )
                    }
                    Surface(
                        color = PureWhite.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${scopedObligations.count { !it.isPaid }} Due Items",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Android System Notification Tray Card (with Android 13+ POST_NOTIFICATIONS flow)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = "System tray notifications",
                                tint = Emerald800
                            )
                            Column {
                                Text(
                                    text = "Android Notification Tray Alerts",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (hasOsPermission) {
                                        "Channel alerts active for threshold breaches, due bills & admin notices."
                                    } else {
                                        "Grant notification permission to receive Android system tray alerts."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = osNotificationsEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasOsPermission) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onToggleOsNotifications(enabled)
                                }
                            },
                            modifier = Modifier.testTag("notif_os_toggle")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasOsPermission) {
                            Button(
                                onClick = {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Gold600),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("notif_request_permission_button")
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Allow Notifications")
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasOsPermission) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onPushToOsTray(context)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("notif_push_tray_button")
                        ) {
                            Icon(Icons.Default.SendAndArchive, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Push Alerts to Notification Tray", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // 3 Material 3 Tabs
        item {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = Emerald800
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = "Alerts (${activeAlerts.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("notif_tab_alerts")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = "Thresholds",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("notif_tab_thresholds")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Text(
                            text = "Due Bills (${scopedObligations.count { !it.isPaid }})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("notif_tab_payments")
                )
            }
        }

        when (selectedTab) {
            0 -> {
                // Tab 0: Active Alerts
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onMarkAllRead,
                            enabled = unreadCount > 0,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("notif_mark_all_read")
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.markAllRead, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (!user.role.isReadOnly) {
                            Button(
                                onClick = { showCustomAlertDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("notif_issue_custom_alert_button")
                            ) {
                                Icon(Icons.Default.Campaign, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.issueCustomAlert, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AlertFilterOption.entries.forEach { option ->
                            FilterChip(
                                selected = selectedFilter == option,
                                onClick = { selectedFilter = option },
                                label = { Text(option.label) },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("notif_filter_${option.name.lowercase()}")
                            )
                        }
                    }
                }

                if (filteredAlerts.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = "All alerts cleared",
                                    tint = StatusApproved,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "No Active Alerts in This View",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "All monitored thresholds, payment schedules, and notices are up to date.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredAlerts, key = { it.id }) { alert ->
                        AdminAlertCard(
                            alert = alert,
                            onAction = {
                                onMarkAlertRead(alert.id)
                                if (alert.targetRoute == AppRoute.NOTIFICATIONS &&
                                    alert.category == AlertCategory.PAYMENT_DUE
                                ) {
                                    selectedTab = 2
                                } else if (alert.targetRoute != AppRoute.NOTIFICATIONS) {
                                    onNavigateToRoute(alert.targetRoute)
                                }
                            },
                            onDismiss = { onDismissAlert(alert.id) }
                        )
                    }
                }
            }

            1 -> {
                // Tab 1: Expense Thresholds
                item {
                    SectionTitleRow(
                        title = strings.expenseThresholdsTitle,
                        actionLabel = if (!user.role.isReadOnly) "Configure Rule" else null,
                        onActionClick = if (!user.role.isReadOnly) {
                            {
                                editingThresholdTarget = thresholdStatuses.firstOrNull()
                                showThresholdDialog = true
                            }
                        } else null
                    )
                }

                item {
                    Text(
                        text = "Automatically monitors monthly expenditure against HQ or branch budget ceilings for $selectedMonth.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                items(thresholdStatuses, key = { it.masjidId ?: "HQ_ALL" }) { status ->
                    ThresholdStatusCard(
                        status = status,
                        canEdit = !user.role.isReadOnly,
                        onEdit = {
                            editingThresholdTarget = status
                            showThresholdDialog = true
                        }
                    )
                }
            }

            2 -> {
                // Tab 2: Critical Payment Due Dates
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.paymentRemindersTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (!user.role.isReadOnly) {
                            Button(
                                onClick = { showAddPaymentDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("add_payment_obligation_button")
                            ) {
                                Icon(Icons.Default.AddAlert, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Schedule Due Bill")
                            }
                        }
                    }
                }

                if (scopedObligations.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Text(
                                text = "No payment obligations scheduled for this branch.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(scopedObligations, key = { it.id }) { obligation ->
                        val branchName = allMasjids.firstOrNull { it.masjidId == obligation.masjidId }?.name
                            ?: obligation.masjidId
                        PaymentObligationCard(
                            obligation = obligation,
                            branchName = branchName,
                            canMarkPaid = !user.role.isReadOnly && !obligation.isPaid,
                            onMarkPaid = { onMarkPaymentPaid(obligation.id) }
                        )
                    }
                }
            }
        }
    }

    if (showThresholdDialog) {
        ConfigureThresholdDialog(
            scopedMasjids = scopedMasjids,
            canEditHqConsolidated = user.role.canViewAllBranches,
            initialStatus = editingThresholdTarget,
            thresholdRules = thresholdRules,
            onDismiss = { showThresholdDialog = false },
            onSave = { targetMasjidId, limit, warnRatio, includePending, enabled ->
                onSaveThreshold(targetMasjidId, limit, warnRatio, includePending, enabled)
                showThresholdDialog = false
            }
        )
    }

    if (showAddPaymentDialog) {
        SchedulePaymentObligationDialog(
            scopedMasjids = scopedMasjids,
            defaultMasjidId = masjid.masjidId,
            onDismiss = { showAddPaymentDialog = false },
            onSubmit = { targetMasjidId, title, cat, vendor, amount, dueDate, reminderDays, isCrit, notes ->
                onAddPaymentObligation(
                    targetMasjidId,
                    title,
                    cat,
                    vendor,
                    amount,
                    dueDate,
                    reminderDays,
                    isCrit,
                    notes
                )
                showAddPaymentDialog = false
            }
        )
    }

    if (showCustomAlertDialog) {
        IssueCustomAlertDialog(
            scopedMasjids = scopedMasjids,
            canBroadcastAll = user.role.canViewAllBranches,
            defaultMasjidId = if (user.role.canViewAllBranches) null else masjid.masjidId,
            onDismiss = { showCustomAlertDialog = false },
            onSubmit = { targetMasjidId, title, message, severity, category, route ->
                onIssueCustomAlert(targetMasjidId, title, message, severity, category, route)
                showCustomAlertDialog = false
            }
        )
    }
}

@Composable
private fun AdminAlertCard(
    alert: AdminNotificationAlert,
    onAction: () -> Unit,
    onDismiss: () -> Unit
) {
    val badgeTone = when (alert.severity) {
        AlertSeverity.CRITICAL -> BadgeTone.REJECTED
        AlertSeverity.WARNING -> BadgeTone.PENDING
        AlertSeverity.INFO -> BadgeTone.INFO
    }
    val borderColor = when {
        alert.severity == AlertSeverity.CRITICAL -> StatusRejected.copy(alpha = 0.65f)
        !alert.isRead -> Gold500.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("alert_card_${alert.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (!alert.isRead) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            }
        ),
        border = BorderStroke(1.2.dp, borderColor)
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (!alert.isRead) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(
                                    if (alert.severity == AlertSeverity.CRITICAL) StatusRejected else Gold600
                                )
                        )
                    }
                    StatusBadge(text = alert.severity.label, tone = badgeTone)
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = alert.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dismiss_alert_${alert.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss alert ${alert.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = alert.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = alert.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = listOfNotNull(alert.masjidId, alert.timestamp).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onAction,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("action_alert_${alert.id}")
                ) {
                    Text(alert.actionLabel)
                }
            }
        }
    }
}

@Composable
private fun ThresholdStatusCard(
    status: BranchThresholdStatus,
    canEdit: Boolean,
    onEdit: () -> Unit
) {
    val pct = (status.utilizationRatio * 100f).roundToInt().coerceAtLeast(0)
    val warnPct = (status.warningRatio * 100.0).roundToInt()
    val (statusLabel, badgeTone, progressColor) = when {
        !status.isEnabled -> Triple("Paused", BadgeTone.INFO, MaterialTheme.colorScheme.outline)
        status.isExceeded -> Triple("Exceeded ($pct%)", BadgeTone.REJECTED, StatusRejected)
        status.isWarning -> Triple("Warning ($pct%)", BadgeTone.PENDING, StatusPending)
        else -> Triple("Healthy ($pct%)", BadgeTone.APPROVED, StatusApproved)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("threshold_card_${status.masjidId ?: "HQ_ALL"}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (status.isExceeded) 1.5.dp else 1.dp,
            color = if (status.isExceeded) StatusRejected else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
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
                Text(
                    text = status.scopeLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(text = statusLabel, tone = badgeTone)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Spent: ${SampleDataRepository.formatInr(status.spentInr)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = progressColor
                )
                Text(
                    text = "Limit: ${SampleDataRepository.formatInr(status.limitInr)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LinearProgressIndicator(
                progress = { status.utilizationRatio.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp),
                color = progressColor
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Warning at $warnPct% • ${if (status.includePendingBills) "Includes pending bills" else "Approved bills only"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (canEdit) {
                    TextButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("edit_threshold_${status.masjidId ?: "HQ_ALL"}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit Limit")
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentObligationCard(
    obligation: CriticalPaymentObligation,
    branchName: String,
    canMarkPaid: Boolean,
    onMarkPaid: () -> Unit
) {
    val (status, daysRemaining) = remember(obligation) {
        NotificationAlertEngine.computeObligationStatus(obligation)
    }
    val tone = when (status) {
        PaymentObligationStatus.OVERDUE -> BadgeTone.REJECTED
        PaymentObligationStatus.DUE_SOON -> BadgeTone.PENDING
        PaymentObligationStatus.UPCOMING -> BadgeTone.INFO
        PaymentObligationStatus.PAID -> BadgeTone.APPROVED
    }
    val dueHint = when (status) {
        PaymentObligationStatus.PAID -> "Settled & recorded"
        PaymentObligationStatus.OVERDUE -> "${-(daysRemaining ?: 1)} day(s) overdue"
        PaymentObligationStatus.DUE_SOON -> when (daysRemaining) {
            0 -> "Due TODAY"
            1 -> "Due TOMORROW"
            else -> "Due in $daysRemaining day(s)"
        }
        PaymentObligationStatus.UPCOMING -> daysRemaining?.let { "Due in $it day(s)" } ?: "Scheduled"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_obligation_card_${obligation.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (status == PaymentObligationStatus.OVERDUE) 1.5.dp else 1.dp,
            color = if (status == PaymentObligationStatus.OVERDUE) StatusRejected else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = obligation.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$branchName • ${obligation.category.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(text = status.label, tone = tone)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Payee: ${obligation.vendorOrPayee}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = SampleDataRepository.formatInr(obligation.amountInr),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Emerald800
                )
            }

            if (obligation.notes.isNotBlank()) {
                Text(
                    text = obligation.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Due: ${obligation.dueDate} ($dueHint)${if (obligation.isCritical) " • Critical" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (status == PaymentObligationStatus.OVERDUE) StatusRejected else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (canMarkPaid) {
                    Button(
                        onClick = onMarkPaid,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusApproved),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mark_payment_paid_${obligation.id}")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Mark Paid")
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigureThresholdDialog(
    scopedMasjids: List<MasjidBranch>,
    canEditHqConsolidated: Boolean,
    initialStatus: BranchThresholdStatus?,
    thresholdRules: List<ExpenseThresholdRule>,
    onDismiss: () -> Unit,
    onSave: (
        masjidId: String?,
        monthlyLimitInr: Double,
        warningRatio: Double,
        includePendingBills: Boolean,
        isEnabled: Boolean
    ) -> Unit
) {
    var selectedMasjidId by remember {
        mutableStateOf(
            initialStatus?.masjidId ?: if (canEditHqConsolidated) null else scopedMasjids.firstOrNull()?.masjidId
        )
    }
    val existingRule = remember(selectedMasjidId, thresholdRules) {
        thresholdRules.firstOrNull { it.masjidId == selectedMasjidId }
    }
    var limitInput by remember(selectedMasjidId) {
        mutableStateOf(
            (existingRule?.monthlyLimitInr ?: initialStatus?.limitInr ?: 55000.0).roundToInt().toString()
        )
    }
    var warningPercentInput by remember(selectedMasjidId) {
        mutableStateOf(
            (((existingRule?.warningRatio ?: initialStatus?.warningRatio ?: 0.80) * 100.0).roundToInt()).toString()
        )
    }
    var includePending by remember(selectedMasjidId) {
        mutableStateOf(existingRule?.includePendingBills ?: initialStatus?.includePendingBills ?: true)
    }
    var enabled by remember(selectedMasjidId) {
        mutableStateOf(existingRule?.isEnabled ?: initialStatus?.isEnabled ?: true)
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Monthly Expense Threshold") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Branch or HQ Ceiling", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (canEditHqConsolidated) {
                        FilterChip(
                            selected = selectedMasjidId == null,
                            onClick = { selectedMasjidId = null },
                            label = { Text("HQ Consolidated") },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                    scopedMasjids.forEach { branch ->
                        FilterChip(
                            selected = selectedMasjidId == branch.masjidId,
                            onClick = { selectedMasjidId = branch.masjidId },
                            label = { Text(branch.name) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = limitInput,
                    onValueChange = { limitInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Monthly Expense Limit (INR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("threshold_limit_input")
                )

                OutlinedTextField(
                    value = warningPercentInput,
                    onValueChange = { warningPercentInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Early Warning Trigger (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("threshold_warning_pct_input")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(70, 80, 85, 90).forEach { pct ->
                        FilterChip(
                            selected = warningPercentInput == pct.toString(),
                            onClick = { warningPercentInput = pct.toString() },
                            label = { Text("$pct%") },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include Pending Committee Bills", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = includePending, onCheckedChange = { includePending = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Threshold Rule Active", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = StatusRejected, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val limit = limitInput.toDoubleOrNull()
                    val warnPct = warningPercentInput.toIntOrNull()
                    if (limit == null || limit < 1000.0) {
                        errorMsg = "Enter a monthly limit of at least ₹1,000."
                        return@Button
                    }
                    if (warnPct == null || warnPct !in 50..99) {
                        errorMsg = "Warning trigger must be between 50% and 99%."
                        return@Button
                    }
                    onSave(selectedMasjidId, limit, warnPct / 100.0, includePending, enabled)
                },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("save_threshold_dialog_button")
            ) {
                Text("Save Threshold")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SchedulePaymentObligationDialog(
    scopedMasjids: List<MasjidBranch>,
    defaultMasjidId: String,
    onDismiss: () -> Unit,
    onSubmit: (
        masjidId: String,
        title: String,
        category: ExpenseCategory,
        vendorOrPayee: String,
        amountInr: Double,
        dueDate: String,
        reminderDaysBefore: Int,
        isCritical: Boolean,
        notes: String
    ) -> Unit
) {
    val quickDates = remember {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        listOf(0, 2, 5, 14).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
            val label = when (offset) {
                0 -> "Today"
                else -> "+${offset}d"
            }
            label to fmt.format(cal.time)
        }
    }

    var selectedMasjidId by remember { mutableStateOf(defaultMasjidId) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ExpenseCategory.ELECTRICITY) }
    var vendor by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(quickDates[1].second) }
    var reminderDaysText by remember { mutableStateOf("3") }
    var isCritical by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Critical Payment Reminder") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (scopedMasjids.size > 1) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        scopedMasjids.forEach { branch ->
                            FilterChip(
                                selected = selectedMasjidId == branch.masjidId,
                                onClick = { selectedMasjidId = branch.masjidId },
                                label = { Text(branch.name) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Payment Title (e.g., Water Utility Bill)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_title_input")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        ExpenseCategory.ELECTRICITY,
                        ExpenseCategory.WATER,
                        ExpenseCategory.IMAM_SALARY,
                        ExpenseCategory.REPAIRS,
                        ExpenseCategory.MAINTENANCE,
                        ExpenseCategory.CONSTRUCTION
                    ).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = vendor,
                    onValueChange = { vendor = it },
                    label = { Text("Payee / Vendor") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_vendor_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Amount (INR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input")
                )

                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Due Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_due_date_input")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickDates.forEach { (label, dateVal) ->
                        FilterChip(
                            selected = dueDate == dateVal,
                            onClick = { dueDate = dateVal },
                            label = { Text(label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = reminderDaysText,
                    onValueChange = { reminderDaysText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Remind Days Before Due Date") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Penalty Info (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mark as Critical Payment", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = isCritical, onCheckedChange = { isCritical = it })
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = StatusRejected, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (title.trim().length < 2) {
                        errorMsg = "Enter a valid payment title."
                        return@Button
                    }
                    if (amt == null || amt <= 0.0) {
                        errorMsg = "Enter a positive payment amount."
                        return@Button
                    }
                    if (NotificationAlertEngine.daysBetweenDates(SampleDataRepository.currentDate(), dueDate) == null) {
                        errorMsg = "Use YYYY-MM-DD date format (e.g., 2026-12-01)."
                        return@Button
                    }
                    val leadDays = (reminderDaysText.toIntOrNull() ?: 3).coerceIn(0, 60)
                    onSubmit(
                        selectedMasjidId,
                        title.trim(),
                        category,
                        vendor.trim(),
                        amt,
                        dueDate.trim(),
                        leadDays,
                        isCritical,
                        notes.trim()
                    )
                },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("save_payment_obligation_button")
            ) {
                Text("Schedule Reminder")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun IssueCustomAlertDialog(
    scopedMasjids: List<MasjidBranch>,
    canBroadcastAll: Boolean,
    defaultMasjidId: String?,
    onDismiss: () -> Unit,
    onSubmit: (
        masjidId: String?,
        title: String,
        message: String,
        severity: AlertSeverity,
        category: AlertCategory,
        targetRoute: AppRoute
    ) -> Unit
) {
    var selectedMasjidId by remember { mutableStateOf(defaultMasjidId) }
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf(AlertSeverity.WARNING) }
    var category by remember { mutableStateOf(AlertCategory.GOVERNANCE_NOTICE) }
    var targetRoute by remember { mutableStateOf(AppRoute.NOTIFICATIONS) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Issue Admin Alert / Broadcast") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Target Scope", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (canBroadcastAll) {
                        FilterChip(
                            selected = selectedMasjidId == null,
                            onClick = { selectedMasjidId = null },
                            label = { Text("All Branches") },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                    scopedMasjids.forEach { branch ->
                        FilterChip(
                            selected = selectedMasjidId == branch.masjidId,
                            onClick = { selectedMasjidId = branch.masjidId },
                            label = { Text(branch.name) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Alert Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_alert_title_input")
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Reason / Instructions") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_alert_message_input")
                )

                Text("Severity", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AlertSeverity.entries.forEach { sev ->
                        FilterChip(
                            selected = severity == sev,
                            onClick = { severity = sev },
                            label = { Text(sev.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                Text("Reason Category", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AlertCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                targetRoute = when (cat) {
                                    AlertCategory.EXPENSE_THRESHOLD -> AppRoute.FINANCE_DASHBOARD
                                    AlertCategory.PAYMENT_DUE -> AppRoute.NOTIFICATIONS
                                    AlertCategory.APPROVAL_REQUIRED -> AppRoute.ACCOUNTS
                                    AlertCategory.INSPECTION_OVERDUE -> AppRoute.PHOTOS
                                    AlertCategory.GOVERNANCE_NOTICE -> AppRoute.HOME
                                }
                            },
                            label = { Text(cat.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = StatusRejected, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().length < 3 || message.trim().length < 5) {
                        errorMsg = "Enter both a concise title (3+ chars) and reason details (5+ chars)."
                        return@Button
                    }
                    onSubmit(selectedMasjidId, title.trim(), message.trim(), severity, category, targetRoute)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("submit_custom_alert_button")
            ) {
                Text("Send Alert")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}
