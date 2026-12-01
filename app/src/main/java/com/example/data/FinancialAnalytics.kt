package com.example.data

import com.example.model.ExpenseApprovalStatus
import com.example.model.ExpenseEntry
import com.example.model.IncomeEntry
import com.example.model.MasjidBranch
import com.example.model.PaymentMethod
import java.util.Locale
import kotlin.math.abs

data class MonthlyFinancialPoint(
    val monthKey: String,
    val shortLabel: String,
    val totalIncome: Double,
    val approvedExpense: Double,
    val pendingExpense: Double
) {
    val netSurplus: Double get() = totalIncome - approvedExpense
}

data class FinancialCategorySlice(
    val label: String,
    val amount: Double,
    val percentage: Float,
    val entryCount: Int
)

data class PaymentChannelShare(
    val method: PaymentMethod,
    val amount: Double,
    val percentage: Float
)

data class FinancialSummarySnapshot(
    val openingBalance: Double,
    val totalIncome: Double,
    val approvedExpenses: Double,
    val pendingExpenses: Double,
    val closingBalance: Double,
    val netMonthlySurplus: Double,
    val expenseToIncomeRatio: Float,
    val approvedBillCount: Int,
    val pendingBillCount: Int
)

object FinancialAnalytics {

    private val monthNameMap = mapOf(
        "01" to "Jan",
        "02" to "Feb",
        "03" to "Mar",
        "04" to "Apr",
        "05" to "May",
        "06" to "Jun",
        "07" to "Jul",
        "08" to "Aug",
        "09" to "Sep",
        "10" to "Oct",
        "11" to "Nov",
        "12" to "Dec"
    )

