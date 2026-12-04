package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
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
import com.example.data.SampleDataRepository
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.Locale

private class CreateTypedDocumentContract : ActivityResultContract<Pair<String, String>, Uri?>() {
    override fun createIntent(context: Context, input: Pair<String, String>): Intent {
        val (mimeType, suggestedName) = input
        return Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mimeType
            putExtra(Intent.EXTRA_TITLE, suggestedName)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        if (resultCode != android.app.Activity.RESULT_OK) return null
        return intent?.data
    }
}

@Composable
fun ReportsScreen(
    user: DemoUser,
    masjid: MasjidBranch,
    allMasjids: List<MasjidBranch>,
    incomes: List<IncomeEntry>,
    expenses: List<ExpenseEntry>,
    selectedMonth: String,
    lastExported: ExportedReportResult?,
    exportHistory: List<ExportedReportLog> = emptyList(),
    isExporting: Boolean = false,
    onSelectBranch: (String) -> Unit,
    onSelectMonth: (String) -> Unit,
    onGeneratePdf: (Context, Boolean) -> Unit,
    onGenerateXlsx: (Context, Boolean) -> Unit,
    onGenerateCsv: (Context, Boolean) -> Unit,
    onSaveReportToUri: (Context, String, Uri) -> Unit = { _, _, _ -> },
    onPrepareExportLogAction: (Context, ExportedReportLog, (Uri) -> Unit) -> Unit = { _, log, cb ->
        if (log.uriString.isNotBlank()) cb(Uri.parse(log.uriString))
    },
    onRedownloadExportLog: (Context, ExportedReportLog, Uri) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var exportAllBranches by remember(user.id) { mutableStateOf(false) }
    val isConsolidated = exportAllBranches && user.role.canViewAllBranches

    var historyFilterFormat by remember { mutableStateOf("ALL") }
    var historySearchQuery by remember { mutableStateOf("") }
    var pendingRedownloadLog by remember { mutableStateOf<ExportedReportLog?>(null) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(lastExported?.mimeType ?: "application/pdf")
    ) { destUri ->
        val exported = lastExported
        if (destUri != null && exported != null) {
            onSaveReportToUri(context, exported.uriString, destUri)
        }
    }

    val redownloadLogLauncher = rememberLauncherForActivityResult(
        contract = CreateTypedDocumentContract()
    ) { destUri ->
        val targetLog = pendingRedownloadLog
        pendingRedownloadLog = null
        if (destUri != null && targetLog != null) {
            onRedownloadExportLog(context, targetLog, destUri)
        }
    }

    val branchIncomes = incomes.filter {
        it.monthKey == selectedMonth && (isConsolidated || it.masjidId == masjid.masjidId)
    }
    val branchExpenses = expenses.filter {
        it.monthKey == selectedMonth && (isConsolidated || it.masjidId == masjid.masjidId)
    }
    val totalIncome = branchIncomes.sumOf { it.amountInr }
    val approvedExpenses = branchExpenses.filter { it.approvalStatus == ExpenseApprovalStatus.APPROVED }.sumOf { it.totalAmountInr }
    val pendingExpenses = branchExpenses.filter { it.approvalStatus == ExpenseApprovalStatus.PENDING_COMMITTEE }.sumOf { it.totalAmountInr }
    val baseOpening = if (isConsolidated) allMasjids.sumOf { it.openingBalanceInr } else masjid.openingBalanceInr
    val closing = baseOpening + totalIncome - approvedExpenses

    val filteredHistory = remember(exportHistory, historyFilterFormat, historySearchQuery) {
        val q = historySearchQuery.trim().lowercase()
        exportHistory.filter { log ->
            val formatMatch = when (historyFilterFormat) {
                "PDF" -> log.mimeType.contains("pdf", true) || log.fileName.endsWith(".pdf", true)
                "XLSX" -> log.mimeType.contains("spreadsheet", true) || log.fileName.endsWith(".xlsx", true)
                "CSV" -> log.mimeType.contains("csv", true) || log.fileName.endsWith(".csv", true)
                else -> true
            }
            val searchMatch = q.isEmpty() ||
                log.fileName.lowercase().contains(q) ||
                log.scopeTitle.lowercase().contains(q) ||
                log.monthKey.lowercase().contains(q) ||
                log.exportedByName.lowercase().contains(q)
            formatMatch && searchMatch
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { DemoPrototypeBanner() }

        item {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = Emerald800
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(strings.generateReportsTab, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("reports_tab_generate")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${strings.exportHistoryTab} (${exportHistory.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("reports_tab_history")
                )
            }
        }

        if (selectedTab == 1) {
            item {
                val pdfCount = exportHistory.count { it.fileName.endsWith(".pdf", true) }
                val xlsxCount = exportHistory.count { it.fileName.endsWith(".xlsx", true) }
                val csvCount = exportHistory.count { it.fileName.endsWith(".csv", true) }
                EmeraldGradientHeaderCard(
                    title = "Exported Files & Audit Log",
                    subtitle = "Re-download, open, or share any previously generated PDF, XLSX, or CSV report",
                    badgeText = "${exportHistory.size} FILES"
                ) {
                    Text(
                        text = "PDF: $pdfCount  •  Excel (.xlsx): $xlsxCount  •  CSV: $csvCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = Gold300
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = historySearchQuery,
                    onValueChange = { historySearchQuery = it },
                    label = { Text("Search exported files by name, masjid, month, or admin") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (historySearchQuery.isNotEmpty()) {
                            IconButton(onClick = { historySearchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_log_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to strings.filterAll,
                        "PDF" to "PDF",
                        "XLSX" to "Excel (.xlsx)",
                        "CSV" to "CSV"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = historyFilterFormat == key,
                            onClick = { historyFilterFormat = key },
                            label = { Text(label) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("export_log_filter_${key.lowercase()}")
                        )
                    }
                }
            }

            if (filteredHistory.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = Emerald800,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = strings.noExportHistoryLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { selectedTab = 0 },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(strings.generateReportsTab)
                            }
                        }
                    }
                }
            } else {
                items(filteredHistory, key = { it.id }) { log ->
                    ExportHistoryLogCard(
                        log = log,
                        onOpen = {
                            onPrepareExportLogAction(context, log) { readyUri ->
                                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(readyUri, log.mimeType)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(viewIntent, "Open ${log.formatLabel}"))
                                }
                            }
                        },
                        onRedownload = {
                            pendingRedownloadLog = log
                            redownloadLogLauncher.launch(log.mimeType to log.fileName)
                        },
                        onShare = {
                            onPrepareExportLogAction(context, log) { readyUri ->
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = log.mimeType
                                    putExtra(Intent.EXTRA_STREAM, readyUri)
                                    putExtra(Intent.EXTRA_SUBJECT, "${log.scopeTitle} (${log.monthKey}) ${log.formatLabel}")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "Share ${log.fileName}"))
                                }
                            }
                        }
                    )
                }
            }
        } else {

        if (user.role.canViewAllBranches) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !exportAllBranches,
                        onClick = { exportAllBranches = false },
                        label = { Text(strings.selectedBranchScope) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("report_scope_single")
                    )
                    FilterChip(
                        selected = exportAllBranches,
                        onClick = { exportAllBranches = true },
                        label = { Text(strings.allBranchesScope) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("report_scope_all")
                    )
                }
            }
        }

        if (!isConsolidated) {
            item {
                BranchSelectorStrip(
                    masjids = allMasjids,
                    selectedBranchId = masjid.masjidId,
                    canSwitchBranches = user.role.canViewAllBranches,
                    onSelectBranch = onSelectBranch
                )
            }
        }

        item {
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
        }

        item {
            EmeraldGradientHeaderCard(
                title = "Monthly & Annual Export Center",
                subtitle = if (isConsolidated) {
                    "Consolidated HQ (${allMasjids.size} Branches) • $selectedMonth"
                } else {
                    "${masjid.name} (${masjid.masjidId}) • $selectedMonth"
                },
                badgeText = "PDF & XLSX"
            ) {
                Text(
                    text = "Closing Balance: ${SampleDataRepository.formatInr(closing)}  |  Pending Bills: ${SampleDataRepository.formatInr(pendingExpenses)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Gold300
                )
            }
        }

        // Export Action Buttons
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Generate Downloadable Reports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (isExporting) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().testTag("export_progress_indicator"),
                            color = Emerald700
                        )
                    }
                    Button(
                        enabled = !isExporting,
                        onClick = { onGeneratePdf(context, isConsolidated) },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.exportPdf)
                    }
                    Button(
                        enabled = !isExporting,
                        onClick = { onGenerateXlsx(context, isConsolidated) },
                        colors = ButtonDefaults.buttonColors(containerColor = Gold600),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_xlsx_button")
                    ) {
                        Icon(Icons.Default.TableView, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.exportExcel)
                    }
                    OutlinedButton(
                        enabled = !isExporting,
                        onClick = { onGenerateCsv(context, isConsolidated) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_csv_button")
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.exportCsv)
                    }
                }
            }
        }

        // Generated Report Open & Share Card
        if (lastExported != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = StatusApprovedBg),
                    border = BorderStroke(1.5.dp, StatusApproved)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${lastExported.formatLabel} Ready (${lastExported.createdAt})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Emerald900
                        )
                        Text(
                            text = lastExported.fileName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Emerald800
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val uri = Uri.parse(lastExported.uriString)
                                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, lastExported.mimeType)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(viewIntent, "Open ${lastExported.formatLabel}"))
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                                modifier = Modifier.weight(1f).testTag("open_exported_report")
                            ) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.openFile)
                            }
                            OutlinedButton(
                                onClick = {
                                    val uri = Uri.parse(lastExported.uriString)
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = lastExported.mimeType
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "${masjid.name} $selectedMonth Report")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Report"))
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("share_exported_report")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.shareFile)
                            }
                        }
                        OutlinedButton(
                            onClick = { saveDocumentLauncher.launch(lastExported.fileName) },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("save_copy_exported_report")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Copy to Device")
                        }
                    }
                }
            }
        }

        // Category Breakdown Preview
        item {
            SectionTitleRow(title = "Income & Expense Category Summary")
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Income Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StatusApproved)
                    val incomeGroups = branchIncomes.groupBy { it.category }
                    if (incomeGroups.isEmpty()) {
                        Text("No income entries in $selectedMonth", style = MaterialTheme.typography.bodySmall)
                    } else {
                        incomeGroups.forEach { (cat, list) ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(cat.label, style = MaterialTheme.typography.bodySmall)
                                Text(SampleDataRepository.formatInr(list.sumOf { it.amountInr }), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Expense Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    val expGroups = branchExpenses.groupBy { it.category }
                    if (expGroups.isEmpty()) {
                        Text("No expense entries in $selectedMonth", style = MaterialTheme.typography.bodySmall)
                    } else {
                        expGroups.forEach { (cat, list) ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(cat.label, style = MaterialTheme.typography.bodySmall)
                                Text(SampleDataRepository.formatInr(list.sumOf { it.totalAmountInr }), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Phase 6 Gmail & Drive Notice (No password entry, manual share fallback available)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Automated Gmail & Google Drive Dispatch (Phase 6)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Automatic Google Drive folder archival (Year/Month/Region/Masjid ID) and authorized Gmail API OAuth dispatch activate in Phase 6. Until then, use the Share button above or open the Export Log tab to re-download or share any previous PDF/XLSX report.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun ExportHistoryLogCard(
    log: ExportedReportLog,
    onOpen: () -> Unit,
    onRedownload: () -> Unit,
    onShare: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isPdf = log.fileName.endsWith(".pdf", true)
    val isXlsx = log.fileName.endsWith(".xlsx", true)
    val badgeTone = when {
        isPdf -> BadgeTone.REJECTED
        isXlsx -> BadgeTone.APPROVED
        else -> BadgeTone.INFO
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("export_log_card_${log.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when {
                            isPdf -> Icons.Default.PictureAsPdf
                            isXlsx -> Icons.Default.TableView
                            else -> Icons.Default.Description
                        },
                        contentDescription = null,
                        tint = Emerald800
                    )
                    Text(
                        text = log.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(text = log.formatLabel, tone = badgeTone)
            }

            Text(
                text = "${log.scopeTitle} • Month: ${log.monthKey}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "By ${log.exportedByName} (${log.exportedByRole}) • ${log.exportedAt} • ${formatExportFileSize(log.fileSizeBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpen,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("export_log_open_${log.id}")
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.openFile, maxLines = 1)
                }
                Button(
                    onClick = onRedownload,
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                    modifier = Modifier
                        .weight(1.25f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("export_log_redownload_${log.id}")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.redownloadFile, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("export_log_share_${log.id}")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.shareFile, maxLines = 1)
                }
            }
        }
    }
}

private fun formatExportFileSize(bytes: Long): String {
    if (bytes <= 0L) return "Re-generatable"
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    return String.format(Locale.US, "%.2f MB", kb / 1024.0)
}

@Composable
fun SettingsScreen(
    user: DemoUser,
    selectedLanguage: AppLanguage,
    isDarkTheme: Boolean,
    auditLogs: List<ActivityLogEntry>,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            EmeraldGradientHeaderCard(
                title = user.name,
                subtitle = "${user.role.title} • ${user.email}",
                badgeText = user.role.hierarchyLevel
            ) {
                Text(
                    text = "Permissions: ViewAll=${user.role.canViewAllBranches} • ApproveReg=${user.role.canApproveRegistrations} • SubmitAcct=${user.role.canSubmitAccounts} • ApproveAcct=${user.role.canApproveAccounts} • Inspect=${user.role.canInspectPhotos}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Emerald100
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EnglishArabicToggleBar(
                        selectedLanguage = selectedLanguage,
                        onSelectLanguage = onSelectLanguage,
                        testTagPrefix = "settings_en_ar_toggle"
                    )
                    Text(strings.selectLanguage, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    LanguagePillRow(selectedLanguage = selectedLanguage, onSelectLanguage = onSelectLanguage)
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.darkModeLabel, style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = isDarkTheme,
                            onCheckedChange = onToggleDarkTheme,
                            modifier = Modifier.testTag("settings_dark_mode_switch")
                        )
                    }
                    Button(
                        onClick = onLogout,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusRejected),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.switchRoleLogout)
                    }
                }
            }
        }

        item { SectionTitleRow(title = strings.phaseRoadmap) }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PhaseRow("Phase 1 (Active)", "Multilingual RTL UI, Demo Role Login, HQ & Branch Dashboards, Masjid Registration, 4-Side Photos, Income/Expense + Signature, Real PDF/XLSX/CSV.", true)
                    PhaseRow("Phase 2 (Pending)", "Firebase Auth (Google Sign-In), Cloud Firestore, Cloud Storage, RBAC Security Rules.", false)
                    PhaseRow("Phase 3 (Pending)", "Maintenance & Repair, Construction Funds, Asset Register, Inspector Workflows.", false)
                    PhaseRow("Phase 4 (Pending)", "Nikah Certificates, Restricted Talaq Mufti Cases, Death & Qabristan Map.", false)
                    PhaseRow("Phase 5 (Pending)", "Ramadan Special, Eid & Moon-Sighting Authority, Eidgah, Blood Help.", false)
                    PhaseRow("Phase 6 (Pending)", "Google Drive Folders, Gmail OAuth Auto-Dispatch, FCM Push Notifications.", false)
                    PhaseRow("Phase 7 (Pending)", "Security Audit, Device QA, Backup/Restore & Production Release.", false)
                }
            }
        }

        item { SectionTitleRow(title = "${strings.activityAuditLog} (${auditLogs.size})") }
        items(auditLogs, key = { it.id }) { log ->
            AuditLogCard(entry = log)
        }
    }
}

@Composable
private fun PhaseRow(phase: String, summary: String, active: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                imageVector = if (active) Icons.Default.CheckCircle else Icons.Default.Schedule,
                contentDescription = null,
                tint = if (active) StatusApproved else Gold600,
                modifier = Modifier.size(16.dp)
            )
            Text(phase, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
