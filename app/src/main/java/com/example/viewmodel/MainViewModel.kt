package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ExpenseThresholdRuleDoc
import com.example.data.ExportHistoryDoc
import com.example.data.FirestoreUserRepository
import com.example.data.MasjidRegistrationDoc
import com.example.data.NotificationAlertEngine
import com.example.data.PaymentObligationDoc
import com.example.data.PhotoInspectionDoc
import com.example.data.PhotoStorageUploader
import com.example.data.SampleDataRepository
import com.example.data.WorldwideLocationsRepository
import com.example.localization.AppLanguage
import com.example.localization.LanguagePreferencesStore
import com.example.model.*
import com.example.notifications.MasjidNotificationHelper
import com.example.reports.AndroidFinancialExportService
import com.example.reports.ExportFormat
import com.example.reports.ExportHistoryStore
import com.example.reports.FinancialExportRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

data class MasjidAppUiState(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val isDarkTheme: Boolean = false,
    val currentUser: DemoUser? = null,
    val firebaseUid: String? = null,
    val isGoogleAuthenticated: Boolean = false,
    val cloudRegistrations: List<MasjidRegistrationDoc> = emptyList(),
    val currentRoute: AppRoute = AppRoute.HOME,
    val routeHistory: List<AppRoute> = emptyList(),
    val selectedMonth: String = "2026-11",
    val selectedBranchId: String = "MSJ-MH-PUN-001",
    val hqStateFilter: String = "All",
    val hqStatusFilter: RegistrationStatus? = null,
    val masjids: List<MasjidBranch> = SampleDataRepository.initialMasjids,
    val incomes: List<IncomeEntry> = SampleDataRepository.initialIncomes,
    val expenses: List<ExpenseEntry> = SampleDataRepository.initialExpenses,
    val photoSubmissions: List<MonthlyPhotoSubmission> = SampleDataRepository.initialPhotoSubmissions,
    val auditLogs: List<ActivityLogEntry> = SampleDataRepository.initialAuditLogs,
    val circulars: List<HqCircular> = SampleDataRepository.initialCirculars,
    val thresholdRules: List<ExpenseThresholdRule> = SampleDataRepository.initialThresholdRules,
    val paymentObligations: List<CriticalPaymentObligation> = SampleDataRepository.initialPaymentObligations,
    val customAlerts: List<AdminNotificationAlert> = emptyList(),
    val alerts: List<AdminNotificationAlert> = emptyList(),
    val osNotificationsEnabled: Boolean = true,
    val lastExportedReport: ExportedReportResult? = null,
    val exportHistory: List<ExportedReportLog> = emptyList(),
    val isExportingReport: Boolean = false,
    val isUploadingPhoto: Boolean = false,
    val uploadingSlotLabel: String? = null,
    val snackbarMessage: String? = null
) {
    val unreadAlertCount: Int
        get() = alerts.count { !it.isDismissed && !it.isRead }

    val criticalAlertCount: Int
        get() = alerts.count { !it.isDismissed && it.severity == AlertSeverity.CRITICAL }
}

