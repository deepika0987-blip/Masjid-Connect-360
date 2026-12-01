package com.example.reports

import android.content.Context
import com.example.model.ExpenseEntry
import com.example.model.ExportedReportResult
import com.example.model.IncomeEntry
import com.example.model.MasjidBranch

/**
 * Compatibility facade delegating to [AndroidFinancialExportService].
 */
object ReportExporter {

    fun generateMonthlyPdf(
        context: Context,
        masjid: MasjidBranch,
        monthKey: String,
        incomes: List<IncomeEntry>,
        expenses: List<ExpenseEntry>
    ): ExportedReportResult = AndroidFinancialExportService(context).generatePdfSync(
        FinancialExportRequest(
            branch = masjid,
            monthKey = monthKey,
            incomes = incomes,
            expenses = expenses
        )
    )

    fun generateMonthlyXlsx(
        context: Context,
        masjid: MasjidBranch,
        monthKey: String,
        incomes: List<IncomeEntry>,
        expenses: List<ExpenseEntry>
    ): ExportedReportResult = AndroidFinancialExportService(context).generateXlsxSync(
        FinancialExportRequest(
            branch = masjid,
            monthKey = monthKey,
            incomes = incomes,
            expenses = expenses
        )
    )

    fun generateMonthlyCsv(
        context: Context,
        masjid: MasjidBranch,
        monthKey: String,
        incomes: List<IncomeEntry>,
        expenses: List<ExpenseEntry>
    ): ExportedReportResult = AndroidFinancialExportService(context).generateCsvSync(
        FinancialExportRequest(
            branch = masjid,
            monthKey = monthKey,
            incomes = incomes,
            expenses = expenses
        )
    )
}
