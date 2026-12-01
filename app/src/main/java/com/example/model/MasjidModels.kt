package com.example.model

import androidx.annotation.DrawableRes

enum class UserRole(
    val title: String,
    val hierarchyLevel: String,
    val canViewAllBranches: Boolean,
    val canApproveRegistrations: Boolean,
    val canSubmitAccounts: Boolean,
    val canApproveAccounts: Boolean,
    val canInspectPhotos: Boolean,
    val canReviewReligiousCases: Boolean,
    val isReadOnly: Boolean
) {
    HQ_ADMIN(
        title = "Super Admin / HQ Administrator",
        hierarchyLevel = "Central HQ",
        canViewAllBranches = true,
        canApproveRegistrations = true,
        canSubmitAccounts = true,
        canApproveAccounts = true,
        canInspectPhotos = true,
        canReviewReligiousCases = false,
        isReadOnly = false
    ),
    REGIONAL_ADMIN(
        title = "Regional Administrator",
        hierarchyLevel = "Regional Office",
        canViewAllBranches = true,
        canApproveRegistrations = true,
        canSubmitAccounts = false,
        canApproveAccounts = true,
        canInspectPhotos = true,
        canReviewReligiousCases = false,
        isReadOnly = false
    ),
    DISTRICT_ADMIN(
        title = "District Administrator",
        hierarchyLevel = "District Office",
        canViewAllBranches = true,
        canApproveRegistrations = false,
        canSubmitAccounts = false,
        canApproveAccounts = true,
        canInspectPhotos = true,
        canReviewReligiousCases = false,
        isReadOnly = false
    ),
    MASJID_INSPECTOR(
        title = "Masjid Inspector",
        hierarchyLevel = "District Inspection",
        canViewAllBranches = true,
        canApproveRegistrations = false,
        canSubmitAccounts = false,
        canApproveAccounts = false,
        canInspectPhotos = true,
        canReviewReligiousCases = false,
        isReadOnly = false
    ),
    LOCAL_IMAM(
        title = "Local Imam",
        hierarchyLevel = "Masjid Branch",
        canViewAllBranches = false,
        canApproveRegistrations = false,
        canSubmitAccounts = true,
        canApproveAccounts = false,
        canInspectPhotos = false,
        canReviewReligiousCases = true,
        isReadOnly = false
    ),
    COMMITTEE_CHAIRMAN(
        title = "Masjid Committee Chairman",
        hierarchyLevel = "Masjid Branch",
        canViewAllBranches = false,
        canApproveRegistrations = false,
        canSubmitAccounts = true,
        canApproveAccounts = true,
        canInspectPhotos = false,
        canReviewReligiousCases = false,
        isReadOnly = false
    ),
    TREASURER(
        title = "Treasurer / Accountant",
        hierarchyLevel = "Masjid Branch",
        canViewAllBranches = false,
        canApproveRegistrations = false,
        canSubmitAccounts = true,
        canApproveAccounts = false,
        canInspectPhotos = false,
        canReviewReligiousCases = false,
        isReadOnly = false
    ),
    COMMITTEE_MEMBER(
        title = "Committee Member",
        hierarchyLevel = "Masjid Branch",
        canViewAllBranches = false,
        canApproveRegistrations = false,
        canSubmitAccounts = false,
        canApproveAccounts = true,
        canInspectPhotos = false,
        canReviewReligiousCases = false,
        isReadOnly = false
    ),
    MUFTI(
        title = "Mufti / Religious Reviewer",
        hierarchyLevel = "Religious Board",
        canViewAllBranches = true,
        canApproveRegistrations = false,
        canSubmitAccounts = false,
        canApproveAccounts = false,
        canInspectPhotos = false,
        canReviewReligiousCases = true,
        isReadOnly = false
    ),
    AUDITOR(
        title = "Read-only Auditor",
        hierarchyLevel = "Audit Wing",
        canViewAllBranches = true,
        canApproveRegistrations = false,
        canSubmitAccounts = false,
        canApproveAccounts = false,
        canInspectPhotos = false,
        canReviewReligiousCases = false,
        isReadOnly = true
    )
}

data class DemoUser(
    val id: String,
    val name: String,
    val email: String,
    val role: UserRole,
    val assignedMasjidId: String?,
    val district: String
)

enum class RegistrationStatus(val label: String) {
    PENDING_HQ("Pending HQ Review"),
    APPROVED("Approved & Active"),
    NEEDS_CORRECTION("Clarification Requested")
}

enum class MasjidBranchType(val label: String, val shortLabel: String) {
    CENTRAL_JAMA("Central Jama Masjid", "Central Jama"),
    NEIGHBORHOOD("Neighborhood Masjid", "Neighborhood"),
    EIDGAH_COMPLEX("Eidgah & Madrasa Complex", "Eidgah Complex"),
    MUSALLA("Community Musalla", "Musalla"),
    HIGHWAY_TRAVELERS("Highway / Travelers Masjid", "Travelers")
}