class MainViewModel(
    private val firestoreRepo: FirestoreUserRepository? = null,
    private val languageStore: LanguagePreferencesStore? = null,
    private val exportHistoryStore: ExportHistoryStore? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasjidAppUiState())
    val uiState: StateFlow<MasjidAppUiState> = _uiState.asStateFlow()

    private var registrationsObserverJob: Job? = null
    private var photosObserverJob: Job? = null
    private var thresholdsObserverJob: Job? = null
    private var obligationsObserverJob: Job? = null
    private var exportHistoryObserverJob: Job? = null
    private var languageManuallyChanged = false

    init {
        refreshAlerts()
        if (languageStore != null) {
            viewModelScope.launch {
                val saved = languageStore.loadLanguage()
                if (!languageManuallyChanged && saved != _uiState.value.language) {
                    _uiState.update { it.copy(language = saved) }
                }
            }
        }
        if (exportHistoryStore != null) {
            viewModelScope.launch {
                val savedHistory = exportHistoryStore.loadHistory()
                if (savedHistory.isNotEmpty()) {
                    _uiState.update { state ->
                        val merged = (state.exportHistory + savedHistory)
                            .distinctBy { it.id }
                            .sortedByDescending { it.exportedAt }
                        state.copy(exportHistory = merged)
                    }
                }
            }
        }
    }

    private fun withRecomputedAlerts(
        state: MasjidAppUiState,
        referenceDate: String = SampleDataRepository.currentDate()
    ): MasjidAppUiState {
        val evaluated = NotificationAlertEngine.evaluateAlerts(
            currentUser = state.currentUser,
            masjids = state.masjids,
            expenses = state.expenses,
            photoSubmissions = state.photoSubmissions,
            circulars = state.circulars,
            thresholdRules = state.thresholdRules,
            paymentObligations = state.paymentObligations,
            customAlerts = state.customAlerts,
            existingAlerts = state.alerts,
            selectedMonth = state.selectedMonth,
            referenceDate = referenceDate
        )
        return state.copy(alerts = evaluated)
    }

    private fun updateAndRecomputeAlerts(
        referenceDate: String = SampleDataRepository.currentDate(),
        transform: (MasjidAppUiState) -> MasjidAppUiState
    ) {
        _uiState.update { current ->
            withRecomputedAlerts(transform(current), referenceDate)
        }
    }

    fun refreshAlerts(referenceDate: String = SampleDataRepository.currentDate()) {
        updateAndRecomputeAlerts(referenceDate) { it }
    }

    fun setLanguage(language: AppLanguage) {
        languageManuallyChanged = true
        val confirmation = when (language) {
            AppLanguage.ARABIC -> "تم التبديل إلى العربية (RTL)"
            AppLanguage.ENGLISH -> "Switched to English (LTR)"
            AppLanguage.URDU -> "اردو (RTL) منتخب کی گئی"
            AppLanguage.HINDI -> "हिन्दी (LTR) चयनित"
            AppLanguage.CHINESE -> "已切换至中文 (LTR)"
            AppLanguage.RUSSIAN -> "Переключено на русский (LTR)"
        }
        _uiState.update { it.copy(language = language, snackbarMessage = confirmation) }
        if (languageStore != null) {
            viewModelScope.launch {
                languageStore.saveLanguage(language)
            }
        }
        val uid = _uiState.value.firebaseUid
        val repo = firestoreRepo
        if (!uid.isNullOrBlank() && repo != null) {
            viewModelScope.launch {
                repo.updatePreferredLanguage(uid, language.code)
            }
        }
    }

    fun toggleEnglishArabic() {
        setLanguage(_uiState.value.language.toggledEnglishArabic())
    }

    fun toggleDarkTheme(enabled: Boolean) {
        _uiState.update { it.copy(isDarkTheme = enabled) }
    }

    fun loginAsDemoUser(user: DemoUser) {
        cancelCloudListenersBeforeSignOut()
        val defaultBranch = user.assignedMasjidId ?: _uiState.value.masjids.firstOrNull()?.masjidId ?: "MSJ-MH-PUN-001"
        updateAndRecomputeAlerts { state ->
            state.copy(
                currentUser = user,
                firebaseUid = null,
                isGoogleAuthenticated = false,
                cloudRegistrations = emptyList(),
                selectedBranchId = defaultBranch,
                currentRoute = AppRoute.HOME,
                routeHistory = emptyList(),
                alerts = emptyList(),
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = SampleDataRepository.currentTimestamp(),
                        actorName = user.name,
                        actorRole = user.role.title,
                        action = "DEMO_SESSION_START",
                        targetId = user.assignedMasjidId ?: "HQ",
                        details = "Signed into Phase 1 prototype as ${user.role.title}."
                    )
                ) + state.auditLogs,
                snackbarMessage = "Signed in as ${user.name} (${user.role.title})"
            )
        }
    }

    fun onGoogleUserAuthenticated(
        uid: String,
        displayName: String?,
        email: String?
    ) {
        if (uid.isBlank()) return
        val currentState = _uiState.value
        if (currentState.firebaseUid == uid && currentState.currentUser != null) return

        val normalizedEmail = email?.trim()?.lowercase().orEmpty()
        val matchedDemo = SampleDataRepository.demoUsers.firstOrNull {
            it.email.lowercase() == normalizedEmail
        }

        val resolvedUser = DemoUser(
            id = uid,
            name = displayName?.takeIf { it.isNotBlank() }
                ?: matchedDemo?.name
                ?: email?.substringBefore('@')?.takeIf { it.isNotBlank() }
                ?: "Google Member",
            email = email?.takeIf { it.isNotBlank() } ?: "gmail-user@gmail.com",
            role = matchedDemo?.role ?: UserRole.HQ_ADMIN,
            assignedMasjidId = matchedDemo?.assignedMasjidId,
            district = matchedDemo?.district ?: "Central HQ"
        )

        val defaultBranch = resolvedUser.assignedMasjidId
            ?: currentState.masjids.firstOrNull()?.masjidId
            ?: "MSJ-MH-PUN-001"

        updateAndRecomputeAlerts { state ->
            state.copy(
                currentUser = resolvedUser,
                firebaseUid = uid,
                isGoogleAuthenticated = true,
                selectedBranchId = defaultBranch,
                currentRoute = AppRoute.HOME,
                routeHistory = emptyList(),
                alerts = emptyList(),
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = SampleDataRepository.currentTimestamp(),
                        actorName = resolvedUser.name,
                        actorRole = resolvedUser.role.title,
                        action = "GOOGLE_SIGN_IN",
                        targetId = uid.take(8),
                        details = "Authenticated via Google / Gmail (${resolvedUser.email})."
                    )
                ) + state.auditLogs,
                snackbarMessage = "Signed in with Google (${resolvedUser.email})"
            )
        }

        val repo = firestoreRepo ?: return
        viewModelScope.launch {
            repo.syncUserProfileOnSignIn(
                userId = uid,
                displayName = resolvedUser.name,
                email = resolvedUser.email,
                preferredLanguage = _uiState.value.language.code,
                district = resolvedUser.district
            )
        }

        registrationsObserverJob?.cancel()
        registrationsObserverJob = viewModelScope.launch {
            repo.observeUserRegistrations(uid)
                .catch { error ->
                    if (error is CancellationException && error.cause == null) throw error
                    _uiState.update {
                        it.copy(snackbarMessage = "Cloud sync notice: ${error.localizedMessage ?: "Unable to sync registrations"}")
                    }
                }
                .collect { docs ->
                    _uiState.update { it.copy(cloudRegistrations = docs) }
                }
        }

        photosObserverJob?.cancel()
        photosObserverJob = viewModelScope.launch {
            repo.observePhotoInspections(uid)
                .catch { error ->
                    if (error is CancellationException && error.cause == null) throw error
                }
                .collect { docs ->
                    mergeCloudPhotoInspections(docs)
                }
        }

        thresholdsObserverJob?.cancel()
        thresholdsObserverJob = viewModelScope.launch {
            repo.observeExpenseThresholds(uid)
                .catch { error ->
                    if (error is CancellationException && error.cause == null) throw error
                }
                .collect { docs ->
                    mergeCloudThresholdRules(docs)
                }
        }

        obligationsObserverJob?.cancel()
        obligationsObserverJob = viewModelScope.launch {
            repo.observePaymentObligations(uid)
                .catch { error ->
                    if (error is CancellationException && error.cause == null) throw error
                }
                .collect { docs ->
                    mergeCloudPaymentObligations(docs)
                }
        }

        exportHistoryObserverJob?.cancel()
        exportHistoryObserverJob = viewModelScope.launch {
            repo.observeExportHistory(uid)
                .catch { error ->
                    if (error is CancellationException && error.cause == null) throw error
                }
                .collect { docs ->
                    mergeCloudExportHistory(docs)
                }
        }
    }

    private fun mergeCloudExportHistory(docs: List<ExportHistoryDoc>) {
        if (docs.isEmpty()) return
        _uiState.update { state ->
            val existingById = state.exportHistory.associateBy { it.id }.toMutableMap()
            docs.forEach { doc ->
                val id = doc.id.ifBlank { return@forEach }
                val existing = existingById[id]
                existingById[id] = ExportedReportLog(
                    id = id,
                    fileName = doc.fileName,
                    formatLabel = doc.formatLabel,
                    mimeType = doc.mimeType,
                    masjidId = doc.masjidId,
                    scopeTitle = doc.scopeTitle,
                    monthKey = doc.monthKey,
                    isConsolidated = doc.consolidated,
                    exportedByName = doc.exportedByName,
                    exportedByRole = doc.exportedByRole,
                    exportedAt = doc.exportedAtText,
                    fileSizeBytes = doc.fileSizeBytes,
                    uriString = existing?.uriString.orEmpty(),
                    localFilePath = existing?.localFilePath.orEmpty()
                )
            }
            val merged = existingById.values.sortedByDescending { it.exportedAt }
            state.copy(exportHistory = merged)
        }
    }

    private fun mergeCloudThresholdRules(docs: List<ExpenseThresholdRuleDoc>) {
        if (docs.isEmpty()) return
        updateAndRecomputeAlerts { state ->
            val map = state.thresholdRules.associateBy { it.masjidId ?: "HQ_ALL" }.toMutableMap()
            docs.forEach { doc ->
                val targetMasjidId = if (doc.scopeKey == "HQ_ALL") null else doc.scopeKey
                map[doc.scopeKey] = ExpenseThresholdRule(
                    id = doc.id.ifBlank { "THR-${doc.scopeKey}" },
                    masjidId = targetMasjidId,
                    monthlyLimitInr = doc.monthlyLimitInr,
                    warningRatio = doc.warningRatio,
                    includePendingBills = doc.includePendingBills,
                    isEnabled = doc.enabled,
                    updatedBy = doc.updatedBy,
                    updatedAt = doc.updatedAtText
                )
            }
            state.copy(thresholdRules = map.values.toList())
        }
    }

    private fun mergeCloudPaymentObligations(docs: List<PaymentObligationDoc>) {
        if (docs.isEmpty()) return
        updateAndRecomputeAlerts { state ->
            val map = state.paymentObligations.associateBy { it.id }.toMutableMap()
            docs.forEach { doc ->
                val cat = ExpenseCategory.entries.firstOrNull { it.name == doc.categoryName } ?: ExpenseCategory.OTHER
                val key = doc.id.ifBlank { "DUE-${doc.masjidId}-${doc.dueDate}" }
                map[key] = CriticalPaymentObligation(
                    id = key,
                    masjidId = doc.masjidId,
                    title = doc.title,
                    category = cat,
                    vendorOrPayee = doc.vendorOrPayee,
                    amountInr = doc.amountInr,
                    dueDate = doc.dueDate,
                    reminderDaysBefore = doc.reminderDaysBefore.toInt(),
                    isCritical = doc.critical,
                    isPaid = doc.paid,
                    notes = doc.notes
                )
            }
            state.copy(paymentObligations = map.values.toList())
        }
    }

    private fun mergeCloudPhotoInspections(docs: List<PhotoInspectionDoc>) {
        if (docs.isEmpty()) return
        _uiState.update { state ->
            val updated = state.photoSubmissions.toMutableList()
            for (doc in docs) {
                val slot = runCatching { PhotoSlot.valueOf(doc.slotName) }.getOrNull() ?: continue
                val idx = updated.indexOfFirst {
                    it.masjidId == doc.masjidId && it.monthKey == doc.monthKey
                }
                val prevRes = if (slot == PhotoSlot.PRAYER_HALL) R.drawable.img_sample_hall else R.drawable.img_sample_front
                val existingRecord = if (idx >= 0) updated[idx].records[slot] else null
                val mergedRecord = PhotoRecord(
                    slot = slot,
                    localUriString = existingRecord?.localUriString ?: doc.downloadUrl,
                    sampleDrawableRes = existingRecord?.sampleDrawableRes,
                    previousMonthDrawableRes = existingRecord?.previousMonthDrawableRes ?: prevRes,
                    capturedAt = doc.capturedAtText.ifBlank { existingRecord?.capturedAt.orEmpty() },
                    uploadedBy = doc.uploadedBy.ifBlank { existingRecord?.uploadedBy.orEmpty() },
                    gpsCoordinates = doc.gpsCoordinates.ifBlank { existingRecord?.gpsCoordinates.orEmpty() },
                    note = doc.description.ifBlank { existingRecord?.note.orEmpty() },
                    storageDownloadUrl = doc.downloadUrl ?: existingRecord?.storageDownloadUrl,
                    storagePath = doc.storagePath ?: existingRecord?.storagePath
                )
                if (idx >= 0) {
                    val sub = updated[idx]
                    val newRecords = sub.records.toMutableMap().apply { put(slot, mergedRecord) }
                    val allMandatoryPresent = PhotoSlot.entries.filter { it.isMandatory }.all { newRecords.containsKey(it) }
                    updated[idx] = sub.copy(
                        records = newRecords,
                        status = if (allMandatoryPresent && sub.status == InspectionStatus.PENDING) {
                            InspectionStatus.SUBMITTED
                        } else sub.status
                    )
                } else {
                    val map = mapOf(slot to mergedRecord)
                    val allMandatoryPresent = PhotoSlot.entries.filter { it.isMandatory }.all { map.containsKey(it) }
                    updated.add(
                        0,
                        MonthlyPhotoSubmission(
                            id = "PHO-${doc.monthKey}-${doc.masjidId.takeLast(3)}",
                            masjidId = doc.masjidId,
                            monthKey = doc.monthKey,
                            status = if (allMandatoryPresent) InspectionStatus.SUBMITTED else InspectionStatus.PENDING,
                            records = map
                        )
                    )
                }
            }
            state.copy(photoSubmissions = updated)
        }
    }

    fun loginWithCredentials(emailOrId: String, password: String): Boolean {
        val trimmed = emailOrId.trim().lowercase()
        val trimmedPass = password.trim()
        val isEmailValid = trimmed.contains("@") && trimmed.contains(".")
        val isDemoId = trimmed.startsWith("msj-")

        if (!isEmailValid && !isDemoId) {
            _uiState.update { it.copy(snackbarMessage = "Enter a valid email address or Masjid ID.") }
            return false
        }
        val acceptedDemoPassword = trimmedPass == "1234" || trimmedPass == "Masjid@2026"
        if (!acceptedDemoPassword) {
            _uiState.update {
                it.copy(
                    snackbarMessage = "Invalid password. Use demo password '1234' / 'Masjid@2026', or use Google / Gmail Sign-In."
                )
            }
            return false
        }
        val matched = SampleDataRepository.demoUsers.firstOrNull {
            it.email.lowercase() == trimmed || it.assignedMasjidId?.lowercase() == trimmed
        } ?: SampleDataRepository.demoUsers.first().copy(
            email = emailOrId.trim(),
            name = emailOrId.trim().substringBefore('@').replaceFirstChar { it.uppercase() }
        )
        loginAsDemoUser(matched)
        return true
    }

    fun requestPasswordReset(email: String): Boolean {
        val cleanEmail = email.trim()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            _uiState.update { it.copy(snackbarMessage = "Please enter a valid email address to reset password.") }
            return false
        }
        _uiState.update { state ->
            state.copy(
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = SampleDataRepository.currentTimestamp(),
                        actorName = cleanEmail,
                        actorRole = "Portal Account",
                        action = "PASSWORD_RESET_REQUESTED",
                        targetId = cleanEmail,
                        details = "Password reset requested via Login Screen."
                    )
                ) + state.auditLogs,
                snackbarMessage = "Password reset instructions prepared for $cleanEmail."
            )
        }
        return true
    }

    fun cancelCloudListenersBeforeSignOut() {
        registrationsObserverJob?.cancel()
        registrationsObserverJob = null
        photosObserverJob?.cancel()
        photosObserverJob = null
        thresholdsObserverJob?.cancel()
        thresholdsObserverJob = null
        obligationsObserverJob?.cancel()
        obligationsObserverJob = null
        exportHistoryObserverJob?.cancel()
        exportHistoryObserverJob = null
    }

    fun logout() {
        cancelCloudListenersBeforeSignOut()
        _uiState.update {
            it.copy(
                currentUser = null,
                firebaseUid = null,
                isGoogleAuthenticated = false,
                cloudRegistrations = emptyList(),
                currentRoute = AppRoute.HOME,
                routeHistory = emptyList(),
                lastExportedReport = null
            )
        }
    }

    fun navigateTo(route: AppRoute) {
        _uiState.update { state ->
            if (state.currentRoute == route) state
            else state.copy(
                routeHistory = state.routeHistory + state.currentRoute,
                currentRoute = route
            )
        }
    }

    fun navigateBack(): Boolean {
        val history = _uiState.value.routeHistory
        return if (history.isNotEmpty()) {
            val previous = history.last()
            _uiState.update {
                it.copy(
                    currentRoute = previous,
                    routeHistory = history.dropLast(1)
                )
            }
            true
        } else if (_uiState.value.currentRoute != AppRoute.HOME) {
            _uiState.update { it.copy(currentRoute = AppRoute.HOME) }
            true
        } else {
            false
        }
    }

    fun selectBranch(masjidId: String) {
        _uiState.update { it.copy(selectedBranchId = masjidId) }
    }

    fun selectMonth(monthKey: String) {
        updateAndRecomputeAlerts { it.copy(selectedMonth = monthKey) }
    }

    fun setHqStateFilter(stateName: String) {
        _uiState.update { it.copy(hqStateFilter = stateName) }
    }

    fun setHqStatusFilter(status: RegistrationStatus?) {
        _uiState.update { it.copy(hqStatusFilter = status) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun registerMasjidFromOnboarding(
        applicantEmail: String,
        name: String,
        address: String,
        stateName: String,
        district: String,
        city: String,
        pinCode: String,
        lat: Double,
        lng: Double,
        estYear: Int,
        imamName: String,
        imamPhone: String,
        chairmanName: String,
        treasurerName: String,
        committeeCount: Int,
        landAreaSqFt: Int,
        hallCapacity: Int,
        floors: Int,
        hasWudu: Boolean,
        hasToilets: Boolean,
        hasElectricity: Boolean,
        hasWater: Boolean,
        condition: String,
        regDocRef: String,
        openingBalance: Double,
        country: String = "India",
        branchType: MasjidBranchType = MasjidBranchType.NEIGHBORHOOD
    ) {
        val stateCode = stateName.take(2).uppercase().ifBlank { "GL" }
        val distCode = district.take(3).uppercase().ifBlank { "DST" }
        val num = (_uiState.value.masjids.size + 1).toString().padStart(3, '0')
        val generatedId = "MSJ-$stateCode-$distCode-$num"

        val existingActor = _uiState.value.currentUser
        val onboardingActor = existingActor ?: DemoUser(
            id = "USR-NEW-$num",
            name = chairmanName.trim().ifBlank { imamName.trim().ifBlank { "Branch Applicant" } },
            email = applicantEmail.trim().ifBlank { "branch.$num@masjidconnect360.org" },
            role = UserRole.COMMITTEE_CHAIRMAN,
            assignedMasjidId = generatedId,
            district = district.trim().ifBlank { "Central" }
        )

        val autoMatched = WorldwideLocationsRepository.findMatchForAutoFill(city, pinCode)
        val resolvedCountry = country.trim().ifBlank { autoMatched?.country ?: "India" }
        val resolvedState = stateName.trim().ifBlank { autoMatched?.stateOrProvince ?: "Maharashtra" }
        val resolvedDistrict = district.trim().ifBlank { autoMatched?.districtOrCounty ?: "Pune" }
        val resolvedCity = city.trim().ifBlank { autoMatched?.city ?: "Pune" }
        val resolvedPin = pinCode.trim().ifBlank { autoMatched?.postalOrPinCode ?: "411001" }

        val newMasjid = MasjidBranch(
            masjidId = generatedId,
            name = name.trim(),
            address = address.trim(),
            state = resolvedState,
            district = resolvedDistrict,
            city = resolvedCity,
            pinCode = resolvedPin,
            latitude = lat,
            longitude = lng,
            establishmentYear = estYear,
            imamName = imamName.trim(),
            imamPhone = imamPhone.trim(),
            chairmanName = chairmanName.trim(),
            treasurerName = treasurerName.trim(),
            committeeMemberCount = committeeCount,
            landAreaSqFt = landAreaSqFt,
            prayerHallCapacity = hallCapacity,
            floors = floors,
            hasWudu = hasWudu,
            hasToilets = hasToilets,
            hasElectricity = hasElectricity,
            hasWater = hasWater,
            condition = condition.trim(),
            registrationDocRef = regDocRef.trim().ifBlank { "DOC-PENDING" },
            status = RegistrationStatus.PENDING_HQ,
            openingBalanceInr = openingBalance,
            heroDrawableRes = R.drawable.img_sample_front,
            country = resolvedCountry,
            branchType = branchType
        )

        _uiState.update { state ->
            state.copy(
                currentUser = onboardingActor,
                masjids = listOf(newMasjid) + state.masjids,
                selectedBranchId = generatedId,
                currentRoute = AppRoute.HOME,
                routeHistory = emptyList(),
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = SampleDataRepository.currentTimestamp(),
                        actorName = onboardingActor.name,
                        actorRole = onboardingActor.role.title,
                        action = "REGISTERED_MASJID",
                        targetId = generatedId,
                        details = "Registered ${newMasjid.name} ($generatedId) in ${newMasjid.city}, ${newMasjid.country} (${newMasjid.pinCode})."
                    )
                ) + state.auditLogs,
                snackbarMessage = "Masjid $generatedId registered & submitted for HQ approval."
            )
        }

        val uid = _uiState.value.firebaseUid
        val repo = firestoreRepo
        if (!uid.isNullOrBlank() && repo != null) {
            viewModelScope.launch {
                repo.submitMasjidRegistration(
                    userId = uid,
                    masjidCode = generatedId,
                    masjidName = newMasjid.name,
                    address = newMasjid.address,
                    stateName = newMasjid.state,
                    country = newMasjid.country,
                    district = newMasjid.district,
                    city = newMasjid.city,
                    pinCode = newMasjid.pinCode,
                    latitude = newMasjid.latitude,
                    longitude = newMasjid.longitude,
                    imamName = newMasjid.imamName,
                    prayerHallCapacity = newMasjid.prayerHallCapacity
                )
            }
        }
    }

    fun registerNewMasjid(
        name: String,
        address: String,
        stateName: String,
        district: String,
        city: String,
        pinCode: String,
        lat: Double,
        lng: Double,
        estYear: Int,
        imamName: String,
        imamPhone: String,
        chairmanName: String,
        treasurerName: String,
        committeeCount: Int,
        landAreaSqFt: Int,
        hallCapacity: Int,
        floors: Int,
        hasWudu: Boolean,
        hasToilets: Boolean,
        hasElectricity: Boolean,
        hasWater: Boolean,
        condition: String,
        regDocRef: String,
        openingBalance: Double,
        country: String = "India",
        branchType: MasjidBranchType = MasjidBranchType.NEIGHBORHOOD
    ) {
        val actor = _uiState.value.currentUser ?: return
        if (actor.role.isReadOnly) {
            _uiState.update { it.copy(snackbarMessage = "Read-only Auditor cannot create records.") }
            return
        }
        val autoMatched = WorldwideLocationsRepository.findMatchForAutoFill(city, pinCode)
        val resolvedCountry = country.trim().ifBlank { autoMatched?.country ?: "India" }
        val resolvedState = stateName.trim().ifBlank { autoMatched?.stateOrProvince ?: "Maharashtra" }
        val resolvedDistrict = district.trim().ifBlank { autoMatched?.districtOrCounty ?: "Pune" }
        val resolvedCity = city.trim().ifBlank { autoMatched?.city ?: "Pune" }
        val resolvedPin = pinCode.trim().ifBlank { autoMatched?.postalOrPinCode ?: "411001" }

        val stateCode = resolvedState.take(2).uppercase().ifBlank { "GL" }
        val distCode = resolvedDistrict.take(3).uppercase().ifBlank { "DST" }
        val num = (_uiState.value.masjids.size + 1).toString().padStart(3, '0')
        val generatedId = "MSJ-$stateCode-$distCode-$num"

        val newMasjid = MasjidBranch(
            masjidId = generatedId,
            name = name.trim(),
            address = address.trim(),
            state = resolvedState,
            district = resolvedDistrict,
            city = resolvedCity,
            pinCode = resolvedPin,
            latitude = lat,
            longitude = lng,
            establishmentYear = estYear,
            imamName = imamName.trim(),
            imamPhone = imamPhone.trim(),
            chairmanName = chairmanName.trim(),
            treasurerName = treasurerName.trim(),
            committeeMemberCount = committeeCount,
            landAreaSqFt = landAreaSqFt,
            prayerHallCapacity = hallCapacity,
            floors = floors,
            hasWudu = hasWudu,
            hasToilets = hasToilets,
            hasElectricity = hasElectricity,
            hasWater = hasWater,
            condition = condition.trim(),
            registrationDocRef = regDocRef.trim().ifBlank { "DOC-PENDING" },
            status = if (actor.role == UserRole.HQ_ADMIN) RegistrationStatus.APPROVED else RegistrationStatus.PENDING_HQ,
            openingBalanceInr = openingBalance,
            heroDrawableRes = R.drawable.img_sample_front,
            country = resolvedCountry,
            branchType = branchType
        )

        _uiState.update { state ->
            state.copy(
                masjids = listOf(newMasjid) + state.masjids,
                selectedBranchId = generatedId,
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = SampleDataRepository.currentTimestamp(),
                        actorName = actor.name,
                        actorRole = actor.role.title,
                        action = "REGISTERED_MASJID",
                        targetId = generatedId,
                        details = "Registered ${newMasjid.name} ($generatedId) in ${newMasjid.city}, ${newMasjid.country} (${newMasjid.pinCode})."
                    )
                ) + state.auditLogs,
                snackbarMessage = "Masjid $generatedId submitted for HQ approval."
            )
        }

        val uid = _uiState.value.firebaseUid
        val repo = firestoreRepo
        if (!uid.isNullOrBlank() && repo != null) {
            viewModelScope.launch {
                repo.submitMasjidRegistration(
                    userId = uid,
                    masjidCode = generatedId,
                    masjidName = newMasjid.name,
                    address = newMasjid.address,
                    stateName = newMasjid.state,
                    country = newMasjid.country,
                    district = newMasjid.district,
                    city = newMasjid.city,
                    pinCode = newMasjid.pinCode,
                    latitude = newMasjid.latitude,
                    longitude = newMasjid.longitude,
                    imamName = newMasjid.imamName,
                    prayerHallCapacity = newMasjid.prayerHallCapacity
                )
            }
        }
    }

    fun updateMasjidRegistrationStatus(masjidId: String, newStatus: RegistrationStatus, note: String = "") {
        val actor = _uiState.value.currentUser ?: return
        if (!actor.role.canApproveRegistrations) {
            _uiState.update { it.copy(snackbarMessage = "Only HQ or Regional Administrators can approve masjid registrations.") }
            return
        }
        updateAndRecomputeAlerts { state ->
            state.copy(
                masjids = state.masjids.map {
                    if (it.masjidId == masjidId) it.copy(status = newStatus) else it
                },
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = SampleDataRepository.currentTimestamp(),
                        actorName = actor.name,
                        actorRole = actor.role.title,
                        action = "MASJID_${newStatus.name}",
                        targetId = masjidId,
                        details = "Updated registration status to ${newStatus.label}. ${note}".trim()
                    )
                ) + state.auditLogs,
                snackbarMessage = "$masjidId marked ${newStatus.label}"
            )
        }
    }

    fun uploadMonthlyPhoto(
        masjidId: String,
        monthKey: String,
        slot: PhotoSlot,
        localUriString: String,
        gpsNote: String,
        description: String = "Captured monthly inspection photo",
        capturedAtOverride: String? = null
    ) {
        val actor = _uiState.value.currentUser ?: return
        if (actor.role.isReadOnly) {
            _uiState.update { it.copy(snackbarMessage = "Read-only role cannot upload inspection photos.") }
            return
        }

        val timestamp = capturedAtOverride?.takeIf { it.isNotBlank() }
            ?: SampleDataRepository.currentTimestamp()
        val cleanDescription = description.trim().ifBlank {
            "${slot.label} inspection photograph"
        }.take(500)
        val masjid = _uiState.value.masjids.firstOrNull { it.masjidId == masjidId }
        val gpsText = gpsNote.ifBlank {
            masjid?.let { "${it.latitude}, ${it.longitude} (Branch Geo-ref)" } ?: "Location not captured"
        }

        val uid = _uiState.value.firebaseUid
        val repo = firestoreRepo
        val isLocalUri = localUriString.startsWith("content://") || localUriString.startsWith("file://")
        val canAttemptCloudUpload = !uid.isNullOrBlank() && isLocalUri

        _uiState.update { state ->
            val updatedSubmissions = upsertPhotoRecordInSubmissions(
                submissions = state.photoSubmissions,
                masjidId = masjidId,
                monthKey = monthKey,
                slot = slot,
                record = PhotoRecord(
                    slot = slot,
                    localUriString = localUriString,
                    previousMonthDrawableRes = if (slot == PhotoSlot.PRAYER_HALL) R.drawable.img_sample_hall else R.drawable.img_sample_front,
                    capturedAt = timestamp,
                    uploadedBy = actor.name,
                    gpsCoordinates = gpsText,
                    note = cleanDescription
                )
            )

            state.copy(
                photoSubmissions = updatedSubmissions,
                isUploadingPhoto = canAttemptCloudUpload,
                uploadingSlotLabel = if (canAttemptCloudUpload) slot.label else null,
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = timestamp,
                        actorName = actor.name,
                        actorRole = actor.role.title,
                        action = "UPLOADED_PHOTO_${slot.name}",
                        targetId = "$masjidId ($monthKey)",
                        details = "Captured ${slot.label} at $timestamp — $cleanDescription"
                    )
                ) + state.auditLogs,
                snackbarMessage = if (canAttemptCloudUpload) {
                    "Uploading ${slot.label} to Firebase Storage..."
                } else {
                    "${slot.label} photo saved locally ($timestamp)"
                }
            )
        }

        if (canAttemptCloudUpload && uid != null) {
            val parsedUri = runCatching { Uri.parse(localUriString) }.getOrNull() ?: return
            viewModelScope.launch {
                val storageResult = PhotoStorageUploader.uploadInspectionPhoto(
                    localUri = parsedUri,
                    masjidId = masjidId,
                    monthKey = monthKey,
                    slotName = slot.name,
                    capturedAtText = timestamp,
                    description = cleanDescription,
                    uploadedBy = actor.name
                )

                val uploadedAsset = storageResult.getOrNull()
                if (uploadedAsset != null) {
                    _uiState.update { state ->
                        val syncedSubmissions = upsertPhotoRecordInSubmissions(
                            submissions = state.photoSubmissions,
                            masjidId = masjidId,
                            monthKey = monthKey,
                            slot = slot,
                            record = PhotoRecord(
                                slot = slot,
                                localUriString = localUriString,
                                previousMonthDrawableRes = if (slot == PhotoSlot.PRAYER_HALL) R.drawable.img_sample_hall else R.drawable.img_sample_front,
                                capturedAt = timestamp,
                                uploadedBy = actor.name,
                                gpsCoordinates = gpsText,
                                note = cleanDescription,
                                storageDownloadUrl = uploadedAsset.downloadUrl,
                                storagePath = uploadedAsset.storagePath
                            )
                        )
                        state.copy(
                            photoSubmissions = syncedSubmissions,
                            isUploadingPhoto = false,
                            uploadingSlotLabel = null,
                            snackbarMessage = "${slot.label} photo uploaded to Firebase Storage."
                        )
                    }
                } else {
                    _uiState.update { state ->
                        state.copy(
                            isUploadingPhoto = false,
                            uploadingSlotLabel = null,
                            snackbarMessage = "${slot.label} saved locally. To upload files to cloud, enable Firebase Storage in Firebase Console."
                        )
                    }
                }

                // Persist metadata (with downloadUrl/storagePath when available) to Firestore
                repo?.savePhotoInspection(
                    userId = uid,
                    masjidId = masjidId,
                    monthKey = monthKey,
                    slotName = slot.name,
                    description = cleanDescription,
                    capturedAtText = timestamp,
                    gpsCoordinates = gpsText,
                    storagePath = uploadedAsset?.storagePath,
                    downloadUrl = uploadedAsset?.downloadUrl,
                    uploadedBy = actor.name,
                    status = "SUBMITTED"
                )
            }
        }
    }

    private fun upsertPhotoRecordInSubmissions(
        submissions: List<MonthlyPhotoSubmission>,
        masjidId: String,
        monthKey: String,
        slot: PhotoSlot,
        record: PhotoRecord
    ): List<MonthlyPhotoSubmission> {
        val existing = submissions.firstOrNull {
            it.masjidId == masjidId && it.monthKey == monthKey
        }
        return if (existing != null) {
            submissions.map { sub ->
                if (sub.id == existing.id) {
                    val updatedMap = sub.records.toMutableMap().apply { put(slot, record) }
                    val allMandatoryPresent = PhotoSlot.entries.filter { it.isMandatory }.all { updatedMap.containsKey(it) }
                    sub.copy(
                        records = updatedMap,
                        status = if (allMandatoryPresent) InspectionStatus.SUBMITTED else sub.status
                    )
                } else sub
            }
        } else {
            val map = mapOf(slot to record)
            val allMandatoryPresent = PhotoSlot.entries.filter { it.isMandatory }.all { map.containsKey(it) }
            listOf(
                MonthlyPhotoSubmission(
                    id = "PHO-$monthKey-${masjidId.takeLast(3)}",
                    masjidId = masjidId,
                    monthKey = monthKey,
                    status = if (allMandatoryPresent) InspectionStatus.SUBMITTED else InspectionStatus.PENDING,
                    records = map
                )
            ) + submissions
        }
    }

    fun reviewPhotoSubmission(masjidId: String, monthKey: String, newStatus: InspectionStatus, comment: String) {
        val actor = _uiState.value.currentUser ?: return
        if (!actor.role.canInspectPhotos) {
            _uiState.update { it.copy(snackbarMessage = "Only Inspectors or Administrators can review monthly photos.") }
            return
        }
        updateAndRecomputeAlerts { state ->
            val updated = state.photoSubmissions.map { sub ->
                if (sub.masjidId == masjidId && sub.monthKey == monthKey) {
                    sub.copy(status = newStatus, inspectorComment = comment.ifBlank { sub.inspectorComment })
                } else sub
            }
            state.copy(
                photoSubmissions = updated,
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = SampleDataRepository.currentTimestamp(),
                        actorName = actor.name,
                        actorRole = actor.role.title,
                        action = "INSPECTION_${newStatus.name}",
                        targetId = "$masjidId ($monthKey)",
                        details = "Inspection marked ${newStatus.label}. ${comment}".trim()
                    )
                ) + state.auditLogs,
                snackbarMessage = "Photo submission marked ${newStatus.label}"
            )
        }
    }

    fun addIncomeEntry(
        masjidId: String,
        monthKey: String,
        category: IncomeCategory,
        amountInr: Double,
        paymentMethod: PaymentMethod,
        receiptNumber: String,
        donorName: String,
        receiptPhotoUri: String?
    ) {
        val actor = _uiState.value.currentUser ?: return
        if (!actor.role.canSubmitAccounts) {
            _uiState.update { it.copy(snackbarMessage = "Your role cannot submit financial entries.") }
            return
        }
        val entry = IncomeEntry(
            id = "INC-${UUID.randomUUID().toString().take(5).uppercase()}",
            masjidId = masjidId,
            monthKey = monthKey,
            date = SampleDataRepository.currentDate(),
            category = category,
            amountInr = amountInr,
            paymentMethod = paymentMethod,
            receiptNumber = receiptNumber.ifBlank { "RCP-${System.currentTimeMillis().toString().takeLast(5)}" },
            donorName = donorName.ifBlank { "Anonymous" },
            receiptPhotoUri = receiptPhotoUri,
            recordedBy = actor.name
        )
        _uiState.update { state ->
            state.copy(
                incomes = listOf(entry) + state.incomes,
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = SampleDataRepository.currentTimestamp(),
                        actorName = actor.name,
                        actorRole = actor.role.title,
                        action = "ADDED_INCOME",
                        targetId = entry.id,
                        details = "Recorded ${category.label} of ${SampleDataRepository.formatInr(amountInr)} for $masjidId."
                    )
                ) + state.auditLogs,
                snackbarMessage = "Income ${SampleDataRepository.formatInr(amountInr)} recorded."
            )
        }
    }

    fun addExpenseEntry(
        masjidId: String,
        monthKey: String,
        category: ExpenseCategory,
        itemName: String,
        description: String,
        quantity: Double,
        unit: String,
        unitPriceInr: Double,
        vendorName: String,
        billPhotoUri: String?
    ) {
        val actor = _uiState.value.currentUser ?: return
        if (!actor.role.canSubmitAccounts) {
            _uiState.update { it.copy(snackbarMessage = "Your role cannot submit expenses.") }
            return
        }
        val entry = ExpenseEntry(
            id = "EXP-${UUID.randomUUID().toString().take(5).uppercase()}",
            masjidId = masjidId,
            monthKey = monthKey,
            date = SampleDataRepository.currentDate(),
            category = category,
            itemName = itemName.trim(),
            description = description.trim(),
            quantity = quantity,
            unit = unit.ifBlank { "Unit" },
            unitPriceInr = unitPriceInr,
            vendorName = vendorName.ifBlank { "Local Supplier" },
            billPhotoUri = billPhotoUri,
            submittedBy = actor.name,
            approvalStatus = ExpenseApprovalStatus.PENDING_COMMITTEE,
            paymentStatus = PaymentStatus.PENDING_PAYMENT
        )
        updateAndRecomputeAlerts { state ->
            state.copy(
                expenses = listOf(entry) + state.expenses,
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = SampleDataRepository.currentTimestamp(),
                        actorName = actor.name,
                        actorRole = actor.role.title,
                        action = "SUBMITTED_EXPENSE",
                        targetId = entry.id,
                        details = "Submitted ${entry.itemName} (${SampleDataRepository.formatInr(entry.totalAmountInr)}) for committee review."
                    )
                ) + state.auditLogs,
                snackbarMessage = "Expense submitted for Committee Approval."
            )
        }
    }

    fun reviewExpense(
        expenseId: String,
        approve: Boolean,
        comment: String,
        signatureDrawn: Boolean
    ) {
        val actor = _uiState.value.currentUser ?: return
        if (!actor.role.canApproveAccounts) {
            _uiState.update { it.copy(snackbarMessage = "Only Chairman, Committee Members, or Admins can approve expenses.") }
            return
        }
        if (approve && !signatureDrawn) {
            _uiState.update { it.copy(snackbarMessage = "Please draw your approval signature before signing.") }
            return
        }
        val ts = SampleDataRepository.currentTimestamp()
        val newStatus = if (approve) ExpenseApprovalStatus.APPROVED else ExpenseApprovalStatus.REJECTED
        val newPay = if (approve) PaymentStatus.PAID else PaymentStatus.PENDING_PAYMENT

        updateAndRecomputeAlerts { state ->
            state.copy(
                expenses = state.expenses.map {
                    if (it.id == expenseId) {
                        it.copy(
                            approvalStatus = newStatus,
                            paymentStatus = newPay,
                            approvedBy = "${actor.name} (${actor.role.title})",
                            approvalTimestamp = ts,
                            approvalComment = comment.ifBlank { if (approve) "Approved by committee" else "Rejected" },
                            hasDigitalSignature = approve
                        )
                    } else it
                },
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = ts,
                        actorName = actor.name,
                        actorRole = actor.role.title,
                        action = if (approve) "SIGNED_APPROVED_EXPENSE" else "REJECTED_EXPENSE",
                        targetId = expenseId,
                        details = "${newStatus.label}: ${comment.ifBlank { "Reviewed by ${actor.name}" }}"
                    )
                ) + state.auditLogs,
                snackbarMessage = "Expense $expenseId ${newStatus.label}."
            )
        }
    }

    fun exportReport(
        context: Context,
        format: String,
        includeConsolidatedAllBranches: Boolean = false
    ) {
        val state = _uiState.value
        val masjid = state.masjids.firstOrNull { it.masjidId == state.selectedBranchId }
            ?: state.masjids.first()
        val isConsolidated = includeConsolidatedAllBranches && state.currentUser?.role?.canViewAllBranches == true

        val branchIncomes = state.incomes.filter {
            it.monthKey == state.selectedMonth && (isConsolidated || it.masjidId == masjid.masjidId)
        }
        val branchExpenses = state.expenses.filter {
            it.monthKey == state.selectedMonth && (isConsolidated || it.masjidId == masjid.masjidId)
        }

        val exportFormat = when (format.uppercase()) {
            "PDF" -> ExportFormat.PDF
            "XLSX" -> ExportFormat.XLSX
            else -> ExportFormat.CSV
        }
        val request = FinancialExportRequest(
            branch = masjid,
            monthKey = state.selectedMonth,
            incomes = branchIncomes,
            expenses = branchExpenses,
            consolidatedBranches = if (isConsolidated) state.masjids else null,
            includeConsolidatedAllBranches = isConsolidated
        )

        val appContext = context.applicationContext
        val exportService = AndroidFinancialExportService(appContext)
        val actor = state.currentUser
        val scopeTitle = if (isConsolidated) {
            "Consolidated HQ (${state.masjids.size} Branches)"
        } else {
            masjid.name
        }
        val scopeId = if (isConsolidated) "HQ_ALL" else masjid.masjidId

        _uiState.update { it.copy(isExportingReport = true) }
        viewModelScope.launch {
            val exportResult = exportService.exportReport(request, exportFormat)
            exportResult.onSuccess { result ->
                val historyId = "EXP_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4).uppercase()}"
                val archivedFile = exportService.archiveReportCopy(
                    sourcePath = result.localFilePath,
                    fileName = result.fileName,
                    historyId = historyId
                )
                val durableUri = archivedFile?.let { exportService.resolveShareableUri(it).toString() }
                    ?: result.uriString
                val durablePath = archivedFile?.absolutePath ?: result.localFilePath
                val finalSize = archivedFile?.length()?.takeIf { it > 0L } ?: result.fileSizeBytes
                val exportedAt = SampleDataRepository.currentTimestamp()

                val logEntry = ExportedReportLog(
                    id = historyId,
                    fileName = result.fileName,
                    formatLabel = result.formatLabel,
                    mimeType = result.mimeType,
                    masjidId = scopeId,
                    scopeTitle = scopeTitle,
                    monthKey = state.selectedMonth,
                    isConsolidated = isConsolidated,
                    exportedByName = actor?.name ?: "Administrator",
                    exportedByRole = actor?.role?.title ?: "Admin",
                    exportedAt = exportedAt,
                    fileSizeBytes = finalSize,
                    uriString = durableUri,
                    localFilePath = durablePath
                )

                var updatedHistory: List<ExportedReportLog> = emptyList()
                _uiState.update { s ->
                    updatedHistory = listOf(logEntry) + s.exportHistory
                    s.copy(
                        isExportingReport = false,
                        lastExportedReport = result.copy(
                            uriString = durableUri,
                            localFilePath = durablePath,
                            fileSizeBytes = finalSize
                        ),
                        exportHistory = updatedHistory,
                        auditLogs = if (actor != null) {
                            listOf(
                                ActivityLogEntry(
                                    id = "LOG-${UUID.randomUUID().toString().take(6)}",
                                    timestamp = exportedAt,
                                    actorName = actor.name,
                                    actorRole = actor.role.title,
                                    action = "EXPORTED_${exportFormat.name}",
                                    targetId = "$scopeId (${state.selectedMonth})",
                                    details = "Generated ${result.fileName} (${finalSize} bytes)"
                                )
                            ) + s.auditLogs
                        } else s.auditLogs,
                        snackbarMessage = "${result.formatLabel} ready & logged: ${result.fileName}"
                    )
                }

                exportHistoryStore?.saveHistory(updatedHistory)
                val uid = _uiState.value.firebaseUid
                val repo = firestoreRepo
                if (!uid.isNullOrBlank() && repo != null) {
                    repo.saveExportHistoryLog(
                        userId = uid,
                        exportId = logEntry.id,
                        fileName = logEntry.fileName,
                        formatLabel = logEntry.formatLabel,
                        mimeType = logEntry.mimeType,
                        masjidId = logEntry.masjidId,
                        scopeTitle = logEntry.scopeTitle,
                        monthKey = logEntry.monthKey,
                        consolidated = logEntry.isConsolidated,
                        exportedByName = logEntry.exportedByName,
                        exportedByRole = logEntry.exportedByRole,
                        exportedAtText = logEntry.exportedAt,
                        fileSizeBytes = logEntry.fileSizeBytes
                    )
                }
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(
                        isExportingReport = false,
                        snackbarMessage = "Export failed: ${err.localizedMessage ?: "Unable to write document"}"
                    )
                }
            }
        }
    }

    private suspend fun ensureExportLogUri(
        appContext: Context,
        log: ExportedReportLog
    ): Result<Uri> {
        val exportService = AndroidFinancialExportService(appContext)
        val existingFile = exportService.resolveExistingFileForLog(log.localFilePath, log.fileName)
        if (existingFile != null) {
            return Result.success(exportService.resolveShareableUri(existingFile))
        }
        // Regenerate from ledger data if cached copy was cleared or synced from another device
        val state = _uiState.value
        val branch = state.masjids.firstOrNull { it.masjidId == log.masjidId }
            ?: state.masjids.firstOrNull()
            ?: return Result.failure(IllegalStateException("No branch available to regenerate ${log.fileName}"))
        val branchIncomes = state.incomes.filter {
            it.monthKey == log.monthKey && (log.isConsolidated || it.masjidId == branch.masjidId)
        }
        val branchExpenses = state.expenses.filter {
            it.monthKey == log.monthKey && (log.isConsolidated || it.masjidId == branch.masjidId)
        }
        val format = when {
            log.mimeType.contains("spreadsheet", ignoreCase = true) || log.fileName.endsWith(".xlsx", true) -> ExportFormat.XLSX
            log.mimeType.contains("csv", ignoreCase = true) || log.fileName.endsWith(".csv", true) -> ExportFormat.CSV
            else -> ExportFormat.PDF
        }
        val req = FinancialExportRequest(
            branch = branch,
            monthKey = log.monthKey,
            incomes = branchIncomes,
            expenses = branchExpenses,
            consolidatedBranches = if (log.isConsolidated) state.masjids else null,
            includeConsolidatedAllBranches = log.isConsolidated
        )
        return exportService.exportReport(req, format).map { regenerated ->
            val archived = exportService.archiveReportCopy(
                sourcePath = regenerated.localFilePath,
                fileName = regenerated.fileName,
                historyId = log.id
            )
            val resolvedUri = archived?.let { exportService.resolveShareableUri(it) }
                ?: Uri.parse(regenerated.uriString)
            val resolvedPath = archived?.absolutePath ?: regenerated.localFilePath
            var updatedHistory: List<ExportedReportLog> = emptyList()
            _uiState.update { s ->
                updatedHistory = s.exportHistory.map { item ->
                    if (item.id == log.id) {
                        item.copy(
                            uriString = resolvedUri.toString(),
                            localFilePath = resolvedPath,
                            fileSizeBytes = archived?.length() ?: regenerated.fileSizeBytes
                        )
                    } else item
                }
                s.copy(exportHistory = updatedHistory)
            }
            exportHistoryStore?.saveHistory(updatedHistory)
            resolvedUri
        }
    }

    fun prepareExportLogAction(
        context: Context,
        log: ExportedReportLog,
        onReady: (Uri) -> Unit
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            ensureExportLogUri(appContext, log)
                .onSuccess { uri -> onReady(uri) }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(snackbarMessage = "Unable to prepare report: ${err.localizedMessage ?: "Error"}")
                    }
                }
        }
    }

    fun redownloadExportLog(
        context: Context,
        log: ExportedReportLog,
        destinationUri: Uri
    ) {
        val appContext = context.applicationContext
        val exportService = AndroidFinancialExportService(appContext)
        val actor = _uiState.value.currentUser
        viewModelScope.launch {
            val uriResult = ensureExportLogUri(appContext, log)
            uriResult.onSuccess { sourceUri ->
                exportService.copyExportedFileToUri(sourceUri.toString(), destinationUri)
                    .onSuccess {
                        _uiState.update { s ->
                            s.copy(
                                auditLogs = if (actor != null) {
                                    listOf(
                                        ActivityLogEntry(
                                            id = "LOG-${UUID.randomUUID().toString().take(6)}",
                                            timestamp = SampleDataRepository.currentTimestamp(),
                                            actorName = actor.name,
                                            actorRole = actor.role.title,
                                            action = "REDOWNLOADED_REPORT",
                                            targetId = log.fileName,
                                            details = "Re-downloaded ${log.formatLabel} report (${log.scopeTitle}, ${log.monthKey})."
                                        )
                                    ) + s.auditLogs
                                } else s.auditLogs,
                                snackbarMessage = "Re-downloaded ${log.fileName}"
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(snackbarMessage = "Re-download failed: ${err.localizedMessage ?: "Could not save file"}")
                        }
                    }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(snackbarMessage = "Re-download failed: ${err.localizedMessage ?: "Could not locate report"}")
                }
            }
        }
    }

    fun saveExportedReportToUri(
        context: Context,
        sourceUriString: String,
        destinationUri: Uri
    ) {
        val exportService = AndroidFinancialExportService(context.applicationContext)
        viewModelScope.launch {
            exportService.copyExportedFileToUri(sourceUriString, destinationUri)
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "Report saved to device storage.") }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(snackbarMessage = "Save failed: ${err.localizedMessage ?: "Could not save file"}")
                    }
                }
        }
    }

    fun setOsNotificationsEnabled(enabled: Boolean) {
        _uiState.update {
            it.copy(
                osNotificationsEnabled = enabled,
                snackbarMessage = if (enabled) "Android alert notifications enabled." else "Android tray alerts muted (in-app alerts remain active)."
            )
        }
    }

    fun saveExpenseThreshold(
        masjidId: String?,
        monthlyLimitInr: Double,
        warningRatio: Double,
        includePendingBills: Boolean,
        isEnabled: Boolean,
        referenceDate: String = SampleDataRepository.currentDate()
    ) {
        val actor = _uiState.value.currentUser ?: return
        if (actor.role.isReadOnly) {
            _uiState.update { it.copy(snackbarMessage = "Read-only Auditor cannot modify expense thresholds.") }
            return
        }
        val cleanLimit = monthlyLimitInr.coerceAtLeast(1000.0)
        val cleanRatio = warningRatio.coerceIn(0.5, 0.99)
        val scopeKey = masjidId ?: "HQ_ALL"
        val ruleId = if (masjidId == null) "THR-HQ-DEFAULT" else "THR-$masjidId"
        val ts = SampleDataRepository.currentTimestamp()

        val updatedRule = ExpenseThresholdRule(
            id = ruleId,
            masjidId = masjidId,
            monthlyLimitInr = cleanLimit,
            warningRatio = cleanRatio,
            includePendingBills = includePendingBills,
            isEnabled = isEnabled,
            updatedBy = actor.name,
            updatedAt = ts
        )

        updateAndRecomputeAlerts(referenceDate) { state ->
            val remaining = state.thresholdRules.filterNot { it.masjidId == masjidId }
            state.copy(
                thresholdRules = listOf(updatedRule) + remaining,
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = ts,
                        actorName = actor.name,
                        actorRole = actor.role.title,
                        action = "UPDATED_EXPENSE_THRESHOLD",
                        targetId = scopeKey,
                        details = "Set monthly limit to ${SampleDataRepository.formatInr(cleanLimit)} (warn at ${(cleanRatio * 100).toInt()}%)."
                    )
                ) + state.auditLogs,
                snackbarMessage = "Threshold updated for $scopeKey (${SampleDataRepository.formatInr(cleanLimit)})."
            )
        }

        val uid = _uiState.value.firebaseUid
        val repo = firestoreRepo
        if (!uid.isNullOrBlank() && repo != null) {
            viewModelScope.launch {
                repo.saveExpenseThresholdRule(
                    userId = uid,
                    ruleId = ruleId,
                    scopeKey = scopeKey,
                    monthlyLimitInr = cleanLimit,
                    warningRatio = cleanRatio,
                    includePendingBills = includePendingBills,
                    enabled = isEnabled,
                    updatedBy = actor.name,
                    updatedAtText = ts
                )
            }
        }
    }

    fun addPaymentObligation(
        masjidId: String,
        title: String,
        category: ExpenseCategory,
        vendorOrPayee: String,
        amountInr: Double,
        dueDate: String,
        reminderDaysBefore: Int,
        isCritical: Boolean,
        notes: String,
        referenceDate: String = SampleDataRepository.currentDate()
    ) {
        val actor = _uiState.value.currentUser ?: return
        if (actor.role.isReadOnly) {
            _uiState.update { it.copy(snackbarMessage = "Read-only Auditor cannot schedule payments.") }
            return
        }
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2 || amountInr <= 0.0) {
            _uiState.update { it.copy(snackbarMessage = "Enter a valid payment title and amount.") }
            return
        }
        val obligationId = "DUE-${UUID.randomUUID().toString().take(5).uppercase()}"
        val newObligation = CriticalPaymentObligation(
            id = obligationId,
            masjidId = masjidId,
            title = cleanTitle,
            category = category,
            vendorOrPayee = vendorOrPayee.trim().ifBlank { "Authorized Vendor" },
            amountInr = amountInr,
            dueDate = dueDate.trim(),
            reminderDaysBefore = reminderDaysBefore.coerceIn(0, 60),
            isCritical = isCritical,
            isPaid = false,
            notes = notes.trim()
        )
        val ts = SampleDataRepository.currentTimestamp()

        updateAndRecomputeAlerts(referenceDate) { state ->
            state.copy(
                paymentObligations = listOf(newObligation) + state.paymentObligations,
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = ts,
                        actorName = actor.name,
                        actorRole = actor.role.title,
                        action = "SCHEDULED_CRITICAL_PAYMENT",
                        targetId = obligationId,
                        details = "Scheduled ${newObligation.title} (${SampleDataRepository.formatInr(amountInr)}) due $dueDate."
                    )
                ) + state.auditLogs,
                snackbarMessage = "Critical payment scheduled (due $dueDate)."
            )
        }

        val uid = _uiState.value.firebaseUid
        val repo = firestoreRepo
        if (!uid.isNullOrBlank() && repo != null) {
            viewModelScope.launch {
                repo.savePaymentObligation(
                    userId = uid,
                    obligationId = obligationId,
                    masjidId = masjidId,
                    title = newObligation.title,
                    categoryName = category.name,
                    vendorOrPayee = newObligation.vendorOrPayee,
                    amountInr = amountInr,
                    dueDate = newObligation.dueDate,
                    reminderDaysBefore = newObligation.reminderDaysBefore,
                    critical = isCritical,
                    paid = false,
                    notes = newObligation.notes
                )
            }
        }
    }

    fun markPaymentObligationPaid(
        obligationId: String,
        referenceDate: String = SampleDataRepository.currentDate()
    ) {
        val actor = _uiState.value.currentUser ?: return
        if (actor.role.isReadOnly) {
            _uiState.update { it.copy(snackbarMessage = "Read-only Auditor cannot modify payments.") }
            return
        }
        val target = _uiState.value.paymentObligations.firstOrNull { it.id == obligationId } ?: return
        val updated = target.copy(isPaid = true)
        val ts = SampleDataRepository.currentTimestamp()

        updateAndRecomputeAlerts(referenceDate) { state ->
            state.copy(
                paymentObligations = state.paymentObligations.map {
                    if (it.id == obligationId) updated else it
                },
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = ts,
                        actorName = actor.name,
                        actorRole = actor.role.title,
                        action = "MARKED_PAYMENT_PAID",
                        targetId = obligationId,
                        details = "Marked ${updated.title} (${SampleDataRepository.formatInr(updated.amountInr)}) as paid."
                    )
                ) + state.auditLogs,
                snackbarMessage = "${updated.title} marked as Paid."
            )
        }

        val uid = _uiState.value.firebaseUid
        val repo = firestoreRepo
        if (!uid.isNullOrBlank() && repo != null) {
            viewModelScope.launch {
                repo.savePaymentObligation(
                    userId = uid,
                    obligationId = updated.id,
                    masjidId = updated.masjidId,
                    title = updated.title,
                    categoryName = updated.category.name,
                    vendorOrPayee = updated.vendorOrPayee,
                    amountInr = updated.amountInr,
                    dueDate = updated.dueDate,
                    reminderDaysBefore = updated.reminderDaysBefore,
                    critical = updated.isCritical,
                    paid = true,
                    notes = updated.notes
                )
            }
        }
    }

    fun issueCustomAdminAlert(
        masjidId: String?,
        title: String,
        message: String,
        severity: AlertSeverity,
        category: AlertCategory = AlertCategory.GOVERNANCE_NOTICE,
        targetRoute: AppRoute = AppRoute.NOTIFICATIONS,
        referenceDate: String = SampleDataRepository.currentDate()
    ) {
        val actor = _uiState.value.currentUser ?: return
        if (actor.role.isReadOnly) {
            _uiState.update { it.copy(snackbarMessage = "Read-only Auditor cannot broadcast custom alerts.") }
            return
        }
        val cleanTitle = title.trim()
        val cleanMsg = message.trim()
        if (cleanTitle.length < 3 || cleanMsg.length < 5) {
            _uiState.update { it.copy(snackbarMessage = "Enter a clear alert title and message.") }
            return
        }
        val ts = SampleDataRepository.currentTimestamp()
        val id = "CUS-${UUID.randomUUID().toString().take(6).uppercase()}"
        val custom = AdminNotificationAlert(
            id = id,
            ruleKey = "CUSTOM_$id",
            masjidId = masjidId,
            title = cleanTitle,
            message = "$cleanMsg (Issued by ${actor.name})",
            category = category,
            severity = severity,
            timestamp = ts,
            targetRoute = targetRoute,
            isRead = false,
            isDismissed = false,
            actionLabel = "Open"
        )

        updateAndRecomputeAlerts(referenceDate) { state ->
            state.copy(
                customAlerts = listOf(custom) + state.customAlerts,
                auditLogs = listOf(
                    ActivityLogEntry(
                        id = "LOG-${UUID.randomUUID().toString().take(6)}",
                        timestamp = ts,
                        actorName = actor.name,
                        actorRole = actor.role.title,
                        action = "ISSUED_ADMIN_ALERT",
                        targetId = masjidId ?: "ALL_BRANCHES",
                        details = "[${severity.label}] $cleanTitle"
                    )
                ) + state.auditLogs,
                snackbarMessage = "Admin alert issued: $cleanTitle"
            )
        }
    }

    fun markAlertRead(alertId: String) {
        _uiState.update { state ->
            state.copy(
                alerts = state.alerts.map { if (it.id == alertId) it.copy(isRead = true) else it }
            )
        }
    }

    fun markAllAlertsRead() {
        _uiState.update { state ->
            state.copy(
                alerts = state.alerts.map { it.copy(isRead = true) },
                snackbarMessage = "All notifications marked as read."
            )
        }
    }

    fun dismissAlert(alertId: String) {
        _uiState.update { state ->
            state.copy(
                alerts = state.alerts.map { if (it.id == alertId) it.copy(isDismissed = true, isRead = true) else it }
            )
        }
    }

    fun pushActiveAlertsToOsTray(context: Context) {
        val state = _uiState.value
        if (!state.osNotificationsEnabled) {
            _uiState.update { it.copy(snackbarMessage = "Enable Android notifications first to send tray alerts.") }
            return
        }
        if (!MasjidNotificationHelper.hasNotificationPermission(context)) {
            _uiState.update { it.copy(snackbarMessage = "Notification permission is not granted on this device.") }
            return
        }
        val active = state.alerts.filter { !it.isDismissed }
        val sent = MasjidNotificationHelper.dispatchAlertBatch(context.applicationContext, active, maxCount = 5)
        _uiState.update {
            it.copy(
                snackbarMessage = if (sent > 0) {
                    "Dispatched $sent priority alert notification(s) to Android notification tray."
                } else {
                    "No unread priority alerts to push right now."
                }
            )
        }
    }
}