    fun shortMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val monthShort = monthNameMap[parts[1]] ?: parts[1]
        val yearShort = parts[0].takeLast(2)
        return "$monthShort '$yearShort"
    }

    fun computeSummarySnapshot(
        masjids: List<MasjidBranch>,
        selectedMasjidId: String?,
        monthKey: String,
        incomes: List<IncomeEntry>,
        expenses: List<ExpenseEntry>
    ): FinancialSummarySnapshot {
        val scopedMasjids = if (selectedMasjidId == null) {
            masjids
        } else {
            masjids.filter { it.masjidId == selectedMasjidId }
        }
        val opening = scopedMasjids.sumOf { it.openingBalanceInr }

        val scopedIncomes = incomes.filter {
            it.monthKey == monthKey && (selectedMasjidId == null || it.masjidId == selectedMasjidId)
        }
        val scopedExpenses = expenses.filter {
            it.monthKey == monthKey && (selectedMasjidId == null || it.masjidId == selectedMasjidId)
        }

        val totalIncome = scopedIncomes.sumOf { it.amountInr }
        val approvedList = scopedExpenses.filter { it.approvalStatus == ExpenseApprovalStatus.APPROVED }
        val pendingList = scopedExpenses.filter { it.approvalStatus == ExpenseApprovalStatus.PENDING_COMMITTEE }
        val approvedExp = approvedList.sumOf { it.totalAmountInr }
        val pendingExp = pendingList.sumOf { it.totalAmountInr }
        val closing = opening + totalIncome - approvedExp
        val netSurplus = totalIncome - approvedExp
        val ratio = if (totalIncome > 0.0) (approvedExp / totalIncome).toFloat().coerceIn(0f, 2f) else 0f

        return FinancialSummarySnapshot(
            openingBalance = opening,
            totalIncome = totalIncome,
            approvedExpenses = approvedExp,
            pendingExpenses = pendingExp,
            closingBalance = closing,
            netMonthlySurplus = netSurplus,
            expenseToIncomeRatio = ratio,
            approvedBillCount = approvedList.size,
            pendingBillCount = pendingList.size
        )
    }

    fun buildMonthlyTrend(
        monthsNewestFirst: List<String>,
        selectedMasjidId: String?,
        incomes: List<IncomeEntry>,
        expenses: List<ExpenseEntry>
    ): List<MonthlyFinancialPoint> {
        val chronological = monthsNewestFirst.sorted()
        return chronological.map { month ->
            val monthIncomes = incomes.filter {
                it.monthKey == month && (selectedMasjidId == null || it.masjidId == selectedMasjidId)
            }
            val monthExpenses = expenses.filter {
                it.monthKey == month && (selectedMasjidId == null || it.masjidId == selectedMasjidId)
            }
            MonthlyFinancialPoint(
                monthKey = month,
                shortLabel = shortMonthLabel(month),
                totalIncome = monthIncomes.sumOf { it.amountInr },
                approvedExpense = monthExpenses
                    .filter { it.approvalStatus == ExpenseApprovalStatus.APPROVED }
                    .sumOf { it.totalAmountInr },
                pendingExpense = monthExpenses
                    .filter { it.approvalStatus == ExpenseApprovalStatus.PENDING_COMMITTEE }
                    .sumOf { it.totalAmountInr }
            )
        }
    }

    fun buildIncomeCategorySlices(
        incomes: List<IncomeEntry>,
        selectedMasjidId: String?,
        monthKey: String
    ): List<FinancialCategorySlice> {
        val filtered = incomes.filter {
            it.monthKey == monthKey && (selectedMasjidId == null || it.masjidId == selectedMasjidId)
        }
        val total = filtered.sumOf { it.amountInr }
        if (total <= 0.0) return emptyList()

        return filtered.groupBy { it.category.label }
            .map { (label, entries) ->
                val sum = entries.sumOf { it.amountInr }
                FinancialCategorySlice(
                    label = label,
                    amount = sum,
                    percentage = ((sum / total) * 100.0).toFloat(),
                    entryCount = entries.size
                )
            }
            .sortedByDescending { it.amount }
    }

    fun buildExpenseCategorySlices(
        expenses: List<ExpenseEntry>,
        selectedMasjidId: String?,
        monthKey: String
    ): List<FinancialCategorySlice> {
        val filtered = expenses.filter {
            it.monthKey == monthKey &&
                (selectedMasjidId == null || it.masjidId == selectedMasjidId) &&
                it.approvalStatus != ExpenseApprovalStatus.REJECTED
        }
        val total = filtered.sumOf { it.totalAmountInr }
        if (total <= 0.0) return emptyList()

        return filtered.groupBy { it.category.label }
            .map { (label, entries) ->
                val sum = entries.sumOf { it.totalAmountInr }
                FinancialCategorySlice(
                    label = label,
                    amount = sum,
                    percentage = ((sum / total) * 100.0).toFloat(),
                    entryCount = entries.size
                )
            }
            .sortedByDescending { it.amount }
    }

    fun buildPaymentBreakdown(
        incomes: List<IncomeEntry>,
        selectedMasjidId: String?,
        monthKey: String
    ): List<PaymentChannelShare> {
        val filtered = incomes.filter {
            it.monthKey == monthKey && (selectedMasjidId == null || it.masjidId == selectedMasjidId)
        }
        val total = filtered.sumOf { it.amountInr }
        if (total <= 0.0) return emptyList()

        return filtered.groupBy { it.paymentMethod }
            .map { (method, entries) ->
                val sum = entries.sumOf { it.amountInr }
                PaymentChannelShare(
                    method = method,
                    amount = sum,
                    percentage = ((sum / total) * 100.0).toFloat()
                )
            }
            .sortedByDescending { it.amount }
    }

    fun formatCompactInr(amount: Double): String {
        val sign = if (amount < 0) "-" else ""
        val absVal = abs(amount)
        return when {
            absVal >= 100_000.0 -> "${sign}₹${String.format(Locale.US, "%.1fL", absVal / 100_000.0)}"
            absVal >= 1_000.0 -> "${sign}₹${String.format(Locale.US, "%.0fk", absVal / 1_000.0)}"
            else -> "${sign}₹${absVal.toInt()}"
        }
    }
}
