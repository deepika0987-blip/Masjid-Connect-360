package com.example.data

import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class UploadedPhotoAsset(
    val storagePath: String,
    val downloadUrl: String
)

object PhotoStorageUploader {
    private const val TAG = "PhotoStorageUploader"

    suspend fun uploadInspectionPhoto(
        localUri: Uri,
        masjidId: String,
        monthKey: String,
        slotName: String,
        capturedAtText: String,
        description: String,
        uploadedBy: String
    ): Result<UploadedPhotoAsset> {
        return try {
            val safeMasjid = masjidId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val safeMonth = monthKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val safeSlot = slotName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val fileName = "${safeSlot}_${System.currentTimeMillis()}.jpg"
            val path = "inspections/$safeMasjid/$safeMonth/$fileName"

            val storageRef = Firebase.storage.reference.child(path)
            val metadata = storageMetadata {
                contentType = "image/jpeg"
                setCustomMetadata("masjidId", masjidId)
                setCustomMetadata("monthKey", monthKey)
                setCustomMetadata("slotName", slotName)
                setCustomMetadata("capturedAt", capturedAtText)
                setCustomMetadata("description", description.take(500))
                setCustomMetadata("uploadedBy", uploadedBy.take(100))
            }

            storageRef.putFile(localUri, metadata).await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            Result.success(UploadedPhotoAsset(storagePath = path, downloadUrl = downloadUrl))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Firebase Storage upload failed: ${e.message}", e)
            Result.failure(e)
        }
    }
}
