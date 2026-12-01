package com.example.reports

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.FinancialAnalytics
import com.example.data.SampleDataRepository
import com.example.model.ExpenseApprovalStatus
import com.example.model.ExpenseEntry
import com.example.model.ExportedReportResult
import com.example.model.IncomeEntry
import com.example.model.MasjidBranch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val label: String
) {
    PDF("pdf", "application/pdf", "PDF"),
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Excel (.xlsx)"),
    CSV("csv", "text/csv", "CSV")
}

data class FinancialExportRequest(
    val branch: MasjidBranch,
    val monthKey: String,
    val incomes: List<IncomeEntry>,
    val expenses: List<ExpenseEntry>,
    val consolidatedBranches: List<MasjidBranch>? = null,
    val includeConsolidatedAllBranches: Boolean = false
)

interface FinancialExportService {
    suspend fun exportReport(
        request: FinancialExportRequest,
        format: ExportFormat
    ): Result<ExportedReportResult>

    suspend fun exportPdf(request: FinancialExportRequest): Result<ExportedReportResult>

    suspend fun exportXlsx(request: FinancialExportRequest): Result<ExportedReportResult>

    suspend fun exportCsv(request: FinancialExportRequest): Result<ExportedReportResult>

    suspend fun copyExportedFileToUri(
        sourceUriString: String,
        destinationUri: Uri
    ): Result<Unit>
}

