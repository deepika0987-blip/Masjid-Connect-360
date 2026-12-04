package com.example.data

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val preferredLanguage: String = "en",
    val district: String = "Central HQ",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MasjidRegistrationDoc(
    @DocumentId val id: String = "",
    val masjidCode: String = "",
    val masjidName: String = "",
    val address: String = "",
    val stateName: String = "",
    val country: String = "India",
    val district: String = "",
    val city: String = "",
    val pinCode: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val imamName: String = "",
    val prayerHallCapacity: Long = 0L,
    val status: String = "PENDING_HQ",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PhotoInspectionDoc(
    @DocumentId val id: String = "",
    val masjidId: String = "",
    val monthKey: String = "",
    val slotName: String = "",
    val description: String = "",
    val capturedAtText: String = "",
    val gpsCoordinates: String = "",
    val storagePath: String? = null,
    val downloadUrl: String? = null,
    val uploadedBy: String = "",
    val status: String = "SUBMITTED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseThresholdRuleDoc(
    @DocumentId val id: String = "",
    val scopeKey: String = "HQ_ALL",
    val monthlyLimitInr: Double = 55000.0,
    val warningRatio: Double = 0.80,
    val includePendingBills: Boolean = true,
    val enabled: Boolean = true,
    val updatedBy: String = "Admin",
    val updatedAtText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentObligationDoc(
    @DocumentId val id: String = "",
    val masjidId: String = "",
    val title: String = "",
    val categoryName: String = "OTHER",
    val vendorOrPayee: String = "",
    val amountInr: Double = 0.0,
    val dueDate: String = "",
    val reminderDaysBefore: Long = 3L,
    val critical: Boolean = true,
    val paid: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExportHistoryDoc(
    @DocumentId val id: String = "",
    val fileName: String = "",
    val formatLabel: String = "PDF",
    val mimeType: String = "application/pdf",
    val masjidId: String = "",
    val scopeTitle: String = "",
    val monthKey: String = "",
    val consolidated: Boolean = false,
    val exportedByName: String = "",
    val exportedByRole: String = "",
    val exportedAtText: String = "",
    val fileSizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class FirestoreUserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    suspend fun syncUserProfileOnSignIn(
        userId: String,
        displayName: String,
        email: String?,
        preferredLanguage: String,
        district: String
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user profile write." }
            val safeName = displayName.trim().ifBlank { "Masjid Member" }.take(100)
            val safeLang = if (preferredLanguage in setOf("en", "ar", "ur", "hi", "zh", "ru")) preferredLanguage else "en"
            val safeDistrict = district.trim().ifBlank { "Central HQ" }.take(100)
            val safeEmail = email?.trim()?.takeIf { it.isNotEmpty() }?.take(160)

            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "preferredLanguage" to safeLang,
                    "district" to safeDistrict,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeEmail != null) {
                    updates["email"] = safeEmail
                }
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "preferredLanguage" to safeLang,
                    "district" to safeDistrict,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeEmail != null) {
                    payload["email"] = safeEmail
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(
        userId: String,
        preferredLanguage: String
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            if (uid != userId) return Result.success(Unit)
            val safeLang = if (preferredLanguage in setOf("en", "ar", "ur", "hi", "zh", "ru")) preferredLanguage else "en"
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "preferredLanguage" to safeLang,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserRegistrations(userId: String): Flow<List<MasjidRegistrationDoc>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/registrations"
        emitAll(
            db.collection("users").document(userId).collection("registrations")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MasjidRegistrationDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitMasjidRegistration(
        userId: String,
        masjidCode: String,
        masjidName: String,
        address: String,
        stateName: String,
        country: String = "India",
        district: String,
        city: String,
        pinCode: String,
        latitude: Double,
        longitude: Double,
        imamName: String,
        prayerHallCapacity: Int
    ): Result<String> {
        var docPath = "users/$userId/registrations"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }

            val cleanCode = masjidCode.trim().take(40)
            val cleanName = masjidName.trim().take(140)
            val cleanAddress = address.trim().take(260)
            val cleanState = stateName.trim().ifBlank { "Maharashtra" }.take(80)
            val cleanCountry = country.trim().ifBlank { "India" }.take(80)
            val cleanDistrict = district.trim().ifBlank { "Pune" }.take(80)
            val cleanCity = city.trim().ifBlank { cleanDistrict }.take(80)
            val cleanPin = pinCode.trim().ifBlank { "411001" }.take(16)
            val cleanImam = imamName.trim().ifBlank { "Assigned Imam" }.take(100)
            val safeCap = prayerHallCapacity.coerceIn(1, 500000).toLong()
            val safeLat = latitude.coerceIn(-90.0, 90.0)
            val safeLng = longitude.coerceIn(-180.0, 180.0)

            require(cleanCode.length >= 3) { "Masjid code must be at least 3 characters." }
            require(cleanName.length >= 2) { "Masjid name must be at least 2 characters." }
            require(cleanAddress.length >= 3) { "Address must be at least 3 characters." }

            val docRef = db.collection("users").document(uid).collection("registrations").document()
            docPath = docRef.path
            val payload = mapOf<String, Any>(
                "masjidCode" to cleanCode,
                "masjidName" to cleanName,
                "address" to cleanAddress,
                "stateName" to cleanState,
                "country" to cleanCountry,
                "district" to cleanDistrict,
                "city" to cleanCity,
                "pinCode" to cleanPin,
                "latitude" to safeLat,
                "longitude" to safeLng,
                "imamName" to cleanImam,
                "prayerHallCapacity" to safeCap,
                "status" to "PENDING_HQ",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observePhotoInspections(userId: String): Flow<List<PhotoInspectionDoc>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/photoInspections"
        emitAll(
            db.collection("users").document(userId).collection("photoInspections")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PhotoInspectionDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePhotoInspection(
        userId: String,
        masjidId: String,
        monthKey: String,
        slotName: String,
        description: String,
        capturedAtText: String,
        gpsCoordinates: String,
        storagePath: String?,
        downloadUrl: String?,
        uploadedBy: String,
        status: String = "SUBMITTED"
    ): Result<String> {
        val safeMasjid = masjidId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
        val safeMonth = monthKey.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(16)
        val safeSlot = slotName.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(30)
        val docId = "${safeMasjid}_${safeMonth}_${safeSlot}".take(128)
        val docRef = db.collection("users").document(userId)
            .collection("photoInspections").document(docId)
        val docPath = docRef.path

        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user photo inspection write." }

            val cleanDesc = description.trim().ifBlank { "Inspection photo submitted" }.take(500)
            val cleanCapturedAt = capturedAtText.trim().ifBlank { "2026-11-01 00:00:00" }.take(40)
            val cleanGps = gpsCoordinates.trim().ifBlank { "Location not captured" }.take(120)
            val cleanUploader = uploadedBy.trim().ifBlank { "Masjid Manager" }.take(100)
            val cleanStatus = if (status in setOf("PENDING", "SUBMITTED")) status else "SUBMITTED"
            val cleanStoragePath = storagePath?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
            val cleanDownloadUrl = downloadUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(1000)

            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "description" to cleanDesc,
                    "capturedAtText" to cleanCapturedAt,
                    "gpsCoordinates" to cleanGps,
                    "uploadedBy" to cleanUploader,
                    "status" to cleanStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanStoragePath != null) updates["storagePath"] = cleanStoragePath
                if (cleanDownloadUrl != null) updates["downloadUrl"] = cleanDownloadUrl
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "masjidId" to safeMasjid,
                    "monthKey" to safeMonth,
                    "slotName" to safeSlot,
                    "description" to cleanDesc,
                    "capturedAtText" to cleanCapturedAt,
                    "gpsCoordinates" to cleanGps,
                    "uploadedBy" to cleanUploader,
                    "status" to cleanStatus,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanStoragePath != null) payload["storagePath"] = cleanStoragePath
                if (cleanDownloadUrl != null) payload["downloadUrl"] = cleanDownloadUrl
                docRef.set(payload).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeExpenseThresholds(userId: String): Flow<List<ExpenseThresholdRuleDoc>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/expenseThresholds"
        emitAll(
            db.collection("users").document(userId).collection("expenseThresholds")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExpenseThresholdRuleDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveExpenseThresholdRule(
        userId: String,
        ruleId: String,
        scopeKey: String,
        monthlyLimitInr: Double,
        warningRatio: Double,
        includePendingBills: Boolean,
        enabled: Boolean,
        updatedBy: String,
        updatedAtText: String
    ): Result<String> {
        val safeDocId = ruleId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val docRef = db.collection("users").document(userId)
            .collection("expenseThresholds").document(safeDocId)
        val docPath = docRef.path

        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user threshold write." }

            val safeScope = scopeKey.trim().ifBlank { "HQ_ALL" }.take(40)
            val safeLimit = monthlyLimitInr.coerceIn(0.0, 100_000_000.0)
            val safeRatio = warningRatio.coerceIn(0.1, 1.0)
            val safeUpdatedBy = updatedBy.trim().ifBlank { "Admin" }.take(100)
            val safeUpdatedAt = updatedAtText.trim().ifBlank { "2026-11-28 00:00" }.take(40)

            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mapOf<String, Any>(
                    "monthlyLimitInr" to safeLimit,
                    "warningRatio" to safeRatio,
                    "includePendingBills" to includePendingBills,
                    "enabled" to enabled,
                    "updatedBy" to safeUpdatedBy,
                    "updatedAtText" to safeUpdatedAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            } else {
                val payload = mapOf<String, Any>(
                    "scopeKey" to safeScope,
                    "monthlyLimitInr" to safeLimit,
                    "warningRatio" to safeRatio,
                    "includePendingBills" to includePendingBills,
                    "enabled" to enabled,
                    "updatedBy" to safeUpdatedBy,
                    "updatedAtText" to safeUpdatedAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(safeDocId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observePaymentObligations(userId: String): Flow<List<PaymentObligationDoc>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/paymentObligations"
        emitAll(
            db.collection("users").document(userId).collection("paymentObligations")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaymentObligationDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePaymentObligation(
        userId: String,
        obligationId: String,
        masjidId: String,
        title: String,
        categoryName: String,
        vendorOrPayee: String,
        amountInr: Double,
        dueDate: String,
        reminderDaysBefore: Int,
        critical: Boolean,
        paid: Boolean,
        notes: String
    ): Result<String> {
        val safeDocId = obligationId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val docRef = db.collection("users").document(userId)
            .collection("paymentObligations").document(safeDocId)
        val docPath = docRef.path

        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user obligation write." }

            val safeMasjid = masjidId.trim().take(40)
            val safeTitle = title.trim().take(140)
            val safeCat = categoryName.trim().ifBlank { "OTHER" }.take(40)
            val safeVendor = vendorOrPayee.trim().ifBlank { "Vendor" }.take(120)
            val safeAmount = amountInr.coerceIn(0.0, 100_000_000.0)
            val safeDueDate = dueDate.trim().ifBlank { "2026-12-01" }.take(16)
            val safeLeadDays = reminderDaysBefore.coerceIn(0, 60)
            val safeNotes = notes.trim().take(500)

            require(safeMasjid.length >= 3) { "Masjid ID must be at least 3 characters." }
            require(safeTitle.length >= 2) { "Title must be at least 2 characters." }

            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mapOf<String, Any>(
                    "title" to safeTitle,
                    "categoryName" to safeCat,
                    "vendorOrPayee" to safeVendor,
                    "amountInr" to safeAmount,
                    "dueDate" to safeDueDate,
                    "reminderDaysBefore" to safeLeadDays,
                    "critical" to critical,
                    "paid" to paid,
                    "notes" to safeNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            } else {
                val payload = mapOf<String, Any>(
                    "masjidId" to safeMasjid,
                    "title" to safeTitle,
                    "categoryName" to safeCat,
                    "vendorOrPayee" to safeVendor,
                    "amountInr" to safeAmount,
                    "dueDate" to safeDueDate,
                    "reminderDaysBefore" to safeLeadDays,
                    "critical" to critical,
                    "paid" to paid,
                    "notes" to safeNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(safeDocId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeExportHistory(userId: String): Flow<List<ExportHistoryDoc>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/exportHistory"
        emitAll(
            db.collection("users").document(userId).collection("exportHistory")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExportHistoryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveExportHistoryLog(
        userId: String,
        exportId: String,
        fileName: String,
        formatLabel: String,
        mimeType: String,
        masjidId: String,
        scopeTitle: String,
        monthKey: String,
        consolidated: Boolean,
        exportedByName: String,
        exportedByRole: String,
        exportedAtText: String,
        fileSizeBytes: Long
    ): Result<String> {
        val safeDocId = exportId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val docRef = db.collection("users").document(userId)
            .collection("exportHistory").document(safeDocId)
        val docPath = docRef.path

        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user export log write." }

            val payload = mapOf<String, Any>(
                "fileName" to fileName.trim().ifBlank { "report.pdf" }.take(160),
                "formatLabel" to formatLabel.trim().ifBlank { "PDF" }.take(40),
                "mimeType" to mimeType.trim().ifBlank { "application/pdf" }.take(120),
                "masjidId" to masjidId.trim().ifBlank { "HQ_ALL" }.take(40),
                "scopeTitle" to scopeTitle.trim().ifBlank { "Masjid Report" }.take(160),
                "monthKey" to monthKey.trim().ifBlank { "2026-11" }.take(16),
                "consolidated" to consolidated,
                "exportedByName" to exportedByName.trim().ifBlank { "Admin" }.take(100),
                "exportedByRole" to exportedByRole.trim().ifBlank { "Administrator" }.take(100),
                "exportedAtText" to exportedAtText.trim().ifBlank { "2026-11-29 00:00" }.take(40),
                "fileSizeBytes" to fileSizeBytes.coerceIn(0L, 100_000_000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(safeDocId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
