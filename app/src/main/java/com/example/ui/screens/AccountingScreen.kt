package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.SampleDataRepository
import com.example.localization.LocalAppStrings
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun AccountingScreen(
    user: DemoUser,
    masjid: MasjidBranch,
    allMasjids: List<MasjidBranch>,
    incomes: List<IncomeEntry>,
    expenses: List<ExpenseEntry>,
    selectedMonth: String,
    onSelectBranch: (String) -> Unit,
    onSelectMonth: (String) -> Unit,
    onAddIncome: (String, String, IncomeCategory, Double, PaymentMethod, String, String, String?) -> Unit,
    onAddExpense: (String, String, ExpenseCategory, String, String, Double, String, Double, String, String?) -> Unit,
    onReviewExpense: (expenseId: String, approve: Boolean, comment: String, signatureDrawn: Boolean) -> Unit,
    onOpenChartsDashboard: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddIncomeDialog by remember { mutableStateOf(false) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }
    var expenseToReview by remember { mutableStateOf<ExpenseEntry?>(null) }

    val branchIncomes = remember(incomes, masjid.masjidId, selectedMonth) {
        incomes.filter { it.masjidId == masjid.masjidId && it.monthKey == selectedMonth }
    }
    val branchExpenses = remember(expenses, masjid.masjidId, selectedMonth) {
        expenses.filter { it.masjidId == masjid.masjidId && it.monthKey == selectedMonth }
    }

    val totalIncome = branchIncomes.sumOf { it.amountInr }
    val approvedExpenses = branchExpenses.filter { it.approvalStatus == ExpenseApprovalStatus.APPROVED }.sumOf { it.totalAmountInr }
    val pendingExpenses = branchExpenses.filter { it.approvalStatus == ExpenseApprovalStatus.PENDING_COMMITTEE }.sumOf { it.totalAmountInr }
    val closingBalance = masjid.openingBalanceInr + totalIncome - approvedExpenses

    val tabs = listOf(strings.overviewTab, strings.incomeTab, strings.expenseTab, strings.approvalsTab)

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, maxLines = 1) },
                    modifier = Modifier.testTag("acct_tab_$idx")
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BranchSelectorStrip(
                    masjids = allMasjids,
                    selectedBranchId = masjid.masjidId,
                    canSwitchBranches = user.role.canViewAllBranches,
                    onSelectBranch = onSelectBranch
                )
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

            // Formula Card always visible on Overview
            if (selectedTab == 0) {
                item {
                    EmeraldGradientHeaderCard(
                        title = strings.accountingTitle,
                        subtitle = "${masjid.name} • $selectedMonth",
                        badgeText = "INR (₹)"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            BalanceFormulaRow(strings.openingBalance, SampleDataRepository.formatInr(masjid.openingBalanceInr), PureWhite)
                            BalanceFormulaRow("+ ${strings.totalDonations}", "+${SampleDataRepository.formatInr(totalIncome)}", Gold300)
                            BalanceFormulaRow("- Approved Expenses", "-${SampleDataRepository.formatInr(approvedExpenses)}", Emerald100)
                            HorizontalDivider(color = Gold500.copy(alpha = 0.4f))
                            BalanceFormulaRow("= ${strings.closingBalance}", SampleDataRepository.formatInr(closingBalance), Gold300, bold = true)
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Actual Balance Accounting Notice",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Closing balance reflects actual verified cash & bank funds (${SampleDataRepository.formatInr(closingBalance)}). Pending committee bills (${SampleDataRepository.formatInr(pendingExpenses)}) are tracked separately until signed and approved.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (user.role.canSubmitAccounts) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { showAddIncomeDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                                modifier = Modifier.weight(1f).height(50.dp).testTag("add_income_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.addIncome, maxLines = 1)
                            }
                            Button(
                                onClick = { showAddExpenseDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Gold600),
                                modifier = Modifier.weight(1f).height(50.dp).testTag("add_expense_button")
                            ) {
                                Icon(Icons.Default.RemoveCircleOutline, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.addExpense, maxLines = 1)
                            }
                        }
                    }
                }

                if (onOpenChartsDashboard != null) {
                    item {
                        OutlinedButton(
                            onClick = onOpenChartsDashboard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("acct_open_charts_dashboard_button")
                        ) {
                            Icon(Icons.Default.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.openFinancialDashboard)
                        }
                    }
                }

                item {
                    SectionTitleRow(title = "Recent Income (${branchIncomes.size}) & Expenses (${branchExpenses.size})")
                }
                items(branchIncomes.take(3), key = { it.id }) { inc ->
                    IncomeEntryCard(inc)
                }
                items(branchExpenses.take(3), key = { it.id }) { exp ->
                    ExpenseEntryCard(
                        entry = exp,
                        canApprove = user.role.canApproveAccounts,
                        onReviewClick = { expenseToReview = exp }
                    )
                }
            }

            if (selectedTab == 1) {
                if (user.role.canSubmitAccounts) {
                    item {
                        Button(
                            onClick = { showAddIncomeDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("tab_add_income_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addIncome)
                        }
                    }
                }
                if (branchIncomes.isEmpty()) {
                    item { EmptyAccountingCard("No income entries recorded for $selectedMonth.") }
                } else {
                    items(branchIncomes, key = { it.id }) { inc -> IncomeEntryCard(inc) }
                }
            }

            if (selectedTab == 2) {
                if (user.role.canSubmitAccounts) {
                    item {
                        Button(
                            onClick = { showAddExpenseDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Gold600),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("tab_add_expense_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addExpense)
                        }
                    }
                }
                if (branchExpenses.isEmpty()) {
                    item { EmptyAccountingCard("No expenses submitted for $selectedMonth.") }
                } else {
                    items(branchExpenses, key = { it.id }) { exp ->
                        ExpenseEntryCard(
                            entry = exp,
                            canApprove = user.role.canApproveAccounts,
                            onReviewClick = { expenseToReview = exp }
                        )
                    }
                }
            }

            if (selectedTab == 3) {
                val pendingList = branchExpenses.filter { it.approvalStatus == ExpenseApprovalStatus.PENDING_COMMITTEE }
                val reviewedList = branchExpenses.filter { it.approvalStatus != ExpenseApprovalStatus.PENDING_COMMITTEE }

                item {
                    SectionTitleRow(title = "${strings.committeeApprovalRequired} (${pendingList.size})")
                }
                if (pendingList.isEmpty()) {
                    item { EmptyAccountingCard("All submitted expenses for $selectedMonth have been reviewed.") }
                } else {
                    items(pendingList, key = { it.id }) { exp ->
                        ExpenseEntryCard(
                            entry = exp,
                            canApprove = user.role.canApproveAccounts,
                            onReviewClick = { expenseToReview = exp }
                        )
                    }
                }

                item {
                    SectionTitleRow(title = "Approval History (${reviewedList.size})")
                }
                items(reviewedList, key = { it.id }) { exp ->
                    ExpenseEntryCard(
                        entry = exp,
                        canApprove = false,
                        onReviewClick = {}
                    )
                }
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

    if (expenseToReview != null) {
        ExpenseSignatureDialog(
            expense = expenseToReview!!,
            onDismiss = { expenseToReview = null },
            onDecision = { approve, comment, signed ->
                onReviewExpense(expenseToReview!!.id, approve, comment, signed)
                expenseToReview = null
            }
        )
    }
}

@Composable
private fun BalanceFormulaRow(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    bold: Boolean = false
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall, color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold)
    }
}

@Composable
private fun IncomeEntryCard(entry: IncomeEntry) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(entry.category.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "${entry.date} • ${entry.receiptNumber} • ${entry.paymentMethod.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Donor: ${entry.donorName} • By: ${entry.recordedBy}" +
                        if (entry.receiptPhotoUri != null) " • Receipt Attached" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "+${SampleDataRepository.formatInr(entry.amountInr)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = StatusApproved
            )
        }
    }
}