fun masjidBranchTypeFromName(raw: String?): MasjidBranchType {
    val normalized = raw?.trim()?.uppercase() ?: return MasjidBranchType.NEIGHBORHOOD
    return MasjidBranchType.entries.firstOrNull { it.name == normalized } ?: MasjidBranchType.NEIGHBORHOOD
}

data class MasjidBranch(
    val masjidId: String,
    val name: String,
    val address: String,
    val state: String,
    val district: String,
    val city: String,
    val pinCode: String,
    val latitude: Double,
    val longitude: Double,
    val establishmentYear: Int,
    val imamName: String,
    val imamPhone: String,
    val chairmanName: String,
    val treasurerName: String,
    val committeeMemberCount: Int,
    val landAreaSqFt: Int,
    val prayerHallCapacity: Int,
    val floors: Int,
    val hasWudu: Boolean,
    val hasToilets: Boolean,
    val hasElectricity: Boolean,
    val hasWater: Boolean,
    val condition: String,
    val registrationDocRef: String,
    val status: RegistrationStatus,
    val openingBalanceInr: Double,
    @DrawableRes val heroDrawableRes: Int? = null,
    val country: String = "India",
    val branchType: MasjidBranchType = MasjidBranchType.NEIGHBORHOOD
)

enum class PhotoSlot(val label: String, val isMandatory: Boolean) {
    FRONT("Front Side", true),
    BACK("Back Side", true),
    LEFT("Left Side", true),
    RIGHT("Right Side", true),
    PRAYER_HALL("Prayer Hall", false),
    ROOF("Roof", false),
    WUDU_AREA("Wudu Area", false),
    TOILETS("Toilets", false),
    WATER_TANK("Water Tank", false),
    ELECTRICAL("Electrical Panel", false),
    CONSTRUCTION("Construction / Repair", false)
}

enum class InspectionStatus(val label: String) {
    PENDING("Pending"),
    SUBMITTED("Submitted"),
    APPROVED("Approved"),
    REJECTED("Rejected / Re-upload")
}

data class PhotoRecord(
    val slot: PhotoSlot,
    val localUriString: String? = null,
    @DrawableRes val sampleDrawableRes: Int? = null,
    @DrawableRes val previousMonthDrawableRes: Int? = null,
    val capturedAt: String,
    val uploadedBy: String,
    val gpsCoordinates: String,
    val note: String = "",
    val storageDownloadUrl: String? = null,
    val storagePath: String? = null
)

data class MonthlyPhotoSubmission(
    val id: String,
    val masjidId: String,
    val monthKey: String,
    val status: InspectionStatus,
    val records: Map<PhotoSlot, PhotoRecord>,
    val inspectorComment: String = ""
)

enum class IncomeCategory(val label: String) {
    FRIDAY_DONATION("Friday (Jumu'ah) Donations"),
    GENERAL_DONATION("General Donations"),
    MONTHLY_CONTRIBUTION("Monthly Contributions"),
    ZAKAT("Zakat"),
    SADAQAH("Sadaqah"),
    RAMADAN("Ramadan Donations"),
    EID("Eid Donations"),
    CONSTRUCTION("Construction Donations"),
    ANONYMOUS("Anonymous Donations"),
    OTHER("Other Income")
}

enum class PaymentMethod(val label: String) {
    CASH("Cash Box"),
    UPI("UPI / QR"),
    BANK_TRANSFER("Bank Transfer / NEFT"),
    CHEQUE("Cheque")
}

data class IncomeEntry(
    val id: String,
    val masjidId: String,
    val monthKey: String,
    val date: String,
    val category: IncomeCategory,
    val amountInr: Double,
    val paymentMethod: PaymentMethod,
    val receiptNumber: String,
    val donorName: String,
    val receiptPhotoUri: String? = null,
    val recordedBy: String
)

enum class ExpenseCategory(val label: String) {
    IMAM_SALARY("Imam Salary"),
    MUEZZIN_SALARY("Muezzin Salary"),
    STAFF_SALARY("Staff Salary"),
    ELECTRICITY("Electricity"),
    WATER("Water"),
    CLEANING("Cleaning"),
    MAINTENANCE("Maintenance"),
    REPAIRS("Repairs"),
    CONSTRUCTION("Construction"),
    SOUND_SYSTEM("Sound System"),
    CARPET("Carpet"),
    FANS_LIGHTS("Fans & Lights"),
    OFFICE("Office Expenses"),
    RELIGIOUS_EVENTS("Religious Events"),
    EMERGENCY("Emergency Expenses"),
    OTHER("Other Expenses")
}

