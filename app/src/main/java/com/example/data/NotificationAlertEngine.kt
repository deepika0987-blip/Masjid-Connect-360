package com.example.data

import com.example.model.AdminNotificationAlert
import com.example.model.AlertCategory
import com.example.model.AlertSeverity
import com.example.model.AppRoute
import com.example.model.CriticalPaymentObligation
import com.example.model.DemoUser
import com.example.model.ExpenseApprovalStatus
import com.example.model.ExpenseEntry
import com.example.model.ExpenseThresholdRule
import com.example.model.HqCircular
import com.example.model.InspectionStatus
import com.example.model.MasjidBranch
import com.example.model.MonthlyPhotoSubmission
import com.example.model.PaymentObligationStatus
import com.example.model.PhotoSlot
import com.example.model.RegistrationStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class BranchThresholdStatus(
    val masjidId: String?,
    val scopeLabel: String,
    val spentInr: Double,
    val limitInr: Double,
    val warningRatio: Double,
    val includePendingBills: Boolean,
    val isEnabled: Boolean,
    val utilizationRatio: Float
) {
    val isExceeded: Boolean get() = isEnabled && limitInr > 0 && spentInr >= limitInr
    val isWarning: Boolean get() = isEnabled && limitInr > 0 && !isExceeded && spentInr >= limitInr * warningRatio
}

object NotificationAlertEngine {

