package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.SampleDataRepository
import com.example.model.ExpenseApprovalStatus
import com.example.model.ExpenseCategory
import com.example.model.IncomeCategory
import com.example.model.PaymentMethod
import com.example.model.RegistrationStatus
import com.example.reports.AndroidFinancialExportService
import com.example.reports.FinancialExportRequest
import com.example.reports.ReportExporter
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import java.io.File
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase1LogicTest {

    @Test
    fun `role permissions and committee signature approval update actual balance`() {
        val vm = MainViewModel()
        val treasurer = SampleDataRepository.demoUsers.first { it.id == "USR-TRS-01" }
        val chairman = SampleDataRepository.demoUsers.first { it.id == "USR-CHR-01" }

        vm.loginAsDemoUser(treasurer)
        vm.addIncomeEntry(
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            category = IncomeCategory.ZAKAT,
            amountInr = 10000.0,
            paymentMethod = PaymentMethod.UPI,
            receiptNumber = "RCP-TEST-01",
            donorName = "Test Donor",
            receiptPhotoUri = null
        )
        vm.addExpenseEntry(
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            category = ExpenseCategory.REPAIRS,
            itemName = "Tap Repair",
            description = "Wudu tap replacement",
            quantity = 2.0,
            unit = "Nos",
            unitPriceInr = 500.0,
            vendorName = "Local Hardware",
            billPhotoUri = null
        )

        val pendingExp = vm.uiState.value.expenses.first { it.itemName == "Tap Repair" }
        assertEquals(ExpenseApprovalStatus.PENDING_COMMITTEE, pendingExp.approvalStatus)
        assertEquals(1000.0, pendingExp.totalAmountInr, 0.01)

        // Treasurer cannot approve own expense
        vm.reviewExpense(pendingExp.id, approve = true, comment = "Self", signatureDrawn = true)
        assertEquals(
            ExpenseApprovalStatus.PENDING_COMMITTEE,
            vm.uiState.value.expenses.first { it.id == pendingExp.id }.approvalStatus
        )

        // Chairman can sign and approve
        vm.loginAsDemoUser(chairman)
        vm.reviewExpense(pendingExp.id, approve = true, comment = "Verified", signatureDrawn = true)
        val approvedExp = vm.uiState.value.expenses.first { it.id == pendingExp.id }
        assertEquals(ExpenseApprovalStatus.APPROVED, approvedExp.approvalStatus)
        assertTrue(approvedExp.hasDigitalSignature)
    }

    @Test
    fun `hq admin can approve pending masjid registration`() {
        val vm = MainViewModel()
        val hq = SampleDataRepository.demoUsers.first { it.id == "USR-HQ-01" }
        vm.loginAsDemoUser(hq)

        vm.updateMasjidRegistrationStatus("MSJ-UP-LKO-005", RegistrationStatus.APPROVED)
        val updated = vm.uiState.value.masjids.first { it.masjidId == "MSJ-UP-LKO-005" }
        assertEquals(RegistrationStatus.APPROVED, updated.status)
    }

    @Test
    fun `pdf and xlsx exporters produce valid non-empty files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val masjid = SampleDataRepository.initialMasjids.first()
        val incomes = SampleDataRepository.initialIncomes.filter { it.masjidId == masjid.masjidId }
        val expenses = SampleDataRepository.initialExpenses.filter { it.masjidId == masjid.masjidId }

        val pdfRes = ReportExporter.generateMonthlyPdf(context, masjid, "2026-11", incomes, expenses)
        val pdfFile = File(File(context.cacheDir, "reports"), pdfRes.fileName)
        assertTrue(pdfFile.exists())
        assertTrue(pdfFile.length() > 500)
        assertEquals("%PDF", pdfFile.readBytes().take(4).toByteArray().toString(Charsets.US_ASCII))

        val xlsxRes = ReportExporter.generateMonthlyXlsx(context, masjid, "2026-11", incomes, expenses)
        val xlsxFile = File(File(context.cacheDir, "reports"), xlsxRes.fileName)
        assertTrue(xlsxFile.exists())
        assertTrue(xlsxFile.length() > 500)
        // ZIP magic bytes PK
        val header = xlsxFile.readBytes().take(2).toByteArray().toString(Charsets.US_ASCII)
        assertEquals("PK", header)
    }

    @Test
    fun `credential login validates email and password and forgot password logs audit`() {
        val vm = MainViewModel()
        assertFalse(vm.loginWithCredentials("invalid-email", "1234"))
        assertNull(vm.uiState.value.currentUser)

        assertFalse(vm.loginWithCredentials("hq.admin@masjidconnect360.org", "wrong"))
        assertNull(vm.uiState.value.currentUser)

        assertTrue(vm.loginWithCredentials("hq.admin@masjidconnect360.org", "1234"))
        assertNotNull(vm.uiState.value.currentUser)
        assertEquals("USR-HQ-01", vm.uiState.value.currentUser?.id)

        assertTrue(vm.requestPasswordReset("imam@masjidconnect360.org"))
        assertEquals("PASSWORD_RESET_REQUESTED", vm.uiState.value.auditLogs.first().action)
    }

    @Test
    fun `google auth and onboarding registration update state cleanly`() {
        val vm = MainViewModel()
        vm.onGoogleUserAuthenticated("uid-gmail-1", "Tariq Gmail", "wa702450@gmail.com")
        assertTrue(vm.uiState.value.isGoogleAuthenticated)
        assertEquals("uid-gmail-1", vm.uiState.value.firebaseUid)
        assertEquals("wa702450@gmail.com", vm.uiState.value.currentUser?.email)

        vm.logout()
        assertNull(vm.uiState.value.currentUser)
        assertFalse(vm.uiState.value.isGoogleAuthenticated)

        vm.registerMasjidFromOnboarding(
            applicantEmail = "new@masjid.org",
            name = "Masjid Al-Huda",
            address = "55 Station Road",
            stateName = "Maharashtra",
            district = "Pune",
            city = "Pune",
            pinCode = "411002",
            lat = 18.52,
            lng = 73.85,
            estYear = 2020,
            imamName = "Imam Bilal",
            imamPhone = "+91 98000 00001",
            chairmanName = "Haji Yusuf",
            treasurerName = "Salim",
            committeeCount = 5,
            landAreaSqFt = 3200,
            hallCapacity = 240,
            floors = 2,
            hasWudu = true,
            hasToilets = true,
            hasElectricity = true,
            hasWater = true,
            condition = "Good",
            regDocRef = "WAQF-2026-NEW",
            openingBalance = 15000.0
        )
        assertNotNull(vm.uiState.value.currentUser)
        assertTrue(vm.uiState.value.masjids.any { it.name == "Masjid Al-Huda" })
    }

    @Test
    fun `masjid registration form validator enforces name address and admin contact rules`() {
        val valid = com.example.ui.components.MasjidRegistrationFormData(
            masjidName = "Masjid-e-Aqsa Branch",
            address = "14 Crescent Road, Camp",
            stateName = "Maharashtra",
            district = "Pune",
            city = "Pune",
            pinCode = "411001",
            adminName = "Imam Rashid Ali",
            adminPhone = "+91 98765 43210",
            adminEmail = "admin@aqsamasjid.org",
            chairmanName = "Haji Abdul Karim",
            prayerHallCapacity = "450"
        )
        assertTrue(com.example.ui.components.validateMasjidRegistration(valid).isValid)

        val invalid = valid.copy(
            masjidName = "A",
            address = "12",
            pinCode = "1",
            adminName = "",
            adminPhone = "12345",
            adminEmail = "not-an-email",
            chairmanName = "",
            prayerHallCapacity = "0"
        )
        val errors = com.example.ui.components.validateMasjidRegistration(invalid)
        assertFalse(errors.isValid)
        assertNotNull(errors.masjidNameError)
        assertNotNull(errors.addressError)
        assertNotNull(errors.pinCodeError)
        assertNotNull(errors.adminNameError)
        assertNotNull(errors.adminPhoneError)
        assertNotNull(errors.adminEmailError)
        assertNotNull(errors.chairmanNameError)
        assertNotNull(errors.capacityError)
    }

    @Test
    fun `monthly photo upload records timestamp description and audit entry`() {
        val vm = MainViewModel()
        val imam = SampleDataRepository.demoUsers.first { it.id == "USR-IMAM-01" }
        vm.loginAsDemoUser(imam)

        vm.uploadMonthlyPhoto(
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-10",
            slot = com.example.model.PhotoSlot.FRONT,
            localUriString = "file:///cache/photos/front_test.jpg",
            gpsNote = "18.4689, 73.8902 (Camera Geo-ref)",
            description = "Main gate painted and clean",
            capturedAtOverride = "2026-10-15 09:30:00"
        )

        val submission = vm.uiState.value.photoSubmissions.firstOrNull {
            it.masjidId == "MSJ-MH-PUN-001" && it.monthKey == "2026-10"
        }
        assertNotNull(submission)
        val frontRecord = submission!!.records[com.example.model.PhotoSlot.FRONT]
        assertNotNull(frontRecord)
        assertEquals("2026-10-15 09:30:00", frontRecord!!.capturedAt)
        assertEquals("Main gate painted and clean", frontRecord.note)
        assertEquals("18.4689, 73.8902 (Camera Geo-ref)", frontRecord.gpsCoordinates)
        assertEquals("UPLOADED_PHOTO_FRONT", vm.uiState.value.auditLogs.first().action)
    }

    @Test
    fun `financial analytics computes multi-month trends category percentages and compact inr`() {
        val trend = com.example.data.FinancialAnalytics.buildMonthlyTrend(
            monthsNewestFirst = SampleDataRepository.availableMonths,
            selectedMasjidId = "MSJ-MH-PUN-001",
            incomes = SampleDataRepository.initialIncomes,
            expenses = SampleDataRepository.initialExpenses
        )
        assertEquals(4, trend.size)
        // Chronological order: Aug -> Nov
        assertEquals("2026-08", trend.first().monthKey)
        assertEquals("2026-11", trend.last().monthKey)
        assertTrue(trend.all { it.totalIncome > 0.0 })

        val novPoint = trend.last()
        assertEquals(novPoint.totalIncome - novPoint.approvedExpense, novPoint.netSurplus, 0.01)

        val incomeSlices = com.example.data.FinancialAnalytics.buildIncomeCategorySlices(
            incomes = SampleDataRepository.initialIncomes,
            selectedMasjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11"
        )
        assertTrue(incomeSlices.isNotEmpty())
        val pctSum = incomeSlices.sumOf { it.percentage.toDouble() }
        assertEquals(100.0, pctSum, 0.5)

        val consolidatedSummary = com.example.data.FinancialAnalytics.computeSummarySnapshot(
            masjids = SampleDataRepository.initialMasjids,
            selectedMasjidId = null,
            monthKey = "2026-11",
            incomes = SampleDataRepository.initialIncomes,
            expenses = SampleDataRepository.initialExpenses
        )
        assertTrue(consolidatedSummary.totalIncome > novPoint.totalIncome)
        assertEquals("₹1.5L", com.example.data.FinancialAnalytics.formatCompactInr(150_000.0))
        assertEquals("₹28k", com.example.data.FinancialAnalytics.formatCompactInr(28_000.0))
    }

    @Test
    fun `financial export service generates consolidated pdf and 4-sheet xlsx and copies to uri`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val service = AndroidFinancialExportService(context)
        val branch = SampleDataRepository.initialMasjids.first()
        val allBranches = SampleDataRepository.initialMasjids
        val monthIncomes = SampleDataRepository.initialIncomes.filter { it.monthKey == "2026-11" }
        val monthExpenses = SampleDataRepository.initialExpenses.filter { it.monthKey == "2026-11" }

        val consolidatedRequest = FinancialExportRequest(
            branch = branch,
            monthKey = "2026-11",
            incomes = monthIncomes,
            expenses = monthExpenses,
            consolidatedBranches = allBranches,
            includeConsolidatedAllBranches = true
        )

        val pdfResult = service.exportPdf(consolidatedRequest)
        assertTrue(pdfResult.isSuccess)
        val pdfExported = pdfResult.getOrThrow()
        assertEquals("application/pdf", pdfExported.mimeType)
        val pdfFile = File(File(context.cacheDir, "reports"), pdfExported.fileName)
        assertTrue(pdfFile.exists())
        assertEquals("%PDF", pdfFile.readBytes().take(4).toByteArray().toString(Charsets.US_ASCII))

        val xlsxResult = service.exportXlsx(consolidatedRequest)
        assertTrue(xlsxResult.isSuccess)
        val xlsxExported = xlsxResult.getOrThrow()
        assertEquals(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            xlsxExported.mimeType
        )
        val xlsxFile = File(File(context.cacheDir, "reports"), xlsxExported.fileName)
        assertTrue(xlsxFile.exists())
        assertEquals("PK", xlsxFile.readBytes().take(2).toByteArray().toString(Charsets.US_ASCII))

        ZipFile(xlsxFile).use { zip ->
            val entryNames = zip.entries().toList().map { it.name }.toSet()
            assertTrue(entryNames.contains("xl/worksheets/sheet1.xml"))
            assertTrue(entryNames.contains("xl/worksheets/sheet2.xml"))
            assertTrue(entryNames.contains("xl/worksheets/sheet3.xml"))
            assertTrue(entryNames.contains("xl/worksheets/sheet4.xml"))

            val workbookXml = zip.getInputStream(zip.getEntry("xl/workbook.xml"))
                .bufferedReader().use { it.readText() }
            assertTrue(workbookXml.contains("Category Analytics"))

            val summaryXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml"))
                .bufferedReader().use { it.readText() }
            assertTrue(summaryXml.contains("HQ_CONSOLIDATED"))

            val incomeXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet2.xml"))
                .bufferedReader().use { it.readText() }
            assertTrue(incomeXml.contains("Consolidated HQ"))

            val analyticsXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet4.xml"))
                .bufferedReader().use { it.readText() }
            assertTrue(analyticsXml.contains("Category Analytics Breakdown"))
        }

        val destFile = File(context.cacheDir, "copied_statement.pdf")
        if (destFile.exists()) destFile.delete()
        val copyResult = service.copyExportedFileToUri(
            sourceUriString = Uri.fromFile(pdfFile).toString(),
            destinationUri = Uri.fromFile(destFile)
        )
        assertTrue(copyResult.isSuccess)
        assertTrue(destFile.exists())
        assertEquals(pdfFile.length(), destFile.length())
    }

    @Test
    fun `expense threshold breach and high expense trigger critical threshold alerts`() {
        val vm = MainViewModel()
        val hq = SampleDataRepository.demoUsers.first { it.id == "USR-HQ-01" }
        vm.loginAsDemoUser(hq)

        // Lower branch threshold below current November 2026 spend for MSJ-MH-PUN-001
        vm.saveExpenseThreshold(
            masjidId = "MSJ-MH-PUN-001",
            monthlyLimitInr = 45000.0,
            warningRatio = 0.80,
            includePendingBills = true,
            isEnabled = true
        )

        val thresholdAlert = vm.uiState.value.alerts.firstOrNull {
            it.category == com.example.model.AlertCategory.EXPENSE_THRESHOLD &&
                it.masjidId == "MSJ-MH-PUN-001"
        }
        assertNotNull(thresholdAlert)
        assertEquals(com.example.model.AlertSeverity.CRITICAL, thresholdAlert!!.severity)

        // Raise threshold high enough and verify breach alert clears
        vm.saveExpenseThreshold(
            masjidId = "MSJ-MH-PUN-001",
            monthlyLimitInr = 200000.0,
            warningRatio = 0.80,
            includePendingBills = true,
            isEnabled = true
        )
        val clearedAlert = vm.uiState.value.alerts.firstOrNull {
            it.category == com.example.model.AlertCategory.EXPENSE_THRESHOLD &&
                it.masjidId == "MSJ-MH-PUN-001"
        }
        assertNull(clearedAlert)

        // Adding a large expense above the raised limit triggers breach alert again
        vm.addExpenseEntry(
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            category = ExpenseCategory.CONSTRUCTION,
            itemName = "Roof Waterproofing Slab Work",
            description = "Major structural waterproofing",
            quantity = 1.0,
            unit = "Job",
            unitPriceInr = 165000.0,
            vendorName = "Deccan Civil Works",
            billPhotoUri = null
        )
        val newBreach = vm.uiState.value.alerts.firstOrNull {
            it.category == com.example.model.AlertCategory.EXPENSE_THRESHOLD &&
                it.masjidId == "MSJ-MH-PUN-001"
        }
        assertNotNull(newBreach)
        assertEquals(com.example.model.AlertSeverity.CRITICAL, newBreach!!.severity)
    }

    @Test
    fun `critical payment due dates custom alerts and notification channels work cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = MainViewModel()
        val hq = SampleDataRepository.demoUsers.first { it.id == "USR-HQ-01" }
        vm.loginAsDemoUser(hq)

        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val dueTomorrow = fmt.format(
            java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, 1) }.time
        )
        val overdueDate = fmt.format(
            java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -2) }.time
        )

        vm.addPaymentObligation(
            masjidId = "MSJ-MH-PUN-001",
            title = "Municipal Water Tax",
            category = ExpenseCategory.WATER,
            vendorOrPayee = "PMC Water Dept",
            amountInr = 8500.0,
            dueDate = dueTomorrow,
            reminderDaysBefore = 3,
            isCritical = true,
            notes = "Urgent utility clearance"
        )
        vm.addPaymentObligation(
            masjidId = "MSJ-MH-PUN-002",
            title = "Generator Maintenance Bill",
            category = ExpenseCategory.MAINTENANCE,
            vendorOrPayee = "PowerCare Pune",
            amountInr = 6200.0,
            dueDate = overdueDate,
            reminderDaysBefore = 3,
            isCritical = true,
            notes = "Already past due"
        )

        val alerts = vm.uiState.value.alerts
        val dueSoonAlert = alerts.firstOrNull {
            it.category == com.example.model.AlertCategory.PAYMENT_DUE &&
                it.title.contains("Municipal Water Tax")
        }
        val overdueAlert = alerts.firstOrNull {
            it.category == com.example.model.AlertCategory.PAYMENT_DUE &&
                it.title.contains("Generator Maintenance Bill")
        }
        assertNotNull(dueSoonAlert)
        assertEquals(com.example.model.AlertSeverity.CRITICAL, dueSoonAlert!!.severity)
        assertNotNull(overdueAlert)
        assertEquals(com.example.model.AlertSeverity.CRITICAL, overdueAlert!!.severity)

        // Marking payment paid removes its alert
        val waterId = vm.uiState.value.paymentObligations.first { it.title == "Municipal Water Tax" }.id
        vm.markPaymentObligationPaid(waterId)
        assertNull(
            vm.uiState.value.alerts.firstOrNull {
                it.category == com.example.model.AlertCategory.PAYMENT_DUE &&
                    it.title.contains("Municipal Water Tax")
            }
        )

        // Custom alert for any other reason + read/dismiss lifecycle
        vm.issueCustomAdminAlert(
            masjidId = null,
            title = "Ramadan Inspection Readiness Notice",
            message = "Verify Wudu taps and backup lighting before Friday.",
            severity = com.example.model.AlertSeverity.WARNING,
            category = com.example.model.AlertCategory.GOVERNANCE_NOTICE
        )
        val custom = vm.uiState.value.alerts.firstOrNull {
            it.title == "Ramadan Inspection Readiness Notice"
        }
        assertNotNull(custom)
        assertFalse(custom!!.isRead)

        vm.markAlertRead(custom.id)
        assertTrue(vm.uiState.value.alerts.first { it.id == custom.id }.isRead)

        vm.dismissAlert(custom.id)
        assertTrue(vm.uiState.value.alerts.first { it.id == custom.id }.isDismissed)

        // Verify date helper & OS NotificationChannels registration
        assertEquals(3, com.example.data.NotificationAlertEngine.daysBetweenDates("2026-11-28", "2026-12-01"))
        com.example.notifications.MasjidNotificationHelper.ensureChannelsCreated(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        assertNotNull(nm.getNotificationChannel(com.example.notifications.MasjidNotificationHelper.CHANNEL_BUDGET_THRESHOLDS))
        assertNotNull(nm.getNotificationChannel(com.example.notifications.MasjidNotificationHelper.CHANNEL_PAYMENT_DUE))
        assertNotNull(nm.getNotificationChannel(com.example.notifications.MasjidNotificationHelper.CHANNEL_ADMIN_NOTICES))
    }

    @Test
    fun `language toggle switches between English LTR and Arabic RTL and persists preference`() = runBlocking {
        kotlinx.coroutines.withTimeout(10_000L) {
            val vm = MainViewModel()
            assertEquals(com.example.localization.AppLanguage.ENGLISH, vm.uiState.value.language)
            assertFalse(vm.uiState.value.language.isRtl)

            // Toggle English -> Arabic (RTL)
            vm.toggleEnglishArabic()
            assertEquals(com.example.localization.AppLanguage.ARABIC, vm.uiState.value.language)
            assertTrue(vm.uiState.value.language.isRtl)
            assertEquals("ar", vm.uiState.value.language.code)
            assertEquals("مسجد كونكت 360", com.example.localization.stringsFor(vm.uiState.value.language).appTitle)

            // Toggle Arabic -> English (LTR)
            vm.toggleEnglishArabic()
            assertEquals(com.example.localization.AppLanguage.ENGLISH, vm.uiState.value.language)
            assertFalse(vm.uiState.value.language.isRtl)

            // Verify Chinese (zh) and Russian (ru) language selection, LTR mode & translations
            assertEquals(com.example.localization.AppLanguage.CHINESE, com.example.localization.appLanguageFromCode("ZH"))
            assertEquals(com.example.localization.AppLanguage.RUSSIAN, com.example.localization.appLanguageFromCode("ru"))

            vm.setLanguage(com.example.localization.AppLanguage.CHINESE)
            assertEquals(com.example.localization.AppLanguage.CHINESE, vm.uiState.value.language)
            assertFalse(vm.uiState.value.language.isRtl)
            assertEquals("中文", vm.uiState.value.language.nativeName)
            assertEquals("清真寺互联 360", com.example.localization.stringsFor(com.example.localization.AppLanguage.CHINESE).appTitle)
            assertEquals("清真寺地图定位", com.example.localization.stringsFor(com.example.localization.AppLanguage.CHINESE).masjidLocatorTitle)

            vm.setLanguage(com.example.localization.AppLanguage.RUSSIAN)
            assertEquals(com.example.localization.AppLanguage.RUSSIAN, vm.uiState.value.language)
            assertFalse(vm.uiState.value.language.isRtl)
            assertEquals("Русский", vm.uiState.value.language.nativeName)
            assertEquals("Масджид Коннект 360", com.example.localization.stringsFor(com.example.localization.AppLanguage.RUSSIAN).appTitle)
            assertEquals("Локатор мечетей", com.example.localization.stringsFor(com.example.localization.AppLanguage.RUSSIAN).masjidLocatorTitle)

            assertEquals(
                com.example.localization.AppLanguage.ARABIC,
                com.example.localization.appLanguageFromCode("AR")
            )
            assertEquals(
                com.example.localization.AppLanguage.ENGLISH,
                com.example.localization.appLanguageFromCode("unknown")
            )

            // Verify DataStore persistence round-trip off the Robolectric main thread
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val context = ApplicationProvider.getApplicationContext<Context>()
                val store = com.example.localization.LanguagePreferencesStore(context)
                store.saveLanguage(com.example.localization.AppLanguage.ARABIC)
                assertEquals(com.example.localization.AppLanguage.ARABIC, store.loadLanguage())
                store.saveLanguage(com.example.localization.AppLanguage.CHINESE)
                assertEquals(com.example.localization.AppLanguage.CHINESE, store.loadLanguage())
                store.saveLanguage(com.example.localization.AppLanguage.RUSSIAN)
                assertEquals(com.example.localization.AppLanguage.RUSSIAN, store.loadLanguage())
                store.saveLanguage(com.example.localization.AppLanguage.ENGLISH)
                assertEquals(com.example.localization.AppLanguage.ENGLISH, store.loadLanguage())
            }
        }
    }

    @Test
    fun `export history logs pdf and xlsx exports persists locally and regenerates on redownload`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val historyStore = com.example.reports.ExportHistoryStore(context)
        historyStore.clearHistory()

        val vm = MainViewModel(exportHistoryStore = historyStore)
        val hq = SampleDataRepository.demoUsers.first { it.id == "USR-HQ-01" }
        vm.loginAsDemoUser(hq)

        vm.exportReport(context, "PDF")
        // Pump Robolectric main looper so viewModelScope continuations run cleanly
        val deadlinePdf = System.currentTimeMillis() + 5000L
        while (vm.uiState.value.exportHistory.isEmpty() && System.currentTimeMillis() < deadlinePdf) {
            shadowOf(Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(50)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, vm.uiState.value.exportHistory.size)
        val pdfLog = vm.uiState.value.exportHistory.first()
        assertEquals("PDF", pdfLog.formatLabel)
        assertTrue(pdfLog.fileName.endsWith(".pdf"))
        assertTrue(pdfLog.fileSizeBytes > 0L)

        vm.exportReport(context, "XLSX")
        val deadlineXlsx = System.currentTimeMillis() + 5000L
        while (vm.uiState.value.exportHistory.size < 2 && System.currentTimeMillis() < deadlineXlsx) {
            shadowOf(Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(50)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(2, vm.uiState.value.exportHistory.size)
        val xlsxLog = vm.uiState.value.exportHistory.first()
        assertEquals("Excel (.xlsx)", xlsxLog.formatLabel)
        assertTrue(xlsxLog.fileName.endsWith(".xlsx"))

        // Verify ExportHistoryStore JSON round-trip persistence
        val persisted = historyStore.loadHistory()
        assertEquals(2, persisted.size)
        assertEquals(xlsxLog.id, persisted.first().id)

        // Delete cached & archived copies to test automatic regeneration fallback on re-download
        if (pdfLog.localFilePath.isNotBlank()) File(pdfLog.localFilePath).delete()
        File(File(context.cacheDir, "reports"), pdfLog.fileName).delete()

        val redownloadDest = File(context.cacheDir, "redownloaded_history_test.pdf")
        if (redownloadDest.exists()) redownloadDest.delete()
        vm.redownloadExportLog(context, pdfLog, Uri.fromFile(redownloadDest))

        val deadlineRedownload = System.currentTimeMillis() + 5000L
        while ((!redownloadDest.exists() || redownloadDest.length() == 0L) && System.currentTimeMillis() < deadlineRedownload) {
            shadowOf(Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(50)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(redownloadDest.exists())
        assertTrue(redownloadDest.length() > 500L)
        assertEquals("%PDF", redownloadDest.readBytes().take(4).toByteArray().toString(Charsets.US_ASCII))
    }

    @Test
    fun `worldwide cities and postal pin directory searches globally and auto-fills unadjusted fields`() {
        val repo = com.example.data.WorldwideLocationsRepository
        assertTrue(repo.globalCities.size >= 100)
        assertTrue(repo.continents.containsAll(listOf("All", "South Asia", "Middle East", "Europe", "North America", "Africa", "Oceania", "South America")))

        val ukByPin = repo.searchOffline("E16AN", "Europe")
        assertTrue(ukByPin.any { it.city == "London" && it.country == "United Kingdom" && it.postalOrPinCode == "E1 6AN" })

        val makkahMatch = repo.findMatchForAutoFill("Makkah", "")
        assertNotNull(makkahMatch)
        assertEquals("Saudi Arabia", makkahMatch!!.country)
        assertEquals("24231", makkahMatch.postalOrPinCode)

        val tokyoByPin = repo.findMatchForAutoFill("", "100-0001")
        assertNotNull(tokyoByPin)
        assertEquals("Tokyo", tokyoByPin!!.city)
        assertEquals("Japan", tokyoByPin.country)

        val kondhwaByPin = repo.findMatchForAutoFill("", "411048")
        assertNotNull(kondhwaByPin)
        assertEquals("India", kondhwaByPin!!.country)

        // Registration validator accepts international country + alphanumeric postal codes
        val intlValid = com.example.ui.components.MasjidRegistrationFormData(
            masjidName = "East London Central Mosque",
            address = "46 Whitechapel Road",
            country = "United Kingdom",
            stateName = "Greater London",
            district = "Tower Hamlets",
            city = "London",
            pinCode = "E1 6AN",
            latitude = "51.5194",
            longitude = "-0.0715",
            adminName = "Imam Yusuf Patel",
            adminPhone = "+44 20 7650 3000",
            adminEmail = "admin@eastlondonmosque.org.uk",
            chairmanName = "Haji Tariq Rahman",
            prayerHallCapacity = "2500"
        )
        assertTrue(com.example.ui.components.validateMasjidRegistration(intlValid).isValid)

        val canadaValid = intlValid.copy(
            country = "Canada",
            stateName = "Ontario",
            district = "Toronto Division",
            city = "Toronto",
            pinCode = "M5V 2T6"
        )
        assertTrue(com.example.ui.components.validateMasjidRegistration(canadaValid).isValid)

        // ViewModel auto-fills unadjusted blank country/state/district/PIN when registering by city
        val vm = MainViewModel()
        vm.loginAsDemoUser(SampleDataRepository.demoUsers.first { it.id == "USR-HQ-01" })
        vm.registerNewMasjid(
            name = "Masjid Al-Haram Annex",
            address = "10 Ibrahim Al Khalil St",
            stateName = "",
            district = "",
            city = "Makkah",
            pinCode = "",
            lat = 21.4225,
            lng = 39.8262,
            estYear = 2021,
            imamName = "Sheikh Abdullah",
            imamPhone = "+966 50 123 4567",
            chairmanName = "Tariq Mansoor",
            treasurerName = "Salman",
            committeeCount = 7,
            landAreaSqFt = 5000,
            hallCapacity = 600,
            floors = 2,
            hasWudu = true,
            hasToilets = true,
            hasElectricity = true,
            hasWater = true,
            condition = "Excellent",
            regDocRef = "KSA-REG-01",
            openingBalance = 50000.0,
            country = ""
        )
        val created = vm.uiState.value.masjids.first { it.name == "Masjid Al-Haram Annex" }
        assertEquals("Saudi Arabia", created.country)
        assertEquals("Makkah Province", created.state)
        assertEquals("24231", created.pinCode)
    }

    @Test
    fun `masjid locator filters pins by city branch type query and calculates distance`() {
        val all = SampleDataRepository.initialMasjids
        val cities = com.example.ui.screens.MasjidLocatorFilterEngine.availableCities(all)
        assertEquals(listOf("Bengaluru", "Lucknow", "New Delhi", "Pune"), cities)

        // Filter by City ("Pune")
        val puneOnly = com.example.ui.screens.MasjidLocatorFilterEngine.filterMasjids(
            masjids = all,
            selectedCity = "Pune"
        )
        assertEquals(2, puneOnly.size)
        assertTrue(puneOnly.all { it.city == "Pune" })

        // Filter by Branch Type (CENTRAL_JAMA)
        val centralJama = com.example.ui.screens.MasjidLocatorFilterEngine.filterMasjids(
            masjids = all,
            selectedBranchType = com.example.model.MasjidBranchType.CENTRAL_JAMA
        )
        assertEquals(2, centralJama.size)
        assertTrue(centralJama.all { it.branchType == com.example.model.MasjidBranchType.CENTRAL_JAMA })

        // Combined City ("Pune") + Branch Type (EIDGAH_COMPLEX)
        val puneEidgah = com.example.ui.screens.MasjidLocatorFilterEngine.filterMasjids(
            masjids = all,
            selectedCity = "Pune",
            selectedBranchType = com.example.model.MasjidBranchType.EIDGAH_COMPLEX
        )
        assertEquals(1, puneEidgah.size)
        assertEquals("MSJ-MH-PUN-002", puneEidgah.first().masjidId)

        // Approved-only filter excludes PENDING_HQ Lucknow musalla
        val approvedMusalla = com.example.ui.screens.MasjidLocatorFilterEngine.filterMasjids(
            masjids = all,
            selectedBranchType = com.example.model.MasjidBranchType.MUSALLA,
            approvedOnly = true
        )
        assertTrue(approvedMusalla.isEmpty())

        // Haversine distance between Pune Camp & Kondhwa (~5-6 km)
        val dist = com.example.ui.screens.MasjidLocatorFilterEngine.distanceKm(
            18.5142, 73.8794, 18.4689, 73.8902
        )
        assertTrue(dist in 3.0..8.0)

        // Newly registered masjid retains its chosen MasjidBranchType for Locator filtering
        val vm = MainViewModel()
        vm.loginAsDemoUser(SampleDataRepository.demoUsers.first { it.id == "USR-HQ-01" })
        vm.registerNewMasjid(
            name = "Highway Noor Musalla",
            address = "Expressway Toll Plaza Km 42",
            stateName = "Maharashtra",
            district = "Pune",
            city = "Pune",
            pinCode = "411045",
            lat = 18.6100,
            lng = 73.7500,
            estYear = 2024,
            imamName = "Hafiz Salman",
            imamPhone = "+91 98220 11223",
            chairmanName = "Tariq",
            treasurerName = "Bilal",
            committeeCount = 5,
            landAreaSqFt = 2500,
            hallCapacity = 180,
            floors = 1,
            hasWudu = true,
            hasToilets = true,
            hasElectricity = true,
            hasWater = true,
            condition = "Excellent",
            regDocRef = "HWY-2024-01",
            openingBalance = 12000.0,
            country = "India",
            branchType = com.example.model.MasjidBranchType.HIGHWAY_TRAVELERS
        )
        val travelers = com.example.ui.screens.MasjidLocatorFilterEngine.filterMasjids(
            masjids = vm.uiState.value.masjids,
            selectedCity = "Pune",
            selectedBranchType = com.example.model.MasjidBranchType.HIGHWAY_TRAVELERS
        )
        assertEquals(1, travelers.size)
        assertEquals("Highway Noor Musalla", travelers.first().name)
    }

    @Test
    fun `masjid pin action helpers format navigation dial contact and search queries`() {
        val masjid = SampleDataRepository.initialMasjids.first().copy(
            imamPhone = "+91 98220-11223"
        )
        val dialUri = com.example.ui.components.MasjidMapActionHelpers.buildDialUri(masjid.imamPhone)
        assertNotNull(dialUri)
        assertEquals("tel:+919822011223", dialUri.toString())

        val navUri = com.example.ui.components.MasjidMapActionHelpers.buildNavigationUri(masjid)
        assertTrue(navUri.toString().startsWith("geo:18.4689,73.8902"))
        assertTrue(navUri.toString().contains("Masjid-e-Noor"))

        val shareSummary = com.example.ui.components.MasjidMapActionHelpers.buildShareLocationSummary(masjid)
        assertTrue(shareSummary.contains("Masjid-e-Noor Central"))
        assertTrue(shareSummary.contains("411048"))
        assertTrue(shareSummary.contains("https://www.google.com/maps/search/?api=1&query=18.4689,73.8902"))

        // Search UI query matches by PIN code and branch type label
        val byPin = com.example.ui.screens.MasjidLocatorFilterEngine.filterMasjids(
            masjids = SampleDataRepository.initialMasjids,
            searchQuery = "560005"
        )
        assertEquals(1, byPin.size)
        assertEquals("MSJ-KA-BLR-004", byPin.first().masjidId)

        val byTypeLabel = com.example.ui.screens.MasjidLocatorFilterEngine.filterMasjids(
            masjids = SampleDataRepository.initialMasjids,
            searchQuery = "Eidgah"
        )
        assertEquals(1, byTypeLabel.size)
        assertEquals("MSJ-MH-PUN-002", byTypeLabel.first().masjidId)
    }

    @Test
    fun `main activity startup and notification dispatch do not crash without maps key or play services`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Notification channel & vector small-icon dispatch must never throw
        val testAlert = com.example.model.AdminNotificationAlert(
            id = "ALT-SMOKE-01",
            ruleKey = "smoke_test_rule",
            masjidId = "MSJ-MH-PUN-001",
            title = "Monthly Audit Notice",
            message = "Verify notification small icon renders safely.",
            category = com.example.model.AlertCategory.GOVERNANCE_NOTICE,
            severity = com.example.model.AlertSeverity.INFO,
            timestamp = "2026-12-04",
            targetRoute = com.example.model.AppRoute.HOME
        )
        com.example.notifications.MasjidNotificationHelper.ensureChannelsCreated(context)
        com.example.notifications.MasjidNotificationHelper.dispatchAlertNotification(context, testAlert)

        // Launching MainActivity via Robolectric must complete setup without throwing
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        shadowOf(Looper.getMainLooper()).idle()
        val activity = controller.get()
        assertNotNull(activity)
        assertFalse(activity.isFinishing)
    }
}