enum class ExpenseApprovalStatus(val label: String) {
    PENDING_COMMITTEE("Pending Committee"),
    APPROVED("Approved"),
    REJECTED("Rejected")
}

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PENDING_PAYMENT("Payment Pending")
}

data class SignaturePoint(val x: Float, val y: Float)

data class ExpenseEntry(
    val id: String,
    val masjidId: String,
    val monthKey: String,
    val date: String,
    val category: ExpenseCategory,
    val itemName: String,
    val description: String,
    val quantity: Double,
    val unit: String,
    val unitPriceInr: Double,
    val vendorName: String,
    val billPhotoUri: String? = null,
    val submittedBy: String,
    val approvalStatus: ExpenseApprovalStatus,
    val paymentStatus: PaymentStatus,
    val approvedBy: String? = null,
    val approvalTimestamp: String? = null,
    val approvalComment: String? = null,
    val hasDigitalSignature: Boolean = false
) {
    val totalAmountInr: Double get() = quantity * unitPriceInr
}

data class ActivityLogEntry(
    val id: String,
    val timestamp: String,
    val actorName: String,
    val actorRole: String,
    val action: String,
    val targetId: String,
    val details: String
)

data class HqCircular(
    val id: String,
    val title: String,
    val message: String,
    val date: String,
    val priority: String
)

data class ExportedReportResult(
    val fileName: String,
    val mimeType: String,
    val uriString: String,
    val formatLabel: String,
    val createdAt: String,
    val fileSizeBytes: Long = 0L,
    val localFilePath: String = ""
)

data class ExportedReportLog(
    val id: String,
    val fileName: String,
    val formatLabel: String,
    val mimeType: String,
    val masjidId: String,
    val scopeTitle: String,
    val monthKey: String,
    val isConsolidated: Boolean,
    val exportedByName: String,
    val exportedByRole: String,
    val exportedAt: String,
    val fileSizeBytes: Long,
    val uriString: String,
    val localFilePath: String = ""
)

object NavGraphRoutes {
    const val LOGIN = "login"
    const val REGISTRATION = "registration"
    const val MAIN_DASHBOARD = "main_dashboard"
}

enum class AppRoute(val route: String) {
    HOME("home"),
    MY_MASJID("my_masjid"),
    LOCATOR("locator"),
    ACCOUNTS("accounts"),
    FINANCE_DASHBOARD("finance_dashboard"),
    PHOTOS("photos"),
    NOTIFICATIONS("notifications"),
    REPORTS("reports"),
    SETTINGS("settings")
}

enum class AlertCategory(val label: String) {
    EXPENSE_THRESHOLD("Expense Threshold"),
    PAYMENT_DUE("Critical Payment Due"),
    APPROVAL_REQUIRED("Committee Approval"),
    INSPECTION_OVERDUE("Photo Inspection"),
    GOVERNANCE_NOTICE("HQ & Admin Notice")
}

enum class AlertSeverity(val label: String, val priorityOrder: Int) {
    CRITICAL("Critical", 0),
    WARNING("Warning", 1),
    INFO("Advisory", 2)
}

data class ExpenseThresholdRule(
    val id: String,
    val masjidId: String? = null,
    val monthlyLimitInr: Double,
    val warningRatio: Double = 0.80,
    val includePendingBills: Boolean = true,
    val isEnabled: Boolean = true,
    val updatedBy: String = "Central HQ",
    val updatedAt: String = "2026-11-01 09:00"
)

enum class PaymentObligationStatus(val label: String) {
    OVERDUE("Overdue"),
    DUE_SOON("Due Soon"),
    UPCOMING("Upcoming"),
    PAID("Paid")
}

data class CriticalPaymentObligation(
    val id: String,
    val masjidId: String,
    val title: String,
    val category: ExpenseCategory,
    val vendorOrPayee: String,
    val amountInr: Double,
    val dueDate: String,
    val reminderDaysBefore: Int = 3,
    val isCritical: Boolean = true,
    val isPaid: Boolean = false,
    val notes: String = ""
)

data class AdminNotificationAlert(
    val id: String,
    val ruleKey: String,
    val masjidId: String?,
    val title: String,
    val message: String,
    val category: AlertCategory,
    val severity: AlertSeverity,
    val timestamp: String,
    val targetRoute: AppRoute,
    val isRead: Boolean = false,
    val isDismissed: Boolean = false,
    val actionLabel: String = "Review"
)

data class PlatformModuleInfo(
    val number: Int,
    val title: String,
    val subtitle: String,
    val phaseLabel: String,
    val isPhase1Active: Boolean,
    val targetRoute: AppRoute? = null,
    val restrictedToRoles: Set<UserRole>? = null
)