    private val dateFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    }

    fun daysBetweenDates(fromYyyyMmDd: String, toYyyyMmDd: String): Int? {
        return runCatching {
            val fmt = dateFormat.get()!!
            val fromDate = fmt.parse(fromYyyyMmDd.trim()) ?: return null
            val toDate = fmt.parse(toYyyyMmDd.trim()) ?: return null
            val fromCal = Calendar.getInstance().apply {
                time = fromDate
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val toCal = Calendar.getInstance().apply {
                time = toDate
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val diffMillis = toCal.timeInMillis - fromCal.timeInMillis
            TimeUnit.MILLISECONDS.toDays(diffMillis).toInt()
        }.getOrNull()
    }

    fun computeObligationStatus(
        obligation: CriticalPaymentObligation,
        referenceDate: String = SampleDataRepository.currentDate()
    ): Pair<PaymentObligationStatus, Int?> {
        if (obligation.isPaid) return PaymentObligationStatus.PAID to null
        val daysRemaining = daysBetweenDates(referenceDate, obligation.dueDate)
        val status = when {
            daysRemaining == null -> PaymentObligationStatus.UPCOMING
            daysRemaining < 0 -> PaymentObligationStatus.OVERDUE
            daysRemaining <= obligation.reminderDaysBefore -> PaymentObligationStatus.DUE_SOON
            else -> PaymentObligationStatus.UPCOMING
        }
        return status to daysRemaining
    }

    fun evaluateThresholdStatuses(
        masjids: List<MasjidBranch>,
        expenses: List<ExpenseEntry>,
        thresholdRules: List<ExpenseThresholdRule>,
        monthKey: String,
        includeConsolidatedHq: Boolean
    ): List<BranchThresholdStatus> {
        val defaultRule = thresholdRules.firstOrNull { it.masjidId == null }
        val results = mutableListOf<BranchThresholdStatus>()

        if (includeConsolidatedHq && defaultRule != null) {
            val allMonthExpenses = expenses.filter {
                it.monthKey == monthKey && it.approvalStatus != ExpenseApprovalStatus.REJECTED &&
                    (defaultRule.includePendingBills || it.approvalStatus == ExpenseApprovalStatus.APPROVED)
            }.sumOf { it.totalAmountInr }
            val ratio = if (defaultRule.monthlyLimitInr > 0) {
                (allMonthExpenses / defaultRule.monthlyLimitInr).toFloat()
            } else 0f
            results += BranchThresholdStatus(
                masjidId = null,
                scopeLabel = "Central HQ Consolidated (${masjids.size} Branches)",
                spentInr = allMonthExpenses,
                limitInr = defaultRule.monthlyLimitInr,
                warningRatio = defaultRule.warningRatio,
                includePendingBills = defaultRule.includePendingBills,
                isEnabled = defaultRule.isEnabled,
                utilizationRatio = ratio
            )
        }

        masjids.forEach { branch ->
            val branchRule = thresholdRules.firstOrNull { it.masjidId == branch.masjidId }
                ?: defaultRule?.copy(
                    id = "THR-DERIVED-${branch.masjidId}",
                    masjidId = branch.masjidId,
                    monthlyLimitInr = (defaultRule.monthlyLimitInr / masjids.size.coerceAtLeast(1)).coerceAtLeast(25000.0)
                )
                ?: return@forEach

            val branchSpent = expenses.filter {
                it.masjidId == branch.masjidId &&
                    it.monthKey == monthKey &&
                    it.approvalStatus != ExpenseApprovalStatus.REJECTED &&
                    (branchRule.includePendingBills || it.approvalStatus == ExpenseApprovalStatus.APPROVED)
            }.sumOf { it.totalAmountInr }

            val ratio = if (branchRule.monthlyLimitInr > 0) {
                (branchSpent / branchRule.monthlyLimitInr).toFloat()
            } else 0f

            results += BranchThresholdStatus(
                masjidId = branch.masjidId,
                scopeLabel = "${branch.name} (${branch.masjidId})",
                spentInr = branchSpent,
                limitInr = branchRule.monthlyLimitInr,
                warningRatio = branchRule.warningRatio,
                includePendingBills = branchRule.includePendingBills,
                isEnabled = branchRule.isEnabled,
                utilizationRatio = ratio
            )
        }

        return results
    }

    fun evaluateAlerts(
        currentUser: DemoUser?,
        masjids: List<MasjidBranch>,
        expenses: List<ExpenseEntry>,
        photoSubmissions: List<MonthlyPhotoSubmission>,
        circulars: List<HqCircular>,
        thresholdRules: List<ExpenseThresholdRule>,
        paymentObligations: List<CriticalPaymentObligation>,
        customAlerts: List<AdminNotificationAlert>,
        existingAlerts: List<AdminNotificationAlert>,
        selectedMonth: String,
        referenceDate: String = SampleDataRepository.currentDate(),
        nowTimestamp: String = SampleDataRepository.currentTimestamp()
    ): List<AdminNotificationAlert> {
        val canViewAll = currentUser?.role?.canViewAllBranches ?: true
        val scopedMasjidId = if (canViewAll) null else currentUser?.assignedMasjidId
        val visibleMasjids = if (scopedMasjidId == null) {
            masjids
        } else {
            masjids.filter { it.masjidId == scopedMasjidId }
        }
        val previousByRuleKey = existingAlerts.associateBy { it.ruleKey }

        val generated = mutableListOf<AdminNotificationAlert>()

        fun emit(
            ruleKey: String,
            masjidId: String?,
            title: String,
            message: String,
            category: AlertCategory,
            severity: AlertSeverity,
            targetRoute: AppRoute,
            actionLabel: String,
            timestamp: String = nowTimestamp
        ) {
            val prev = previousByRuleKey[ruleKey]
            generated += AdminNotificationAlert(
                id = prev?.id ?: "ALT-${ruleKey.hashCode().toUInt().toString(16)}",
                ruleKey = ruleKey,
                masjidId = masjidId,
                title = title,
                message = message,
                category = category,
                severity = severity,
                timestamp = prev?.timestamp ?: timestamp,
                targetRoute = targetRoute,
                isRead = prev?.isRead ?: false,
                isDismissed = prev?.isDismissed ?: false,
                actionLabel = actionLabel
            )
        }

        // 1. Expense Threshold Breach & Early-Warning Alerts
        val thresholdStatuses = evaluateThresholdStatuses(
            masjids = visibleMasjids,
            expenses = expenses,
            thresholdRules = thresholdRules,
            monthKey = selectedMonth,
            includeConsolidatedHq = canViewAll
        )
        thresholdStatuses.forEach { status ->
            if (!status.isEnabled || status.limitInr <= 0) return@forEach
            val pct = (status.utilizationRatio * 100f).roundToInt()
            val scopeKey = status.masjidId ?: "HQ_ALL"
            when {
                status.isExceeded -> {
                    val overage = status.spentInr - status.limitInr
                    emit(
                        ruleKey = "THRESHOLD_EXCEEDED_${scopeKey}_$selectedMonth",
                        masjidId = status.masjidId,
                        title = "Monthly Expense Threshold Exceeded",
                        message = "${status.scopeLabel} spent ${SampleDataRepository.formatInr(status.spentInr)} against a ${SampleDataRepository.formatInr(status.limitInr)} limit ($pct%, +${SampleDataRepository.formatInr(overage)} over).",
                        category = AlertCategory.EXPENSE_THRESHOLD,
                        severity = AlertSeverity.CRITICAL,
                        targetRoute = AppRoute.FINANCE_DASHBOARD,
                        actionLabel = "Inspect Spend"
                    )
                }
                status.isWarning -> {
                    val warnPct = (status.warningRatio * 100).roundToInt()
                    emit(
                        ruleKey = "THRESHOLD_WARN_${scopeKey}_$selectedMonth",
                        masjidId = status.masjidId,
                        title = "Approaching Expense Threshold ($pct%)",
                        message = "${status.scopeLabel} reached $pct% (${SampleDataRepository.formatInr(status.spentInr)}) of its ${SampleDataRepository.formatInr(status.limitInr)} limit (warning trigger: $warnPct%).",
                        category = AlertCategory.EXPENSE_THRESHOLD,
                        severity = AlertSeverity.WARNING,
                        targetRoute = AppRoute.FINANCE_DASHBOARD,
                        actionLabel = "View Charts"
                    )
                }
            }
        }

        // 2. Critical Payment Due-Date Alerts
        paymentObligations.filter { obl ->
            !obl.isPaid && (scopedMasjidId == null || obl.masjidId == scopedMasjidId)
        }.forEach { obl ->
            val branchName = masjids.firstOrNull { it.masjidId == obl.masjidId }?.name ?: obl.masjidId
            val (status, daysRemaining) = computeObligationStatus(obl, referenceDate)
            when (status) {
                PaymentObligationStatus.OVERDUE -> {
                    val overdueDays = -(daysRemaining ?: -1)
                    emit(
                        ruleKey = "PAYMENT_OVERDUE_${obl.id}",
                        masjidId = obl.masjidId,
                        title = "Overdue Payment: ${obl.title}",
                        message = "$branchName owes ${SampleDataRepository.formatInr(obl.amountInr)} to ${obl.vendorOrPayee}. Due ${obl.dueDate} ($overdueDays day(s) overdue).",
                        category = AlertCategory.PAYMENT_DUE,
                        severity = AlertSeverity.CRITICAL,
                        targetRoute = AppRoute.NOTIFICATIONS,
                        actionLabel = "Settle Due"
                    )
                }
                PaymentObligationStatus.DUE_SOON -> {
                    val dueText = when (daysRemaining) {
                        0 -> "due TODAY (${obl.dueDate})"
                        1 -> "due TOMORROW (${obl.dueDate})"
                        else -> "due in $daysRemaining days (${obl.dueDate})"
                    }
                    val severity = if (obl.isCritical && (daysRemaining ?: 99) <= 2) {
                        AlertSeverity.CRITICAL
                    } else {
                        AlertSeverity.WARNING
                    }
                    emit(
                        ruleKey = "PAYMENT_DUE_SOON_${obl.id}",
                        masjidId = obl.masjidId,
                        title = "Payment Due Soon: ${obl.title}",
                        message = "$branchName has a ${if (obl.isCritical) "critical " else ""}${obl.category.label} payment of ${SampleDataRepository.formatInr(obl.amountInr)} to ${obl.vendorOrPayee} $dueText.",
                        category = AlertCategory.PAYMENT_DUE,
                        severity = severity,
                        targetRoute = AppRoute.NOTIFICATIONS,
                        actionLabel = "View Due Item"
                    )
                }
                else -> Unit
            }
        }

        // 3. Pending Committee Expense Approvals
        val pendingExpenses = expenses.filter {
            it.monthKey == selectedMonth &&
                it.approvalStatus == ExpenseApprovalStatus.PENDING_COMMITTEE &&
                (scopedMasjidId == null || it.masjidId == scopedMasjidId)
        }
        if (pendingExpenses.isNotEmpty() && (currentUser?.role?.canApproveAccounts != false)) {
            val totalPendingAmt = pendingExpenses.sumOf { it.totalAmountInr }
            emit(
                ruleKey = "PENDING_APPROVALS_${scopedMasjidId ?: "HQ"}_$selectedMonth",
                masjidId = scopedMasjidId,
                title = "${pendingExpenses.size} Expense Bill(s) Awaiting Committee Signature",
                message = "Total pending value: ${SampleDataRepository.formatInr(totalPendingAmt)} for $selectedMonth. Chairman or Committee sign-off required.",
                category = AlertCategory.APPROVAL_REQUIRED,
                severity = AlertSeverity.WARNING,
                targetRoute = AppRoute.ACCOUNTS,
                actionLabel = "Approve Bills"
            )
        }

        // 4. Monthly Photo Inspection Missing Mandatory Sides or Rejected
        val mandatoryCount = PhotoSlot.entries.count { it.isMandatory }
        visibleMasjids.filter { it.status == RegistrationStatus.APPROVED }.forEach { branch ->
            val sub = photoSubmissions.firstOrNull {
                it.masjidId == branch.masjidId && it.monthKey == selectedMonth
            }
            val uploadedMandatory = sub?.records?.keys?.count { it.isMandatory } ?: 0
            if (sub?.status == InspectionStatus.REJECTED) {
                emit(
                    ruleKey = "PHOTO_REJECTED_${branch.masjidId}_$selectedMonth",
                    masjidId = branch.masjidId,
                    title = "Inspection Re-upload Requested (${branch.name})",
                    message = sub.inspectorComment.ifBlank { "Inspector requested updated inspection photos for $selectedMonth." },
                    category = AlertCategory.INSPECTION_OVERDUE,
                    severity = AlertSeverity.CRITICAL,
                    targetRoute = AppRoute.PHOTOS,
                    actionLabel = "Upload Photos"
                )
            } else if (uploadedMandatory < mandatoryCount) {
                emit(
                    ruleKey = "PHOTO_INCOMPLETE_${branch.masjidId}_$selectedMonth",
                    masjidId = branch.masjidId,
                    title = "Monthly 4-Side Photos Incomplete (${branch.name})",
                    message = "$uploadedMandatory/$mandatoryCount mandatory exterior photos submitted for $selectedMonth.",
                    category = AlertCategory.INSPECTION_OVERDUE,
                    severity = AlertSeverity.WARNING,
                    targetRoute = AppRoute.PHOTOS,
                    actionLabel = "Capture Sides"
                )
            }
        }

        // 5. Pending HQ Masjid Registrations
        if (currentUser?.role?.canApproveRegistrations == true) {
            val pendingRegs = masjids.filter { it.status == RegistrationStatus.PENDING_HQ }
            if (pendingRegs.isNotEmpty()) {
                emit(
                    ruleKey = "PENDING_REGISTRATIONS_${pendingRegs.size}",
                    masjidId = pendingRegs.first().masjidId,
                    title = "${pendingRegs.size} New Masjid Registration(s) Pending HQ Review",
                    message = "${pendingRegs.joinToString { it.name }} awaiting verification and Masjid ID activation.",
                    category = AlertCategory.GOVERNANCE_NOTICE,
                    severity = AlertSeverity.INFO,
                    targetRoute = AppRoute.MY_MASJID,
                    actionLabel = "Review Branches"
                )
            }
        }

        // 6. High-priority HQ Circulars
        circulars.filter { it.priority.equals("High", ignoreCase = true) }.forEach { circular ->
            emit(
                ruleKey = "HQ_CIRCULAR_${circular.id}",
                masjidId = null,
                title = circular.title,
                message = circular.message,
                category = AlertCategory.GOVERNANCE_NOTICE,
                severity = AlertSeverity.INFO,
                targetRoute = AppRoute.HOME,
                actionLabel = "Dashboard",
                timestamp = circular.date
            )
        }

        // 7. Admin-Issued Custom Alerts (filtered by branch scope if applicable)
        customAlerts.filter { scopedMasjidId == null || it.masjidId == null || it.masjidId == scopedMasjidId }
            .forEach { custom ->
                val prev = previousByRuleKey[custom.ruleKey]
                generated += custom.copy(
                    isRead = prev?.isRead ?: custom.isRead,
                    isDismissed = prev?.isDismissed ?: custom.isDismissed
                )
            }

        return generated
            .distinctBy { it.ruleKey }
            .sortedWith(
                compareBy<AdminNotificationAlert> { it.isDismissed }
                    .thenBy { it.isRead }
                    .thenBy { it.severity.priorityOrder }
            )
    }
}