@Composable
private fun ExpenseEntryCard(
    entry: ExpenseEntry,
    canApprove: Boolean,
    onReviewClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.itemName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${entry.category.label} • ${entry.date}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = SampleDataRepository.formatInr(entry.totalAmountInr),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                "${entry.quantity} ${entry.unit} × ${SampleDataRepository.formatInr(entry.unitPriceInr)} • Vendor: ${entry.vendorName}",
                style = MaterialTheme.typography.bodySmall
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(
                    text = entry.approvalStatus.label,
                    tone = when (entry.approvalStatus) {
                        ExpenseApprovalStatus.APPROVED -> BadgeTone.APPROVED
                        ExpenseApprovalStatus.PENDING_COMMITTEE -> BadgeTone.PENDING
                        ExpenseApprovalStatus.REJECTED -> BadgeTone.REJECTED
                    }
                )
                Text(
                    text = entry.paymentStatus.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (entry.approvedBy != null) {
                Text(
                    text = "Reviewed by ${entry.approvedBy} (${entry.approvalTimestamp})" +
                        if (entry.hasDigitalSignature) " • Signed" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusApproved
                )
            }
            if (canApprove && entry.approvalStatus == ExpenseApprovalStatus.PENDING_COMMITTEE) {
                Button(
                    onClick = onReviewClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                    modifier = Modifier.fillMaxWidth().testTag("review_expense_${entry.id}")
                ) {
                    Icon(Icons.Default.Draw, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.signAndApprove)
                }
            }
        }
    }
}

