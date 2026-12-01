package com.example.data

import com.example.R
import com.example.model.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SampleDataRepository {

    val availableMonths = listOf("2026-11", "2026-10", "2026-09", "2026-08")

    val demoUsers: List<DemoUser> = listOf(
        DemoUser(
            id = "USR-HQ-01",
            name = "Maulana Tariq Qureshi",
            email = "hq.admin@masjidconnect360.org",
            role = UserRole.HQ_ADMIN,
            assignedMasjidId = null,
            district = "Central HQ"
        ),
        DemoUser(
            id = "USR-DST-01",
            name = "Salman Ansari",
            email = "district.pune@masjidconnect360.org",
            role = UserRole.DISTRICT_ADMIN,
            assignedMasjidId = null,
            district = "Pune"
        ),
        DemoUser(
            id = "USR-INS-01",
            name = "Engr. Zubair Shaikh",
            email = "inspector.pune@masjidconnect360.org",
            role = UserRole.MASJID_INSPECTOR,
            assignedMasjidId = null,
            district = "Pune"
        ),
        DemoUser(
            id = "USR-IMAM-01",
            name = "Imam Hafiz Rashid Ali",
            email = "imam.noor@masjidconnect360.org",
            role = UserRole.LOCAL_IMAM,
            assignedMasjidId = "MSJ-MH-PUN-001",
            district = "Pune"
        ),
        DemoUser(
            id = "USR-CHR-01",
            name = "Haji Abdul Karim",
            email = "chairman.noor@masjidconnect360.org",
            role = UserRole.COMMITTEE_CHAIRMAN,
            assignedMasjidId = "MSJ-MH-PUN-001",
            district = "Pune"
        ),
        DemoUser(
            id = "USR-TRS-01",
            name = "Farhan Merchant",
            email = "treasurer.noor@masjidconnect360.org",
            role = UserRole.TREASURER,
            assignedMasjidId = "MSJ-MH-PUN-001",
            district = "Pune"
        ),
        DemoUser(
            id = "USR-MFT-01",
            name = "Mufti Khalid Nadwi",
            email = "mufti.board@masjidconnect360.org",
            role = UserRole.MUFTI,
            assignedMasjidId = null,
            district = "Religious Board"
        ),
        DemoUser(
            id = "USR-AUD-01",
            name = "CA Imran Siddiqui",
            email = "auditor@masjidconnect360.org",
            role = UserRole.AUDITOR,
            assignedMasjidId = null,
            district = "Audit Wing"
        )
    )

    val initialMasjids: List<MasjidBranch> = listOf(
        MasjidBranch(
            masjidId = "MSJ-MH-PUN-001",
            name = "Masjid-e-Noor Central",
            address = "42 Crescent Lane, Kondhwa Khurd",
            state = "Maharashtra",
            district = "Pune",
            city = "Pune",
            pinCode = "411048",
            latitude = 18.4689,
            longitude = 73.8902,
            establishmentYear = 1998,
            imamName = "Imam Hafiz Rashid Ali",
            imamPhone = "+91 98XXX X4102",
            chairmanName = "Haji Abdul Karim",
            treasurerName = "Farhan Merchant",
            committeeMemberCount = 9,
            landAreaSqFt = 8400,
            prayerHallCapacity = 650,
            floors = 3,
            hasWudu = true,
            hasToilets = true,
            hasElectricity = true,
            hasWater = true,
            condition = "Good — Solar Inverter Active",
            registrationDocRef = "WAQF-MH-1998-4421",
            status = RegistrationStatus.APPROVED,
            openingBalanceInr = 148500.0,
            heroDrawableRes = R.drawable.img_sample_front,
            branchType = MasjidBranchType.CENTRAL_JAMA
        ),
        MasjidBranch(
            masjidId = "MSJ-MH-PUN-002",
            name = "Masjid Al-Falah Camp",
            address = "18 MG Road East, Camp",
            state = "Maharashtra",
            district = "Pune",
            city = "Pune",
            pinCode = "411001",
            latitude = 18.5142,
            longitude = 73.8794,
            establishmentYear = 1974,
            imamName = "Maulana Yusuf Azmi",
            imamPhone = "+91 98XXX X8821",
            chairmanName = "Nadeem Patel",
            treasurerName = "Asif Tamboli",
            committeeMemberCount = 11,
            landAreaSqFt = 12000,
            prayerHallCapacity = 900,
            floors = 2,
            hasWudu = true,
            hasToilets = true,
            hasElectricity = true,
            hasWater = true,
            condition = "Good — Roof Waterproofing Due",
            registrationDocRef = "WAQF-MH-1974-1093",
            status = RegistrationStatus.APPROVED,
            openingBalanceInr = 212000.0,
            heroDrawableRes = R.drawable.img_sample_hall,
            branchType = MasjidBranchType.EIDGAH_COMPLEX
        ),
        MasjidBranch(
            masjidId = "MSJ-DL-SOU-003",
            name = "Masjid Baitul Salam",
            address = "Block C, Zakir Nagar, Okhla",
            state = "Delhi",
            district = "South East Delhi",
            city = "New Delhi",
            pinCode = "110025",
            latitude = 28.5672,
            longitude = 77.2791,
            establishmentYear = 2006,
            imamName = "Qari Bilal Ahmad",
            imamPhone = "+91 99XXX X3310",
            chairmanName = "Dr. Rizwan Khan",
            treasurerName = "Shoaib Mirza",
            committeeMemberCount = 7,
            landAreaSqFt = 5200,
            prayerHallCapacity = 420,
            floors = 3,
            hasWudu = true,
            hasToilets = true,
            hasElectricity = true,
            hasWater = true,
            condition = "Excellent",
            registrationDocRef = "DL-SOC-2006-782",
            status = RegistrationStatus.APPROVED,
            openingBalanceInr = 94200.0,
            heroDrawableRes = R.drawable.img_sample_front,
            branchType = MasjidBranchType.NEIGHBORHOOD
        ),
        MasjidBranch(
            masjidId = "MSJ-KA-BLR-004",
            name = "Masjid-e-Quba Frazer Town",
            address = "77 Mosque Road, Frazer Town",
            state = "Karnataka",
            district = "Bengaluru Urban",
            city = "Bengaluru",
            pinCode = "560005",
            latitude = 12.9968,
            longitude = 77.6132,
            establishmentYear = 2012,
            imamName = "Maulana Ilyas Baig",
            imamPhone = "+91 97XXX X5512",
            chairmanName = "Syed Waseem",
            treasurerName = "Junaid Pasha",
            committeeMemberCount = 8,
            landAreaSqFt = 6800,
            prayerHallCapacity = 540,
            floors = 2,
            hasWudu = true,
            hasToilets = true,
            hasElectricity = true,
            hasWater = true,
            condition = "Good",
            registrationDocRef = "KA-TR-2012-331",
            status = RegistrationStatus.APPROVED,
            openingBalanceInr = 175600.0,
            heroDrawableRes = R.drawable.img_sample_hall,
            branchType = MasjidBranchType.CENTRAL_JAMA
        ),
        MasjidBranch(
            masjidId = "MSJ-UP-LKO-005",
            name = "Masjid-e-Rehman Gomti",
            address = "Plot 14, Chinhat Road",
            state = "Uttar Pradesh",
            district = "Lucknow",
            city = "Lucknow",
            pinCode = "226028",
            latitude = 26.8721,
            longitude = 81.0235,
            establishmentYear = 2021,
            imamName = "Hafiz Anas Siddiqui",
            imamPhone = "+91 94XXX X7109",
            chairmanName = "Haji Maqbool Hasan",
            treasurerName = "Danish Kidwai",
            committeeMemberCount = 6,
            landAreaSqFt = 4100,
            prayerHallCapacity = 320,
            floors = 2,
            hasWudu = true,
            hasToilets = true,
            hasElectricity = true,
            hasWater = false,
            condition = "Under Phase-2 Finishing",
            registrationDocRef = "UP-REG-2021-889",
            status = RegistrationStatus.PENDING_HQ,
            openingBalanceInr = 38000.0,
            heroDrawableRes = R.drawable.img_sample_front,
            branchType = MasjidBranchType.MUSALLA
        )
    )

    val initialIncomes: List<IncomeEntry> = listOf(
        IncomeEntry(
            id = "INC-101",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            date = "2026-11-06",
            category = IncomeCategory.FRIDAY_DONATION,
            amountInr = 28450.0,
            paymentMethod = PaymentMethod.CASH,
            receiptNumber = "RCP-2611-001",
            donorName = "Jumu'ah Collection Box",
            recordedBy = "Farhan Merchant"
        ),
        IncomeEntry(
            id = "INC-102",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            date = "2026-11-10",
            category = IncomeCategory.MONTHLY_CONTRIBUTION,
            amountInr = 35000.0,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            receiptNumber = "RCP-2611-002",
            donorName = "42 Monthly Subscribers",
            recordedBy = "Farhan Merchant"
        ),
        IncomeEntry(
            id = "INC-103",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            date = "2026-11-13",
            category = IncomeCategory.FRIDAY_DONATION,
            amountInr = 31200.0,
            paymentMethod = PaymentMethod.CASH,
            receiptNumber = "RCP-2611-003",
            donorName = "Jumu'ah Collection Box",
            recordedBy = "Farhan Merchant"
        ),
        IncomeEntry(
            id = "INC-104",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            date = "2026-11-18",
            category = IncomeCategory.SADAQAH,
            amountInr = 15000.0,
            paymentMethod = PaymentMethod.UPI,
            receiptNumber = "RCP-2611-004",
            donorName = "Anonymous Well-wisher",
            recordedBy = "Farhan Merchant"
        ),
        IncomeEntry(
            id = "INC-105",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            date = "2026-11-20",
            category = IncomeCategory.FRIDAY_DONATION,
            amountInr = 26900.0,
            paymentMethod = PaymentMethod.CASH,
            receiptNumber = "RCP-2611-005",
            donorName = "Jumu'ah Collection Box",
            recordedBy = "Farhan Merchant"
        ),
        IncomeEntry(
            id = "INC-201",
            masjidId = "MSJ-MH-PUN-002",
            monthKey = "2026-11",
            date = "2026-11-13",
            category = IncomeCategory.FRIDAY_DONATION,
            amountInr = 44500.0,
            paymentMethod = PaymentMethod.CASH,
            receiptNumber = "RCP-AF-019",
            donorName = "Jumu'ah Collection",
            recordedBy = "Asif Tamboli"
        ),
        IncomeEntry(
            id = "INC-202",
            masjidId = "MSJ-MH-PUN-002",
            monthKey = "2026-11",
            date = "2026-11-17",
            category = IncomeCategory.CONSTRUCTION,
            amountInr = 65000.0,
            paymentMethod = PaymentMethod.CHEQUE,
            receiptNumber = "RCP-AF-020",
            donorName = "Haji Yusuf Trust",
            recordedBy = "Asif Tamboli"
        ),
        IncomeEntry(
            id = "INC-301",
            masjidId = "MSJ-DL-SOU-003",
            monthKey = "2026-11",
            date = "2026-11-14",
            category = IncomeCategory.GENERAL_DONATION,
            amountInr = 52000.0,
            paymentMethod = PaymentMethod.UPI,
            receiptNumber = "RCP-DL-112",
            donorName = "Community Donors",
            recordedBy = "Shoaib Mirza"
        ),
        IncomeEntry(
            id = "INC-401",
            masjidId = "MSJ-KA-BLR-004",
            monthKey = "2026-11",
            date = "2026-11-15",
            category = IncomeCategory.ZAKAT,
            amountInr = 78000.0,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            receiptNumber = "RCP-KA-088",
            donorName = "Local Welfare Contributors",
            recordedBy = "Junaid Pasha"
        ),
        // Historical multi-month financial entries (2026-10, 2026-09, 2026-08) for monthly trend charts
        IncomeEntry(
            id = "INC-106",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-10",
            date = "2026-10-09",
            category = IncomeCategory.FRIDAY_DONATION,
            amountInr = 62400.0,
            paymentMethod = PaymentMethod.CASH,
            receiptNumber = "RCP-2610-001",
            donorName = "4-Week Jumu'ah Collections",
            recordedBy = "Farhan Merchant"
        ),
        IncomeEntry(
            id = "INC-107",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-10",
            date = "2026-10-18",
            category = IncomeCategory.MONTHLY_CONTRIBUTION,
            amountInr = 34000.0,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            receiptNumber = "RCP-2610-002",
            donorName = "40 Monthly Subscribers",
            recordedBy = "Farhan Merchant"
        ),
        IncomeEntry(
            id = "INC-108",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-10",
            date = "2026-10-25",
            category = IncomeCategory.CONSTRUCTION,
            amountInr = 25000.0,
            paymentMethod = PaymentMethod.UPI,
            receiptNumber = "RCP-2610-003",
            donorName = "Wudu Area Roof Fund",
            recordedBy = "Farhan Merchant"
        ),
        IncomeEntry(
            id = "INC-109",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-09",
            date = "2026-09-11",
            category = IncomeCategory.FRIDAY_DONATION,
            amountInr = 58100.0,
            paymentMethod = PaymentMethod.CASH,
            receiptNumber = "RCP-2609-001",
            donorName = "Jumu'ah Collections",
            recordedBy = "Farhan Merchant"
        ),
        IncomeEntry(
            id = "INC-110",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-09",
            date = "2026-09-20",
            category = IncomeCategory.ZAKAT,
            amountInr = 41500.0,
            paymentMethod = PaymentMethod.UPI,
            receiptNumber = "RCP-2609-002",
            donorName = "Community Zakat Pool",
            recordedBy = "Farhan Merchant"
        ),
        IncomeEntry(
            id = "INC-111",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-08",
            date = "2026-08-14",
            category = IncomeCategory.FRIDAY_DONATION,
            amountInr = 54800.0,
            paymentMethod = PaymentMethod.CASH,
            receiptNumber = "RCP-2608-001",
            donorName = "Jumu'ah Collections",
            recordedBy = "Farhan Merchant"
        ),
        IncomeEntry(
            id = "INC-112",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-08",
            date = "2026-08-22",
            category = IncomeCategory.GENERAL_DONATION,
            amountInr = 29500.0,
            paymentMethod = PaymentMethod.CHEQUE,
            receiptNumber = "RCP-2608-002",
            donorName = "Local Masjid Patron",
            recordedBy = "Farhan Merchant"
        ),
        IncomeEntry(
            id = "INC-203",
            masjidId = "MSJ-MH-PUN-002",
            monthKey = "2026-10",
            date = "2026-10-16",
            category = IncomeCategory.FRIDAY_DONATION,
            amountInr = 79500.0,
            paymentMethod = PaymentMethod.CASH,
            receiptNumber = "RCP-AF-012",
            donorName = "Camp Jumu'ah Collection",
            recordedBy = "Asif Tamboli"
        ),
        IncomeEntry(
            id = "INC-204",
            masjidId = "MSJ-MH-PUN-002",
            monthKey = "2026-09",
            date = "2026-09-18",
            category = IncomeCategory.MONTHLY_CONTRIBUTION,
            amountInr = 71000.0,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            receiptNumber = "RCP-AF-008",
            donorName = "Camp Branch Members",
            recordedBy = "Asif Tamboli"
        ),
        IncomeEntry(
            id = "INC-205",
            masjidId = "MSJ-MH-PUN-002",
            monthKey = "2026-08",
            date = "2026-08-15",
            category = IncomeCategory.SADAQAH,
            amountInr = 63400.0,
            paymentMethod = PaymentMethod.UPI,
            receiptNumber = "RCP-AF-003",
            donorName = "Community Sadaqah Drive",
            recordedBy = "Asif Tamboli"
        )
    )

    val initialExpenses: List<ExpenseEntry> = listOf(
        ExpenseEntry(
            id = "EXP-101",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            date = "2026-11-05",
            category = ExpenseCategory.IMAM_SALARY,
            itemName = "Imam Monthly Honorarium",
            description = "November 2026 salary disbursement",
            quantity = 1.0,
            unit = "Month",
            unitPriceInr = 24000.0,
            vendorName = "Imam Hafiz Rashid Ali",
            submittedBy = "Farhan Merchant",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Haji Abdul Karim (Chairman)",
            approvalTimestamp = "2026-11-05 18:15",
            approvalComment = "Approved per committee schedule",
            hasDigitalSignature = true
        ),
        ExpenseEntry(
            id = "EXP-102",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            date = "2026-11-05",
            category = ExpenseCategory.MUEZZIN_SALARY,
            itemName = "Muezzin Monthly Honorarium",
            description = "November 2026 salary disbursement",
            quantity = 1.0,
            unit = "Month",
            unitPriceInr = 16000.0,
            vendorName = "Muazzin Irfan",
            submittedBy = "Farhan Merchant",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Haji Abdul Karim (Chairman)",
            approvalTimestamp = "2026-11-05 18:18",
            approvalComment = "Verified and paid",
            hasDigitalSignature = true
        ),
        ExpenseEntry(
            id = "EXP-103",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            date = "2026-11-12",
            category = ExpenseCategory.ELECTRICITY,
            itemName = "MSEDCL Electricity Bill",
            description = "Consumer No. 1700482910 - Main Hall & Wudu",
            quantity = 1.0,
            unit = "Bill",
            unitPriceInr = 11420.0,
            vendorName = "MSEDCL Utility",
            submittedBy = "Farhan Merchant",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Haji Abdul Karim (Chairman)",
            approvalTimestamp = "2026-11-12 20:05",
            approvalComment = "Bill photo verified",
            hasDigitalSignature = true
        ),
        ExpenseEntry(
            id = "EXP-104",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            date = "2026-11-19",
            category = ExpenseCategory.FANS_LIGHTS,
            itemName = "20W LED Tube Lights & Ceiling Fan Capacitor",
            description = "Replacement for 1st floor prayer hall",
            quantity = 8.0,
            unit = "Units",
            unitPriceInr = 450.0,
            vendorName = "Al-Madina Electricals",
            submittedBy = "Farhan Merchant",
            approvalStatus = ExpenseApprovalStatus.PENDING_COMMITTEE,
            paymentStatus = PaymentStatus.PENDING_PAYMENT
        ),
        ExpenseEntry(
            id = "EXP-105",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            date = "2026-11-21",
            category = ExpenseCategory.CLEANING,
            itemName = "Wudu Area Disinfectant & Supplies",
            description = "Monthly sanitation stock",
            quantity = 5.0,
            unit = "Cans",
            unitPriceInr = 380.0,
            vendorName = "CleanCare Traders",
            submittedBy = "Farhan Merchant",
            approvalStatus = ExpenseApprovalStatus.PENDING_COMMITTEE,
            paymentStatus = PaymentStatus.PENDING_PAYMENT
        ),
        ExpenseEntry(
            id = "EXP-201",
            masjidId = "MSJ-MH-PUN-002",
            monthKey = "2026-11",
            date = "2026-11-08",
            category = ExpenseCategory.IMAM_SALARY,
            itemName = "Imam & Staff Salaries",
            description = "Combined monthly payroll",
            quantity = 1.0,
            unit = "Month",
            unitPriceInr = 48000.0,
            vendorName = "Masjid Staff Payroll",
            submittedBy = "Asif Tamboli",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Nadeem Patel (Chairman)",
            approvalTimestamp = "2026-11-09 11:00",
            hasDigitalSignature = true
        ),
        ExpenseEntry(
            id = "EXP-301",
            masjidId = "MSJ-DL-SOU-003",
            monthKey = "2026-11",
            date = "2026-11-11",
            category = ExpenseCategory.SOUND_SYSTEM,
            itemName = "Cordless Lapel Mic Set",
            description = "Replaced faulty Khutbah microphone",
            quantity = 1.0,
            unit = "Set",
            unitPriceInr = 7200.0,
            vendorName = "Delhi Audio Hub",
            submittedBy = "Shoaib Mirza",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Dr. Rizwan Khan",
            approvalTimestamp = "2026-11-11 19:40",
            hasDigitalSignature = true
        ),
        // Historical multi-month approved expenses for trend & category analytics
        ExpenseEntry(
            id = "EXP-106",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-10",
            date = "2026-10-05",
            category = ExpenseCategory.IMAM_SALARY,
            itemName = "Imam & Muezzin Payroll",
            description = "October 2026 staff honorarium",
            quantity = 1.0,
            unit = "Month",
            unitPriceInr = 40000.0,
            vendorName = "Masjid Staff Payroll",
            submittedBy = "Farhan Merchant",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Haji Abdul Karim",
            approvalTimestamp = "2026-10-06 10:00",
            hasDigitalSignature = true
        ),
        ExpenseEntry(
            id = "EXP-107",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-10",
            date = "2026-10-15",
            category = ExpenseCategory.REPAIRS,
            itemName = "Wudu Area Waterproofing & Tiles",
            description = "Sealed floor joints & replaced 6 broken tiles",
            quantity = 1.0,
            unit = "Job",
            unitPriceInr = 34500.0,
            vendorName = "Deccan Civil Works",
            submittedBy = "Farhan Merchant",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Haji Abdul Karim",
            approvalTimestamp = "2026-10-16 17:15",
            hasDigitalSignature = true
        ),
        ExpenseEntry(
            id = "EXP-108",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-10",
            date = "2026-10-20",
            category = ExpenseCategory.ELECTRICITY,
            itemName = "October Utility & Water Bill",
            description = "Combined electricity & municipal water",
            quantity = 1.0,
            unit = "Bill",
            unitPriceInr = 12800.0,
            vendorName = "MSEDCL & PMC",
            submittedBy = "Farhan Merchant",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Haji Abdul Karim",
            approvalTimestamp = "2026-10-21 12:30",
            hasDigitalSignature = true
        ),
        ExpenseEntry(
            id = "EXP-109",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-09",
            date = "2026-09-05",
            category = ExpenseCategory.IMAM_SALARY,
            itemName = "Imam & Muezzin Payroll",
            description = "September 2026 staff honorarium",
            quantity = 1.0,
            unit = "Month",
            unitPriceInr = 40000.0,
            vendorName = "Masjid Staff Payroll",
            submittedBy = "Farhan Merchant",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Haji Abdul Karim",
            approvalTimestamp = "2026-09-06 09:40",
            hasDigitalSignature = true
        ),
        ExpenseEntry(
            id = "EXP-110",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-09",
            date = "2026-09-14",
            category = ExpenseCategory.CARPET,
            itemName = "Main Saff Carpet Deep Cleaning",
            description = "Steam sanitization for 650-capacity hall",
            quantity = 1.0,
            unit = "Service",
            unitPriceInr = 18500.0,
            vendorName = "Royal Carpet Care",
            submittedBy = "Farhan Merchant",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Haji Abdul Karim",
            approvalTimestamp = "2026-09-15 16:00",
            hasDigitalSignature = true
        ),
        ExpenseEntry(
            id = "EXP-111",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-08",
            date = "2026-08-06",
            category = ExpenseCategory.IMAM_SALARY,
            itemName = "Imam & Muezzin Payroll",
            description = "August 2026 staff honorarium",
            quantity = 1.0,
            unit = "Month",
            unitPriceInr = 40000.0,
            vendorName = "Masjid Staff Payroll",
            submittedBy = "Farhan Merchant",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Haji Abdul Karim",
            approvalTimestamp = "2026-08-06 18:10",
            hasDigitalSignature = true
        ),
        ExpenseEntry(
            id = "EXP-112",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-08",
            date = "2026-08-19",
            category = ExpenseCategory.MAINTENANCE,
            itemName = "Solar Inverter Battery Service",
            description = "Distilled water & load test check",
            quantity = 1.0,
            unit = "Service",
            unitPriceInr = 14200.0,
            vendorName = "GreenPower Pune",
            submittedBy = "Farhan Merchant",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Haji Abdul Karim",
            approvalTimestamp = "2026-08-20 11:20",
            hasDigitalSignature = true
        ),
        ExpenseEntry(
            id = "EXP-202",
            masjidId = "MSJ-MH-PUN-002",
            monthKey = "2026-10",
            date = "2026-10-10",
            category = ExpenseCategory.IMAM_SALARY,
            itemName = "Imam & Staff Salaries",
            description = "October payroll",
            quantity = 1.0,
            unit = "Month",
            unitPriceInr = 48000.0,
            vendorName = "Masjid Staff Payroll",
            submittedBy = "Asif Tamboli",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Nadeem Patel",
            approvalTimestamp = "2026-10-10 15:00",
            hasDigitalSignature = true
        ),
        ExpenseEntry(
            id = "EXP-203",
            masjidId = "MSJ-MH-PUN-002",
            monthKey = "2026-09",
            date = "2026-09-12",
            category = ExpenseCategory.WATER,
            itemName = "Water Motor Pump Overhaul",
            description = "Rewound 2HP borewell pump",
            quantity = 1.0,
            unit = "Job",
            unitPriceInr = 21500.0,
            vendorName = "Camp Electricals",
            submittedBy = "Asif Tamboli",
            approvalStatus = ExpenseApprovalStatus.APPROVED,
            paymentStatus = PaymentStatus.PAID,
            approvedBy = "Nadeem Patel",
            approvalTimestamp = "2026-09-13 13:45",
            hasDigitalSignature = true
        )
    )

    val initialPhotoSubmissions: List<MonthlyPhotoSubmission> = listOf(
        MonthlyPhotoSubmission(
            id = "PHO-202611-001",
            masjidId = "MSJ-MH-PUN-001",
            monthKey = "2026-11",
            status = InspectionStatus.SUBMITTED,
            records = mapOf(
                PhotoSlot.FRONT to PhotoRecord(
                    slot = PhotoSlot.FRONT,
                    sampleDrawableRes = R.drawable.img_sample_front,
                    previousMonthDrawableRes = R.drawable.img_sample_front,
                    capturedAt = "2026-11-04 09:42",
                    uploadedBy = "Imam Hafiz Rashid Ali",
                    gpsCoordinates = "18.4689, 73.8902 (Demo GPS)",
                    note = "Main gate & courtyard freshly cleaned"
                ),
                PhotoSlot.BACK to PhotoRecord(
                    slot = PhotoSlot.BACK,
                    sampleDrawableRes = R.drawable.img_hero_banner,
                    previousMonthDrawableRes = R.drawable.img_hero_banner,
                    capturedAt = "2026-11-04 09:45",
                    uploadedBy = "Imam Hafiz Rashid Ali",
                    gpsCoordinates = "18.4688, 73.8901 (Demo GPS)",
                    note = "Rear boundary wall intact"
                ),
                PhotoSlot.LEFT to PhotoRecord(
                    slot = PhotoSlot.LEFT,
                    sampleDrawableRes = R.drawable.img_sample_front,
                    previousMonthDrawableRes = R.drawable.img_sample_front,
                    capturedAt = "2026-11-04 09:48",
                    uploadedBy = "Imam Hafiz Rashid Ali",
                    gpsCoordinates = "18.4689, 73.8900 (Demo GPS)",
                    note = "Left drainage channel cleared"
                ),
                PhotoSlot.PRAYER_HALL to PhotoRecord(
                    slot = PhotoSlot.PRAYER_HALL,
                    sampleDrawableRes = R.drawable.img_sample_hall,
                    previousMonthDrawableRes = R.drawable.img_sample_hall,
                    capturedAt = "2026-11-04 09:53",
                    uploadedBy = "Imam Hafiz Rashid Ali",
                    gpsCoordinates = "18.4689, 73.8902 (Demo GPS)",
                    note = "Prayer hall carpets vacuumed"
                )
            ),
            inspectorComment = "Right side exterior photo still needed before final monthly approval."
        ),
        MonthlyPhotoSubmission(
            id = "PHO-202611-002",
            masjidId = "MSJ-MH-PUN-002",
            monthKey = "2026-11",
            status = InspectionStatus.APPROVED,
            records = mapOf(
                PhotoSlot.FRONT to PhotoRecord(
                    slot = PhotoSlot.FRONT,
                    sampleDrawableRes = R.drawable.img_sample_front,
                    previousMonthDrawableRes = R.drawable.img_sample_front,
                    capturedAt = "2026-11-02 10:12",
                    uploadedBy = "Maulana Yusuf Azmi",
                    gpsCoordinates = "18.5142, 73.8794 (Demo GPS)"
                ),
                PhotoSlot.BACK to PhotoRecord(
                    slot = PhotoSlot.BACK,
                    sampleDrawableRes = R.drawable.img_hero_banner,
                    previousMonthDrawableRes = R.drawable.img_hero_banner,
                    capturedAt = "2026-11-02 10:15",
                    uploadedBy = "Maulana Yusuf Azmi",
                    gpsCoordinates = "18.5141, 73.8794 (Demo GPS)"
                ),
                PhotoSlot.LEFT to PhotoRecord(
                    slot = PhotoSlot.LEFT,
                    sampleDrawableRes = R.drawable.img_sample_front,
                    previousMonthDrawableRes = R.drawable.img_sample_front,
                    capturedAt = "2026-11-02 10:18",
                    uploadedBy = "Maulana Yusuf Azmi",
                    gpsCoordinates = "18.5142, 73.8793 (Demo GPS)"
                ),
                PhotoSlot.RIGHT to PhotoRecord(
                    slot = PhotoSlot.RIGHT,
                    sampleDrawableRes = R.drawable.img_sample_hall,
                    previousMonthDrawableRes = R.drawable.img_sample_hall,
                    capturedAt = "2026-11-02 10:21",
                    uploadedBy = "Maulana Yusuf Azmi",
                    gpsCoordinates = "18.5142, 73.8795 (Demo GPS)"
                )
            ),
            inspectorComment = "All 4 mandatory exterior photos verified."
        )
    )

    val initialAuditLogs: List<ActivityLogEntry> = listOf(
        ActivityLogEntry(
            id = "LOG-01",
            timestamp = "2026-11-21 14:20",
            actorName = "Farhan Merchant",
            actorRole = "Treasurer",
            action = "SUBMITTED_EXPENSE",
            targetId = "EXP-105",
            details = "Submitted Wudu Disinfectant bill (₹1,900) for committee approval."
        ),
        ActivityLogEntry(
            id = "LOG-02",
            timestamp = "2026-11-12 20:05",
            actorName = "Haji Abdul Karim",
            actorRole = "Committee Chairman",
            action = "APPROVED_EXPENSE",
            targetId = "EXP-103",
            details = "Signed and approved MSEDCL Electricity Bill (₹11,420)."
        ),
        ActivityLogEntry(
            id = "LOG-03",
            timestamp = "2026-11-04 09:53",
            actorName = "Imam Hafiz Rashid Ali",
            actorRole = "Local Imam",
            action = "UPLOADED_PHOTOS",
            targetId = "MSJ-MH-PUN-001",
            details = "Uploaded 3/4 mandatory side photos + Prayer Hall for Nov 2026."
        ),
        ActivityLogEntry(
            id = "LOG-04",
            timestamp = "2026-11-03 11:30",
            actorName = "Haji Maqbool Hasan",
            actorRole = "Applicant",
            action = "SUBMITTED_REGISTRATION",
            targetId = "MSJ-UP-LKO-005",
            details = "New masjid registration submitted for Masjid-e-Rehman Gomti (Lucknow)."
        )
    )

    val initialCirculars: List<HqCircular> = listOf(
        HqCircular(
            id = "CIR-2026-11A",
            title = "November Monthly Accounts & 4-Side Photo Deadline",
            message = "All active branches must submit 4 mandatory exterior photos and verified expense bills before the 5th of next month.",
            date = "2026-11-15",
            priority = "High"
        ),
        HqCircular(
            id = "CIR-2026-11B",
            title = "Pre-Winter Electrical & Water Motor Safety Check",
            message = "Inspectors are requested to inspect main distribution boards and submit maintenance priority estimates.",
            date = "2026-11-10",
            priority = "Normal"
        )
    )

    val initialThresholdRules: List<ExpenseThresholdRule> = listOf(
        ExpenseThresholdRule(
            id = "THR-HQ-DEFAULT",
            masjidId = null,
            monthlyLimitInr = 150000.0,
            warningRatio = 0.80,
            includePendingBills = true,
            isEnabled = true,
            updatedBy = "Maulana Tariq Qureshi",
            updatedAt = "2026-11-01 09:00"
        ),
        ExpenseThresholdRule(
            id = "THR-MSJ-MH-PUN-001",
            masjidId = "MSJ-MH-PUN-001",
            monthlyLimitInr = 55000.0,
            warningRatio = 0.80,
            includePendingBills = true,
            isEnabled = true,
            updatedBy = "Haji Abdul Karim",
            updatedAt = "2026-11-02 11:30"
        ),
        ExpenseThresholdRule(
            id = "THR-MSJ-MH-PUN-002",
            masjidId = "MSJ-MH-PUN-002",
            monthlyLimitInr = 50000.0,
            warningRatio = 0.85,
            includePendingBills = true,
            isEnabled = true,
            updatedBy = "Maulana Tariq Qureshi",
            updatedAt = "2026-11-02 12:00"
        )
    )

    val initialPaymentObligations: List<CriticalPaymentObligation> = listOf(
        CriticalPaymentObligation(
            id = "DUE-101",
            masjidId = "MSJ-MH-PUN-001",
            title = "MSEDCL Main Hall & Wudu Electricity Bill",
            category = ExpenseCategory.ELECTRICITY,
            vendorOrPayee = "MSEDCL Utility Board",
            amountInr = 12450.0,
            dueDate = "2026-11-30",
            reminderDaysBefore = 4,
            isCritical = true,
            isPaid = false,
            notes = "Consumer #1700482910 — disconnection notice if delayed past due date."
        ),
        CriticalPaymentObligation(
            id = "DUE-102",
            masjidId = "MSJ-MH-PUN-001",
            title = "December Imam & Muezzin Honorarium",
            category = ExpenseCategory.IMAM_SALARY,
            vendorOrPayee = "Imam Rashid Ali & Muazzin Irfan",
            amountInr = 40000.0,
            dueDate = "2026-12-01",
            reminderDaysBefore = 5,
            isCritical = true,
            isPaid = false,
            notes = "Scheduled 1st-of-month payroll disbursement."
        ),
        CriticalPaymentObligation(
            id = "DUE-201",
            masjidId = "MSJ-MH-PUN-002",
            title = "Roof Waterproofing Vendor Milestone #2",
            category = ExpenseCategory.REPAIRS,
            vendorOrPayee = "Deccan Civil Works",
            amountInr = 28500.0,
            dueDate = "2026-11-26",
            reminderDaysBefore = 3,
            isCritical = true,
            isPaid = false,
            notes = "Awaiting chairman release after inspection clearance."
        ),
        CriticalPaymentObligation(
            id = "DUE-301",
            masjidId = "MSJ-DL-SOU-003",
            title = "Annual Sound & Solar Inverter AMC",
            category = ExpenseCategory.MAINTENANCE,
            vendorOrPayee = "Delhi Power & Audio Systems",
            amountInr = 9500.0,
            dueDate = "2026-12-10",
            reminderDaysBefore = 5,
            isCritical = false,
            isPaid = false,
            notes = "Annual preventive service contract."
        )
    )

    val allPlatformModules: List<PlatformModuleInfo> = listOf(
        PlatformModuleInfo(1, "Home & Dashboards", "HQ & Masjid Branch overview", "Phase 1", true, AppRoute.HOME),
        PlatformModuleInfo(2, "My Masjid & Registration", "Profiles, specs & HQ approval", "Phase 1", true, AppRoute.MY_MASJID),
        PlatformModuleInfo(3, "Masjid Locator (Google Maps)", "Interactive pins, city & branch type filters", "Phase 1", true, AppRoute.LOCATOR),
        PlatformModuleInfo(3, "Accounts & Approvals", "Income, expenses & digital signatures", "Phase 1", true, AppRoute.ACCOUNTS),
        PlatformModuleInfo(4, "Financial Summary & Charts", "Visual monthly cashflow & category analytics", "Phase 1", true, AppRoute.FINANCE_DASHBOARD),
        PlatformModuleInfo(5, "Alerts, Thresholds & Due Dates", "Expense limit breaches & payment reminders", "Phase 1", true, AppRoute.NOTIFICATIONS),
        PlatformModuleInfo(6, "Monthly Photo Inspection", "4-side capture & previous comparison", "Phase 1", true, AppRoute.PHOTOS),
        PlatformModuleInfo(7, "Excel (.xlsx) & PDF Reports", "Cashbook exports & sharing", "Phase 1", true, AppRoute.REPORTS),
        PlatformModuleInfo(8, "Governance & Audit Logs", "Multilingual RTL, roles & trail", "Phase 1", true, AppRoute.SETTINGS),
        PlatformModuleInfo(9, "Maintenance & Procurement", "Repairs & purchase drafts", "Phase 3", false),
        PlatformModuleInfo(10, "New Construction Funds", "Site inspection & budget tracking", "Phase 3", false),
        PlatformModuleInfo(11, "Equipment & Asset Register", "Inventory, warranty & condition", "Phase 3", false),
        PlatformModuleInfo(12, "Nikah & Talaq Cases", "15-day workflow & restricted Mufti board", "Phase 4", false,
            restrictedToRoles = setOf(UserRole.HQ_ADMIN, UserRole.LOCAL_IMAM, UserRole.MUFTI, UserRole.COMMITTEE_CHAIRMAN, UserRole.AUDITOR)),
        PlatformModuleInfo(13, "Death & Qabristan Records", "Burial assistance & map", "Phase 4", false),
        PlatformModuleInfo(14, "Ramadan, Eidgah & Blood Help", "Seasonal schedules & community directory", "Phase 5", false),
        PlatformModuleInfo(15, "Gmail & Google Drive Sync", "Automated OAuth monthly dispatches", "Phase 6", false)
    )

    fun formatInr(amount: Double): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        formatter.maximumFractionDigits = 0
        return formatter.format(amount)
    }

    fun currentTimestamp(): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
    }

    fun currentDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