class AndroidFinancialExportService(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : FinancialExportService {

    private fun reportsDir(): File {
        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun historyReportsDir(): File {
        val dir = File(context.filesDir, "reports_history")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun archiveReportCopy(sourcePath: String, fileName: String, historyId: String): File? {
        val src = File(sourcePath)
        if (!src.exists() || !src.isFile) return null
        val safeId = historyId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val dest = File(historyReportsDir(), "${safeId}_${fileName}")
        return runCatching {
            src.copyTo(dest, overwrite = true)
            dest
        }.getOrNull()
    }

    fun resolveExistingFileForLog(localFilePath: String, fileName: String): File? {
        if (localFilePath.isNotBlank()) {
            val archived = File(localFilePath)
            if (archived.exists() && archived.isFile && archived.length() > 0L) return archived
        }
        val cached = File(reportsDir(), fileName)
        return if (cached.exists() && cached.isFile && cached.length() > 0L) cached else null
    }

    override suspend fun exportReport(
        request: FinancialExportRequest,
        format: ExportFormat
    ): Result<ExportedReportResult> = when (format) {
        ExportFormat.PDF -> exportPdf(request)
        ExportFormat.XLSX -> exportXlsx(request)
        ExportFormat.CSV -> exportCsv(request)
    }

    override suspend fun exportPdf(request: FinancialExportRequest): Result<ExportedReportResult> =
        withContext(ioDispatcher) {
            try {
                Result.success(generatePdfSync(request))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
        }

    override suspend fun exportXlsx(request: FinancialExportRequest): Result<ExportedReportResult> =
        withContext(ioDispatcher) {
            try {
                Result.success(generateXlsxSync(request))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
        }

    override suspend fun exportCsv(request: FinancialExportRequest): Result<ExportedReportResult> =
        withContext(ioDispatcher) {
            try {
                Result.success(generateCsvSync(request))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
        }

    override suspend fun copyExportedFileToUri(
        sourceUriString: String,
        destinationUri: Uri
    ): Result<Unit> = withContext(ioDispatcher) {
        try {
            val sourceUri = Uri.parse(sourceUriString)
            val resolver = context.contentResolver
            val inputStream = if (sourceUri.scheme == "file" && !sourceUri.path.isNullOrBlank()) {
                File(sourceUri.path!!).inputStream()
            } else {
                resolver.openInputStream(sourceUri)
            }
            inputStream?.use { input ->
                val outputStream = if (destinationUri.scheme == "file" && !destinationUri.path.isNullOrBlank()) {
                    FileOutputStream(File(destinationUri.path!!))
                } else {
                    resolver.openOutputStream(destinationUri)
                }
                outputStream?.use { output ->
                    input.copyTo(output)
                    output.flush()
                } ?: error("Unable to open destination file stream.")
            } ?: error("Unable to open generated report stream.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    internal fun generatePdfSync(request: FinancialExportRequest): ExportedReportResult {
        val isConsolidated = request.includeConsolidatedAllBranches && !request.consolidatedBranches.isNullOrEmpty()
        val scopeId = if (isConsolidated) "HQ_ALL_BRANCHES" else request.branch.masjidId
        val scopeTitle = if (isConsolidated) {
            "Consolidated HQ (${request.consolidatedBranches!!.size} Branches)"
        } else {
            request.branch.name
        }
        val fileName = "${scopeId}_${request.monthKey}_Statement.pdf"
        val file = File(reportsDir(), fileName)

        val openingBalance = if (isConsolidated) {
            request.consolidatedBranches!!.sumOf { it.openingBalanceInr }
        } else {
            request.branch.openingBalanceInr
        }
        val totalIncome = request.incomes.sumOf { it.amountInr }
        val approvedExpense = request.expenses
            .filter { it.approvalStatus == ExpenseApprovalStatus.APPROVED }
            .sumOf { it.totalAmountInr }
        val pendingExpense = request.expenses
            .filter { it.approvalStatus == ExpenseApprovalStatus.PENDING_COMMITTEE }
            .sumOf { it.totalAmountInr }
        val closingBalance = openingBalance + totalIncome - approvedExpense

        val incomeCategories = FinancialAnalytics.buildIncomeCategorySlices(
            incomes = request.incomes,
            selectedMasjidId = if (isConsolidated) null else request.branch.masjidId,
            monthKey = request.monthKey
        )

        var pdf: PdfDocument? = null
        try {
            pdf = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas

            val emeraldPaint = Paint().apply { color = Color.rgb(12, 63, 46) }
            val goldPaint = Paint().apply { color = Color.rgb(200, 162, 60) }
            val lightBoxPaint = Paint().apply { color = Color.rgb(238, 243, 239) }
            val dividerPaint = Paint().apply {
                color = Color.rgb(205, 215, 210)
                strokeWidth = 1f
            }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subHeaderPaint = Paint().apply {
                color = Color.rgb(229, 200, 120)
                textSize = 10f
            }
            val sectionPaint = Paint().apply {
                color = Color.rgb(12, 63, 46)
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(25, 38, 32)
                textSize = 9.5f
            }
            val boldBodyPaint = Paint().apply {
                color = Color.rgb(16, 32, 25)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val mutedPaint = Paint().apply {
                color = Color.rgb(90, 110, 100)
                textSize = 8.5f
            }

            fun drawFooter(c: Canvas, pNum: Int) {
                c.drawLine(36f, pageHeight - 40f, pageWidth - 36f, pageHeight - 40f, dividerPaint)
                c.drawText(
                    "MASJID CONNECT 360 • Financial Statement • Generated via Android PdfDocument",
                    36f,
                    pageHeight - 24f,
                    mutedPaint
                )
                c.drawText("Page $pNum", pageWidth - 75f, pageHeight - 24f, mutedPaint)
            }

            fun ensureSpace(neededHeight: Float, currentY: Float): Float {
                if (currentY + neededHeight > pageHeight - 55f) {
                    drawFooter(canvas, pageNumber)
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    canvas.drawRect(0f, 0f, pageWidth.toFloat(), 36f, emeraldPaint)
                    titlePaint.textSize = 11f
                    canvas.drawText("MASJID CONNECT 360 — $scopeTitle (${request.monthKey})", 36f, 23f, titlePaint)
                    titlePaint.textSize = 16f
                    return 58f
                }
                return currentY
            }

            // Header Banner
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 82f, emeraldPaint)
            canvas.drawRect(0f, 82f, pageWidth.toFloat(), 86f, goldPaint)
            canvas.drawText("MASJID CONNECT 360", 36f, 34f, titlePaint)
            canvas.drawText("MONTHLY FINANCIAL & ACCOUNTING STATEMENT", 36f, 52f, subHeaderPaint)
            canvas.drawText(
                "Generated: ${SampleDataRepository.currentTimestamp()}  |  Period: ${request.monthKey}",
                36f,
                68f,
                subHeaderPaint
            )

            var y = 110f
            // Scope Details Block
            canvas.drawText(if (isConsolidated) "CONSOLIDATED HQ SCOPE" else "BRANCH DETAILS", 36f, y, sectionPaint)
            y += 16f
            if (isConsolidated) {
                canvas.drawText("Scope: $scopeTitle", 36f, y, boldBodyPaint)
                y += 14f
                canvas.drawText(
                    "Branches Included: ${request.consolidatedBranches!!.joinToString { it.masjidId }.take(82)}",
                    36f,
                    y,
                    bodyPaint
                )
                y += 22f
            } else {
                canvas.drawText(
                    "Masjid ID: ${request.branch.masjidId}   |   Name: ${request.branch.name}",
                    36f,
                    y,
                    boldBodyPaint
                )
                y += 14f
                canvas.drawText(
                    "Address: ${request.branch.address}, ${request.branch.city}, ${request.branch.district}, ${request.branch.state} - ${request.branch.pinCode}",
                    36f,
                    y,
                    bodyPaint
                )
                y += 14f
                canvas.drawText(
                    "Imam: ${request.branch.imamName}   |   Chairman: ${request.branch.chairmanName}   |   Treasurer: ${request.branch.treasurerName}",
                    36f,
                    y,
                    bodyPaint
                )
                y += 22f
            }

            // Financial Summary Box
            canvas.drawRect(36f, y, pageWidth - 36f, y + 80f, lightBoxPaint)
            canvas.drawText("CASHBOOK RECONCILIATION (ACTUAL BALANCES — INR)", 48f, y + 18f, sectionPaint)
            canvas.drawText("Opening Balance: ${SampleDataRepository.formatInr(openingBalance)}", 48f, y + 36f, bodyPaint)
            canvas.drawText("Total Monthly Income: ${SampleDataRepository.formatInr(totalIncome)}", 300f, y + 36f, bodyPaint)
            canvas.drawText("Approved Expenses: ${SampleDataRepository.formatInr(approvedExpense)}", 48f, y + 52f, bodyPaint)
            canvas.drawText("Pending Committee Bills: ${SampleDataRepository.formatInr(pendingExpense)}", 300f, y + 52f, bodyPaint)
            canvas.drawText(
                "Closing Balance (Opening + Income - Approved): ${SampleDataRepository.formatInr(closingBalance)}",
                48f,
                y + 70f,
                boldBodyPaint
            )
            y += 98f

            // Category Analytics Summary
            if (incomeCategories.isNotEmpty()) {
                y = ensureSpace(40f + incomeCategories.size * 14f, y)
                canvas.drawText("INCOME CATEGORY DISTRIBUTION", 36f, y, sectionPaint)
                y += 14f
                incomeCategories.take(6).forEach { slice ->
                    canvas.drawText(slice.label, 36f, y, bodyPaint)
                    canvas.drawText(
                        "${SampleDataRepository.formatInr(slice.amount)} (${String.format(Locale.US, "%.1f", slice.percentage)}%)",
                        345f,
                        y,
                        boldBodyPaint
                    )
                    y += 14f
                }
                y += 8f
            }

            // 1. Income Register
            y = ensureSpace(50f, y)
            canvas.drawText("1. MONTHLY INCOME REGISTER (${request.incomes.size} entries)", 36f, y, sectionPaint)
            y += 14f
            canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
            y += 13f
            canvas.drawText("Date", 36f, y, boldBodyPaint)
            canvas.drawText("Category", 105f, y, boldBodyPaint)
            canvas.drawText("Receipt #", 255f, y, boldBodyPaint)
            canvas.drawText("Method", 345f, y, boldBodyPaint)
            canvas.drawText("Amount", 475f, y, boldBodyPaint)
            y += 6f
            canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
            y += 13f

            request.incomes.forEach { inc ->
                y = ensureSpace(18f, y)
                canvas.drawText(inc.date, 36f, y, bodyPaint)
                canvas.drawText(inc.category.label.take(24), 105f, y, bodyPaint)
                canvas.drawText(inc.receiptNumber.take(14), 255f, y, bodyPaint)
                canvas.drawText(inc.paymentMethod.label.take(16), 345f, y, bodyPaint)
                canvas.drawText(SampleDataRepository.formatInr(inc.amountInr), 475f, y, boldBodyPaint)
                y += 15f
            }
            y += 12f

            // 2. Expense Register
            y = ensureSpace(55f, y)
            canvas.drawText("2. MONTHLY EXPENSE REGISTER (${request.expenses.size} entries)", 36f, y, sectionPaint)
            y += 14f
            canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
            y += 13f
            canvas.drawText("Date", 36f, y, boldBodyPaint)
            canvas.drawText("Item / Description", 105f, y, boldBodyPaint)
            canvas.drawText("Category", 265f, y, boldBodyPaint)
            canvas.drawText("Status", 375f, y, boldBodyPaint)
            canvas.drawText("Total", 475f, y, boldBodyPaint)
            y += 6f
            canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
            y += 13f

            request.expenses.forEach { exp ->
                y = ensureSpace(18f, y)
                canvas.drawText(exp.date, 36f, y, bodyPaint)
                canvas.drawText(exp.itemName.take(26), 105f, y, bodyPaint)
                canvas.drawText(exp.category.label.take(18), 265f, y, bodyPaint)
                canvas.drawText(exp.approvalStatus.label.take(15), 375f, y, bodyPaint)
                canvas.drawText(SampleDataRepository.formatInr(exp.totalAmountInr), 475f, y, boldBodyPaint)
                y += 15f
            }

            // Signature Section
            y = ensureSpace(85f, y + 18f)
            canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
            y += 18f
            canvas.drawText("AUTHORIZED SIGNATURES & COMMITTEE VERIFICATION", 36f, y, sectionPaint)
            y += 28f
            canvas.drawText("__________________________", 36f, y, bodyPaint)
            canvas.drawText("__________________________", 220f, y, bodyPaint)
            canvas.drawText("__________________________", 404f, y, bodyPaint)
            y += 14f
            canvas.drawText("Treasurer: ${request.branch.treasurerName}", 36f, y, mutedPaint)
            canvas.drawText("Chairman: ${request.branch.chairmanName}", 220f, y, mutedPaint)
            canvas.drawText("HQ / Auditor Review", 404f, y, mutedPaint)

            drawFooter(canvas, pageNumber)
            pdf.finishPage(page)

            FileOutputStream(file).use { pdf.writeTo(it) }
        } catch (_: Throwable) {
            writeFallbackPdf14(
                file = file,
                lines = buildList {
                    add("MASJID CONNECT 360 - MONTHLY STATEMENT (${request.monthKey})")
                    add("Scope: $scopeTitle ($scopeId)")
                    add("Opening: INR $openingBalance | Income: INR $totalIncome")
                    add("Approved Expenses: INR $approvedExpense | Closing: INR $closingBalance")
                    add("--- INCOME (${request.incomes.size}) ---")
                    request.incomes.forEach { add("${it.date} ${it.category.label} ${it.receiptNumber} INR ${it.amountInr}") }
                    add("--- EXPENSES (${request.expenses.size}) ---")
                    request.expenses.forEach { add("${it.date} ${it.itemName} [${it.approvalStatus.label}] INR ${it.totalAmountInr}") }
                }
            )
        } finally {
            runCatching { pdf?.close() }
        }

        val uri = resolveShareableUri(file)
        return ExportedReportResult(
            fileName = fileName,
            mimeType = ExportFormat.PDF.mimeType,
            uriString = uri.toString(),
            formatLabel = ExportFormat.PDF.label,
            createdAt = nowTime(),
            fileSizeBytes = file.length(),
            localFilePath = file.absolutePath
        )
    }

    internal fun generateXlsxSync(request: FinancialExportRequest): ExportedReportResult {
        val isConsolidated = request.includeConsolidatedAllBranches && !request.consolidatedBranches.isNullOrEmpty()
        val scopeId = if (isConsolidated) "HQ_ALL_BRANCHES" else request.branch.masjidId
        val fileName = "${scopeId}_${request.monthKey}_Accounts.xlsx"
        val file = File(reportsDir(), fileName)

        val openingBalance = if (isConsolidated) {
            request.consolidatedBranches!!.sumOf { it.openingBalanceInr }
        } else {
            request.branch.openingBalanceInr
        }
        val totalIncome = request.incomes.sumOf { it.amountInr }
        val approvedExpenses = request.expenses
            .filter { it.approvalStatus == ExpenseApprovalStatus.APPROVED }
            .sumOf { it.totalAmountInr }
        val pendingExpenses = request.expenses
            .filter { it.approvalStatus == ExpenseApprovalStatus.PENDING_COMMITTEE }
            .sumOf { it.totalAmountInr }
        val closingBalance = openingBalance + totalIncome - approvedExpenses

        val summarySheetXml = buildSummarySheetXml(
            request = request,
            isConsolidated = isConsolidated,
            openingBalance = openingBalance,
            totalIncome = totalIncome,
            approvedExpenses = approvedExpenses,
            pendingExpenses = pendingExpenses,
            closingBalance = closingBalance
        )
        val incomeSheetXml = buildIncomeSheetXml(request, isConsolidated)
        val expenseSheetXml = buildExpenseSheetXml(request, isConsolidated)
        val analyticsSheetXml = buildAnalyticsSheetXml(request, isConsolidated)

        ZipOutputStream(FileOutputStream(file)).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
            writeZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            writeZipEntry(zip, "xl/workbook.xml", WORKBOOK_XML)
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
            writeZipEntry(zip, "xl/styles.xml", STYLES_XML)
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", summarySheetXml)
            writeZipEntry(zip, "xl/worksheets/sheet2.xml", incomeSheetXml)
            writeZipEntry(zip, "xl/worksheets/sheet3.xml", expenseSheetXml)
            writeZipEntry(zip, "xl/worksheets/sheet4.xml", analyticsSheetXml)
        }

        val uri = resolveShareableUri(file)
        return ExportedReportResult(
            fileName = fileName,
            mimeType = ExportFormat.XLSX.mimeType,
            uriString = uri.toString(),
            formatLabel = ExportFormat.XLSX.label,
            createdAt = nowTime(),
            fileSizeBytes = file.length(),
            localFilePath = file.absolutePath
        )
    }

    internal fun generateCsvSync(request: FinancialExportRequest): ExportedReportResult {
        val isConsolidated = request.includeConsolidatedAllBranches && !request.consolidatedBranches.isNullOrEmpty()
        val scopeId = if (isConsolidated) "HQ_ALL_BRANCHES" else request.branch.masjidId
        val scopeName = if (isConsolidated) {
            "Consolidated (${request.consolidatedBranches!!.size} Branches)"
        } else {
            request.branch.name
        }
        val openingBalance = if (isConsolidated) {
            request.consolidatedBranches!!.sumOf { it.openingBalanceInr }
        } else {
            request.branch.openingBalanceInr
        }

        val fileName = "${scopeId}_${request.monthKey}_Cashbook.csv"
        val file = File(reportsDir(), fileName)

        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("MASJID CONNECT 360 - FINANCIAL CASHBOOK EXPORT")
        sb.appendLine("Scope ID,${csvEsc(scopeId)},Scope Name,${csvEsc(scopeName)},Period,${request.monthKey}")
        sb.appendLine("Opening Balance (INR),$openingBalance")
        sb.appendLine()
        sb.appendLine("INCOME REGISTER")
        sb.appendLine("Date,Masjid ID,Category,Receipt Number,Method,Donor,Recorded By,Amount (INR)")
        request.incomes.forEach {
            sb.appendLine("${it.date},${csvEsc(it.masjidId)},${csvEsc(it.category.label)},${csvEsc(it.receiptNumber)},${csvEsc(it.paymentMethod.label)},${csvEsc(it.donorName)},${csvEsc(it.recordedBy)},${it.amountInr}")
        }
        sb.appendLine()
        sb.appendLine("EXPENSE REGISTER")
        sb.appendLine("Date,Masjid ID,Category,Item,Quantity,Unit,Unit Price (INR),Total (INR),Vendor,Approval Status,Payment Status,Approved By")
        request.expenses.forEach {
            sb.appendLine("${it.date},${csvEsc(it.masjidId)},${csvEsc(it.category.label)},${csvEsc(it.itemName)},${it.quantity},${csvEsc(it.unit)},${it.unitPriceInr},${it.totalAmountInr},${csvEsc(it.vendorName)},${csvEsc(it.approvalStatus.label)},${csvEsc(it.paymentStatus.label)},${csvEsc(it.approvedBy ?: "-")}")
        }

        file.writeText(sb.toString(), Charsets.UTF_8)
        val uri = resolveShareableUri(file)
        return ExportedReportResult(
            fileName = fileName,
            mimeType = ExportFormat.CSV.mimeType,
            uriString = uri.toString(),
            formatLabel = ExportFormat.CSV.label,
            createdAt = nowTime(),
            fileSizeBytes = file.length(),
            localFilePath = file.absolutePath
        )
    }

    fun resolveShareableUri(file: File): Uri =
        try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: IllegalArgumentException) {
            // In Robolectric multi-test runs, FileProvider's static cache may point to an earlier test's temp dir.
            Uri.fromFile(file)
        }

    private fun writeFallbackPdf14(file: File, lines: List<String>) {
        val streamContent = buildString {
            append("BT\n/F1 11 Tf\n40 790 Td\n15 TL\n")
            lines.take(45).forEach { line ->
                val clean = line.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
                append("($clean) Tj T*\n")
            }
            append("ET\n")
        }
        val objs = listOf(
            "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n",
            "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n",
            "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >> endobj\n",
            "4 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n",
            "5 0 obj << /Length ${streamContent.length} >>\nstream\n$streamContent\nendstream\nendobj\n"
        )
        val sb = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        objs.forEach { obj ->
            offsets.add(sb.length)
            sb.append(obj)
        }
        val xrefPos = sb.length
        sb.append("xref\n0 ${objs.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { off ->
            sb.append(String.format(Locale.US, "%010d 00000 n \n", off))
        }
        sb.append("trailer << /Size ${objs.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")
        file.writeText(sb.toString(), Charsets.US_ASCII)
    }

    private fun buildSummarySheetXml(
        request: FinancialExportRequest,
        isConsolidated: Boolean,
        openingBalance: Double,
        totalIncome: Double,
        approvedExpenses: Double,
        pendingExpenses: Double,
        closingBalance: Double
    ): String {
        val masjid = request.branch
        val scopeLabel = if (isConsolidated) "HQ_CONSOLIDATED (${request.consolidatedBranches!!.size} Branches)" else masjid.masjidId
        val nameLabel = if (isConsolidated) "All Registered Branches" else masjid.name
        val locationLabel = if (isConsolidated) "Central HQ Network" else "${masjid.district}, ${masjid.state}"

        val rows = listOf(
            listOf(strCell("A1", "MASJID CONNECT 360 — MONTHLY ACCOUNTING STATEMENT", 1)),
            listOf(strCell("A2", "Scope / Masjid ID", 1), strCell("B2", scopeLabel)),
            listOf(strCell("A3", "Branch Name", 1), strCell("B3", nameLabel)),
            listOf(strCell("A4", "District / State", 1), strCell("B4", locationLabel)),
            listOf(strCell("A5", "Reporting Period", 1), strCell("B5", request.monthKey)),
            listOf(strCell("A6", "Generated At", 1), strCell("B6", SampleDataRepository.currentTimestamp())),
            listOf(strCell("A8", "Financial Metric", 1), strCell("B8", "Amount (INR)", 1)),
            listOf(strCell("A9", "Opening Balance"), numCell("B9", openingBalance)),
            listOf(strCell("A10", "Total Monthly Income"), numCell("B10", totalIncome)),
            listOf(strCell("A11", "Approved Monthly Expenses"), numCell("B11", approvedExpenses)),
            listOf(strCell("A12", "Pending Committee Expenses"), numCell("B12", pendingExpenses)),
            listOf(strCell("A13", "Actual Closing Balance (Opening + Income - Approved)", 1), formulaCell("B13", "B9+B10-B11", closingBalance, 1))
        )
        return wrapWorksheet(rows)
    }

    private fun buildIncomeSheetXml(
        request: FinancialExportRequest,
        isConsolidated: Boolean
    ): String {
        val titlePrefix = if (isConsolidated) "Consolidated HQ" else "${request.branch.name} (${request.branch.masjidId})"
        val rows = mutableListOf<List<String>>()
        rows.add(listOf(strCell("A1", "$titlePrefix — Income Register (${request.monthKey})", 1)))
        rows.add(
            listOf(
                strCell("A3", "Date", 1),
                strCell("B3", "Masjid ID", 1),
                strCell("C3", "Donation Category", 1),
                strCell("D3", "Receipt Number", 1),
                strCell("E3", "Payment Method", 1),
                strCell("F3", "Donor Details", 1),
                strCell("G3", "Recorded By", 1),
                strCell("H3", "Amount (INR)", 1)
            )
        )
        request.incomes.forEachIndexed { idx, entry ->
            val r = idx + 4
            rows.add(
                listOf(
                    strCell("A$r", entry.date),
                    strCell("B$r", entry.masjidId),
                    strCell("C$r", entry.category.label),
                    strCell("D$r", entry.receiptNumber),
                    strCell("E$r", entry.paymentMethod.label),
                    strCell("F$r", entry.donorName),
                    strCell("G$r", entry.recordedBy),
                    numCell("H$r", entry.amountInr)
                )
            )
        }
        val totalRow = request.incomes.size + 4
        val sumFormula = if (request.incomes.isEmpty()) "0" else "SUM(H4:H${totalRow - 1})"
        rows.add(
            listOf(
                strCell("G$totalRow", "TOTAL INCOME (INR)", 1),
                formulaCell("H$totalRow", sumFormula, request.incomes.sumOf { it.amountInr }, 1)
            )
        )
        return wrapWorksheet(rows, startRows = listOf(1, 3) + (4..totalRow).toList())
    }

    private fun buildExpenseSheetXml(
        request: FinancialExportRequest,
        isConsolidated: Boolean
    ): String {
        val titlePrefix = if (isConsolidated) "Consolidated HQ" else "${request.branch.name} (${request.branch.masjidId})"
        val rows = mutableListOf<List<String>>()
        rows.add(listOf(strCell("A1", "$titlePrefix — Expense Register (${request.monthKey})", 1)))
        rows.add(
            listOf(
                strCell("A3", "Date", 1),
                strCell("B3", "Masjid ID", 1),
                strCell("C3", "Expense Category", 1),
                strCell("D3", "Item / Service", 1),
                strCell("E3", "Qty", 1),
                strCell("F3", "Unit", 1),
                strCell("G3", "Unit Price (INR)", 1),
                strCell("H3", "Total (INR)", 1),
                strCell("I3", "Vendor", 1),
                strCell("J3", "Committee Approval", 1),
                strCell("K3", "Payment Status", 1)
            )
        )
        request.expenses.forEachIndexed { idx, entry ->
            val r = idx + 4
            rows.add(
                listOf(
                    strCell("A$r", entry.date),
                    strCell("B$r", entry.masjidId),
                    strCell("C$r", entry.category.label),
                    strCell("D$r", entry.itemName),
                    numCell("E$r", entry.quantity),
                    strCell("F$r", entry.unit),
                    numCell("G$r", entry.unitPriceInr),
                    formulaCell("H$r", "E$r*G$r", entry.totalAmountInr),
                    strCell("I$r", entry.vendorName),
                    strCell("J$r", entry.approvalStatus.label),
                    strCell("K$r", entry.paymentStatus.label)
                )
            )
        }
        val totalRow = request.expenses.size + 4
        val sumFormula = if (request.expenses.isEmpty()) "0" else "SUM(H4:H${totalRow - 1})"
        rows.add(
            listOf(
                strCell("G$totalRow", "TOTAL EXPENSES (INR)", 1),
                formulaCell("H$totalRow", sumFormula, request.expenses.sumOf { it.totalAmountInr }, 1)
            )
        )
        return wrapWorksheet(rows, startRows = listOf(1, 3) + (4..totalRow).toList())
    }

    private fun buildAnalyticsSheetXml(
        request: FinancialExportRequest,
        isConsolidated: Boolean
    ): String {
        val masjidScope = if (isConsolidated) null else request.branch.masjidId
        val incomeSlices = FinancialAnalytics.buildIncomeCategorySlices(request.incomes, masjidScope, request.monthKey)
        val expenseSlices = FinancialAnalytics.buildExpenseCategorySlices(request.expenses, masjidScope, request.monthKey)

        val rows = mutableListOf<List<String>>()
        val rowNums = mutableListOf<Int>()
        rows.add(listOf(strCell("A1", "Category Analytics Breakdown (${request.monthKey})", 1)))
        rowNums.add(1)
        rows.add(
            listOf(
                strCell("A3", "Type", 1),
                strCell("B3", "Category", 1),
                strCell("C3", "Entries", 1),
                strCell("D3", "Share (%)", 1),
                strCell("E3", "Amount (INR)", 1)
            )
        )
        rowNums.add(3)

        var r = 4
        incomeSlices.forEach { slice ->
            rows.add(
                listOf(
                    strCell("A$r", "Income"),
                    strCell("B$r", slice.label),
                    numCell("C$r", slice.entryCount.toDouble()),
                    numCell("D$r", slice.percentage.toDouble()),
                    numCell("E$r", slice.amount)
                )
            )
            rowNums.add(r++)
        }
        expenseSlices.forEach { slice ->
            rows.add(
                listOf(
                    strCell("A$r", "Expense"),
                    strCell("B$r", slice.label),
                    numCell("C$r", slice.entryCount.toDouble()),
                    numCell("D$r", slice.percentage.toDouble()),
                    numCell("E$r", slice.amount)
                )
            )
            rowNums.add(r++)
        }
        return wrapWorksheet(rows, startRows = rowNums)
    }

    private fun wrapWorksheet(rows: List<List<String>>, startRows: List<Int>? = null): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { index, cells ->
            val rowNum = if (startRows != null && index < startRows.size) {
                startRows[index]
            } else {
                val first = cells.firstOrNull() ?: ""
                Regex("""r="[A-Z]+(\d+)"""").find(first)?.groupValues?.get(1)?.toIntOrNull() ?: (index + 1)
            }
            sb.append("""<row r="$rowNum">""")
            cells.forEach { sb.append(it) }
            sb.append("""</row>""")
        }
        sb.append("""</sheetData></worksheet>""")
        return sb.toString()
    }

    private fun strCell(ref: String, value: String, style: Int = 0): String {
        val sAttr = if (style > 0) """ s="$style"""" else ""
        return """<c r="$ref" t="inlineStr"$sAttr><is><t>${xmlEsc(value)}</t></is></c>"""
    }

    private fun numCell(ref: String, value: Double, style: Int = 0): String {
        val sAttr = if (style > 0) """ s="$style"""" else ""
        return """<c r="$ref"$sAttr><v>$value</v></c>"""
    }

    private fun formulaCell(ref: String, formula: String, cachedValue: Double, style: Int = 0): String {
        val sAttr = if (style > 0) """ s="$style"""" else ""
        return """<c r="$ref"$sAttr><f>$formula</f><v>$cachedValue</v></c>"""
    }

    private fun writeZipEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun xmlEsc(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun csvEsc(s: String): String {
        val escaped = s.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun nowTime(): String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    companion object {
        private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet4.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        private const val WORKBOOK_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Summary" sheetId="1" r:id="rId1"/>
    <sheet name="Income Register" sheetId="2" r:id="rId2"/>
    <sheet name="Expense Register" sheetId="3" r:id="rId3"/>
    <sheet name="Category Analytics" sheetId="4" r:id="rId4"/>
  </sheets>
</workbook>"""

        private const val WORKBOOK_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet4.xml"/>
  <Relationship Id="rId5" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF0C3F2E"/><name val="Calibri"/></font>
  </fonts>
  <fills count="2">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
  </fills>
  <borders count="1"><border/></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
  </cellXfs>
</styleSheet>"""
    }
}