@Composable
private fun EmptyAccountingCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddIncomeDialog(
    onDismiss: () -> Unit,
    onSave: (IncomeCategory, Double, PaymentMethod, String, String, String?) -> Unit
) {
    var category by remember { mutableStateOf(IncomeCategory.FRIDAY_DONATION) }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var amount by remember { mutableStateOf("") }
    var receiptNo by remember { mutableStateOf("") }
    var donorName by remember { mutableStateOf("") }
    var receiptPhotoUri by remember { mutableStateOf<String?>(null) }
    var catExpanded by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) receiptPhotoUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Monthly Income") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                    OutlinedTextField(
                        value = category.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Donation Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        IncomeCategory.entries.forEach { c ->
                            DropdownMenuItem(text = { Text(c.label) }, onClick = { category = c; catExpanded = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (INR) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("income_amount_input")
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.forEach { pm ->
                        FilterChip(selected = pm == method, onClick = { method = pm }, label = { Text(pm.label) })
                    }
                }
                OutlinedTextField(value = receiptNo, onValueChange = { receiptNo = it }, label = { Text("Receipt Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = donorName, onValueChange = { donorName = it }, label = { Text("Donor Details (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (receiptPhotoUri == null) "Attach Receipt Photo" else "Receipt Photo Attached")
                }
            }
        },
        confirmButton = {
            val parsedAmount = amount.toDoubleOrNull() ?: 0.0
            Button(
                enabled = parsedAmount > 0.0,
                onClick = { onSave(category, parsedAmount, method, receiptNo, donorName, receiptPhotoUri) },
                colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                modifier = Modifier.testTag("save_income_button")
            ) {
                Text("Save Income")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (ExpenseCategory, String, String, Double, String, Double, String, String?) -> Unit
) {
    var category by remember { mutableStateOf(ExpenseCategory.MAINTENANCE) }
    var itemName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("Unit") }
    var unitPrice by remember { mutableStateOf("") }
    var vendor by remember { mutableStateOf("") }
    var billUri by remember { mutableStateOf<String?>(null) }
    var catExpanded by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) billUri = uri.toString()
    }

    val totalPreview = (quantity.toDoubleOrNull() ?: 0.0) * (unitPrice.toDoubleOrNull() ?: 0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Submit Expense for Approval") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                    OutlinedTextField(
                        value = category.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Expense Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        ExpenseCategory.entries.forEach { c ->
                            DropdownMenuItem(text = { Text(c.label) }, onClick = { category = c; catExpanded = false })
                        }
                    }
                }
                OutlinedTextField(value = itemName, onValueChange = { itemName = it }, label = { Text("Item / Service Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("expense_item_input"))
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = quantity, onValueChange = { quantity = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = unitPrice, onValueChange = { unitPrice = it }, label = { Text("Unit Price (INR) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("expense_price_input"))
                Text(
                    text = "Calculated Total: ${SampleDataRepository.formatInr(totalPreview)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Emerald800
                )
                OutlinedTextField(value = vendor, onValueChange = { vendor = it }, label = { Text("Vendor / Supplier") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (billUri == null) "Attach Bill / Invoice Photo" else "Bill Photo Attached")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = itemName.isNotBlank() && totalPreview > 0.0,
                onClick = {
                    onSave(
                        category,
                        itemName,
                        description,
                        quantity.toDoubleOrNull() ?: 1.0,
                        unit,
                        unitPrice.toDoubleOrNull() ?: 0.0,
                        vendor,
                        billUri
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                modifier = Modifier.testTag("save_expense_button")
            ) {
                Text("Submit Expense")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ExpenseSignatureDialog(
    expense: ExpenseEntry,
    onDismiss: () -> Unit,
    onDecision: (approve: Boolean, comment: String, signed: Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    var comment by remember { mutableStateOf("") }
    var signatureDrawn by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Committee Expense Review") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${expense.itemName} — ${SampleDataRepository.formatInr(expense.totalAmountInr)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Submitted by ${expense.submittedBy} • Vendor: ${expense.vendorName}",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Committee Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
                DigitalSignaturePad(
                    hasDrawnSignature = signatureDrawn,
                    onSignatureChanged = { signatureDrawn = it }
                )
            }
        },
        confirmButton = {
            Button(
                enabled = signatureDrawn,
                onClick = { onDecision(true, comment, signatureDrawn) },
                colors = ButtonDefaults.buttonColors(containerColor = StatusApproved),
                modifier = Modifier.testTag("confirm_sign_approve_expense")
            ) {
                Text(strings.signAndApprove)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = { onDecision(false, comment, signatureDrawn) },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusRejected)
                ) {
                    Text(strings.reject)
                }
                TextButton(onClick = onDismiss) {
                    Text(strings.cancel)
                }
            }
        }
    )
}
