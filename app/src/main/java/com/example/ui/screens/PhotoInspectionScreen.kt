package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SampleDataRepository
import com.example.localization.LocalAppStrings
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import java.io.File

private data class PendingPhotoDraft(
    val slot: PhotoSlot,
    val uri: Uri,
    val capturedAt: String,
    val gpsCoordinates: String,
    val sourceLabel: String
)

@Composable
fun PhotoInspectionScreen(
    user: DemoUser,
    masjid: MasjidBranch,
    allMasjids: List<MasjidBranch>,
    photoSubmissions: List<MonthlyPhotoSubmission>,
    selectedMonth: String,
    isUploadingPhoto: Boolean = false,
    uploadingSlotLabel: String? = null,
    isCloudConnected: Boolean = false,
    onSelectBranch: (String) -> Unit,
    onSelectMonth: (String) -> Unit,
    onUploadPhoto: (
        masjidId: String,
        monthKey: String,
        slot: PhotoSlot,
        uri: String,
        gps: String,
        description: String,
        capturedAt: String
    ) -> Unit,
    onReviewSubmission: (masjidId: String, monthKey: String, status: InspectionStatus, comment: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    val currentSub = remember(photoSubmissions, masjid.masjidId, selectedMonth) {
        photoSubmissions.firstOrNull { it.masjidId == masjid.masjidId && it.monthKey == selectedMonth }
    }

    var activeSlot by remember { mutableStateOf<PhotoSlot?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingDraft by remember { mutableStateOf<PendingPhotoDraft?>(null) }
    var draftDescription by remember { mutableStateOf("") }
    var draftDescriptionError by remember { mutableStateOf<String?>(null) }
    var cameraPermissionDeniedSlot by remember { mutableStateOf<PhotoSlot?>(null) }
    var duplicateSlotConfirm by remember { mutableStateOf<Pair<PhotoSlot, Boolean>?>(null) }
    var compareRecord by remember { mutableStateOf<PhotoRecord?>(null) }
    var inspectorNote by remember(currentSub?.id) { mutableStateOf(currentSub?.inspectorComment ?: "") }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slot = activeSlot
        if (uri != null && slot != null) {
            pendingDraft = PendingPhotoDraft(
                slot = slot,
                uri = uri,
                capturedAt = SampleDataRepository.currentTimestamp(),
                gpsCoordinates = "${masjid.latitude}, ${masjid.longitude} (Branch Geo-ref)",
                sourceLabel = "Gallery Selection"
            )
            draftDescription = ""
            draftDescriptionError = null
        }
        activeSlot = null
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val slot = activeSlot
        val uri = pendingCameraUri
        if (success && slot != null && uri != null) {
            pendingDraft = PendingPhotoDraft(
                slot = slot,
                uri = uri,
                capturedAt = SampleDataRepository.currentTimestamp(),
                gpsCoordinates = "${masjid.latitude}, ${masjid.longitude} (Camera Geo-ref)",
                sourceLabel = "Device Camera"
            )
            draftDescription = ""
            draftDescriptionError = null
        }
        activeSlot = null
        pendingCameraUri = null
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val slot = activeSlot
        if (granted && slot != null) {
            cameraPermissionDeniedSlot = null
            val uri = createTempPhotoUri(context, masjid.masjidId, slot.name)
            if (uri != null) {
                pendingCameraUri = uri
                runCatching { cameraLauncher.launch(uri) }.onFailure {
                    pendingCameraUri = null
                    activeSlot = null
                }
            } else {
                activeSlot = null
            }
        } else {
            cameraPermissionDeniedSlot = slot
            activeSlot = null
        }
    }

    fun launchCapture(slot: PhotoSlot, useCamera: Boolean) {
        activeSlot = slot
        cameraPermissionDeniedSlot = null
        if (useCamera) {
            val hasCameraPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (hasCameraPermission) {
                val uri = createTempPhotoUri(context, masjid.masjidId, slot.name)
                if (uri != null) {
                    pendingCameraUri = uri
                    runCatching { cameraLauncher.launch(uri) }.onFailure {
                        pendingCameraUri = null
                        activeSlot = null
                    }
                } else {
                    activeSlot = null
                }
            } else {
                runCatching { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }.onFailure {
                    activeSlot = null
                }
            }
        } else {
            runCatching {
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }.onFailure {
                activeSlot = null
            }
        }
    }

    fun requestSlotUpload(slot: PhotoSlot, useCamera: Boolean) {
        val alreadyExists = currentSub?.records?.containsKey(slot) == true
        if (alreadyExists) {
            duplicateSlotConfirm = slot to useCamera
        } else {
            launchCapture(slot, useCamera)
        }
    }

    val mandatorySlots = PhotoSlot.entries.filter { it.isMandatory }
    val additionalSlots = PhotoSlot.entries.filter { !it.isMandatory }
    val mandatoryUploaded = mandatorySlots.count { currentSub?.records?.containsKey(it) == true }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { DemoPrototypeBanner() }

        if (isUploadingPhoto) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("photo_upload_progress_card"),
                    colors = CardDefaults.cardColors(containerColor = Emerald50),
                    border = BorderStroke(1.dp, Emerald600)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = Emerald800
                            )
                            Text(
                                text = "Uploading ${uploadingSlotLabel ?: "photo"} to Firebase Storage...",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Emerald900
                            )
                        }
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = Emerald700,
                            trackColor = Emerald100
                        )
                    }
                }
            }
        }

        if (cameraPermissionDeniedSlot != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("camera_permission_denied_banner"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NoPhotography,
                            contentDescription = "Camera permission required",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Camera permission is required to capture live inspection photos.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "You can allow Camera in Android Settings or select a photo from Gallery.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        TextButton(
                            onClick = {
                                val slot = cameraPermissionDeniedSlot
                                cameraPermissionDeniedSlot = null
                                if (slot != null) launchCapture(slot, useCamera = false)
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Gallery")
                        }
                    }
                }
            }
        }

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
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("photo_month_chip_$month")
                    )
                }
            }
        }

        item {
            EmeraldGradientHeaderCard(
                title = strings.monthlyPhotoInspection,
                subtitle = "${masjid.name} • $selectedMonth",
                badgeText = currentSub?.status?.label ?: InspectionStatus.PENDING.label
            ) {
                Text(
                    text = "Mandatory 4-Side Verification: $mandatoryUploaded / 4 captured",
                    style = MaterialTheme.typography.titleSmall,
                    color = Gold300
                )
                Text(
                    text = if (isCloudConnected) {
                        "Cloud Sync Active: Photos upload to Firebase Storage with timestamp & description"
                    } else {
                        "Local Mode: Sign in with Google to upload captured photos to Firebase Storage"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = PureWhite.copy(alpha = 0.9f)
                )
                if (!currentSub?.inspectorComment.isNullOrBlank()) {
                    Text(
                        text = "Inspector Note: ${currentSub?.inspectorComment}",
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite
                    )
                }
            }
        }

        item {
            SectionTitleRow(title = "${strings.mandatoryFourSides} (4)")
        }

        items(mandatorySlots, key = { it.name }) { slot ->
            PhotoSlotCard(
                slot = slot,
                record = currentSub?.records?.get(slot),
                isReadOnly = user.role.isReadOnly,
                onCameraClick = { requestSlotUpload(slot, true) },
                onGalleryClick = { requestSlotUpload(slot, false) },
                onCompareClick = { rec -> compareRecord = rec }
            )
        }

        item {
            SectionTitleRow(title = strings.additionalAreas)
        }

        items(additionalSlots, key = { it.name }) { slot ->
            PhotoSlotCard(
                slot = slot,
                record = currentSub?.records?.get(slot),
                isReadOnly = user.role.isReadOnly,
                onCameraClick = { requestSlotUpload(slot, true) },
                onGalleryClick = { requestSlotUpload(slot, false) },
                onCompareClick = { rec -> compareRecord = rec }
            )
        }

        if (user.role.canInspectPhotos) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, Gold500)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Inspector Verification Action",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = inspectorNote,
                            onValueChange = { inspectorNote = it },
                            label = { Text("Inspection remarks / Re-upload reason") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inspector_note_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onReviewSubmission(
                                        masjid.masjidId,
                                        selectedMonth,
                                        InspectionStatus.APPROVED,
                                        inspectorNote
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusApproved),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("inspector_approve_photos")
                            ) {
                                Text(strings.approve)
                            }
                            OutlinedButton(
                                onClick = {
                                    onReviewSubmission(
                                        masjid.masjidId,
                                        selectedMonth,
                                        InspectionStatus.REJECTED,
                                        inspectorNote.ifBlank { "Please re-upload clearer exterior photographs." }
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("inspector_reject_photos")
                            ) {
                                Text(strings.reject)
                            }
                        }
                    }
                }
            }
        }
    }

    // Captured Photo Review, Timestamp & Description Upload Dialog
    if (pendingDraft != null) {
        val draft = pendingDraft!!
        val quickTemplates = listOf(
            "Clean & well-maintained",
            "Minor repair required",
            "Safety & lighting verified"
        )
        AlertDialog(
            onDismissRequest = { pendingDraft = null },
            modifier = Modifier.testTag("photo_submission_dialog"),
            title = {
                Text(
                    text = "Upload ${draft.slot.label}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AsyncImage(
                        model = draft.uri,
                        contentDescription = "Captured preview for ${draft.slot.label}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = Emerald800
                                )
                                Text(
                                    text = "Timestamp: ${draft.capturedAt}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = Emerald800
                                )
                                Text(
                                    text = "${draft.sourceLabel} • ${draft.gpsCoordinates}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCloudConnected) Icons.Default.CloudUpload else Icons.Default.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = Emerald800
                                )
                                Text(
                                    text = if (isCloudConnected) {
                                        "Target: Firebase Storage + Firestore"
                                    } else {
                                        "Target: Local Prototype (sign in with Google for cloud)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = draftDescription,
                        onValueChange = {
                            draftDescription = it
                            if (draftDescriptionError != null) draftDescriptionError = null
                        },
                        label = { Text("Photo Description *") },
                        placeholder = { Text("Describe condition, cleanliness, or repairs needed") },
                        isError = draftDescriptionError != null,
                        supportingText = draftDescriptionError?.let { err -> { Text(err) } },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("photo_description_input")
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickTemplates.forEachIndexed { idx, preset ->
                            SuggestionChip(
                                onClick = {
                                    draftDescription = preset
                                    draftDescriptionError = null
                                },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("photo_desc_preset_$idx")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = draftDescription.trim()
                        if (trimmed.length < 3) {
                            draftDescriptionError = "Please enter at least 3 characters describing this photo."
                        } else {
                            onUploadPhoto(
                                masjid.masjidId,
                                selectedMonth,
                                draft.slot,
                                draft.uri.toString(),
                                draft.gpsCoordinates,
                                trimmed,
                                draft.capturedAt
                            )
                            pendingDraft = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("confirm_upload_photo_button")
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload Photo")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDraft = null },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("cancel_upload_photo_button")
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Duplicate Protection Dialog
    if (duplicateSlotConfirm != null) {
        val (slot, isCamera) = duplicateSlotConfirm!!
        AlertDialog(
            onDismissRequest = { duplicateSlotConfirm = null },
            title = { Text("Replace ${slot.label}?") },
            text = { Text(strings.duplicatePhotoWarning) },
            confirmButton = {
                Button(
                    onClick = {
                        duplicateSlotConfirm = null
                        launchCapture(slot, isCamera)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Replace Photo")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { duplicateSlotConfirm = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Side-by-side Previous Month Comparison Dialog
    if (compareRecord != null) {
        val rec = compareRecord!!
        AlertDialog(
            onDismissRequest = { compareRecord = null },
            title = { Text("${rec.slot.label} — ${strings.previousMonthCompare}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Current Month ($selectedMonth)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    PhotoThumbnail(
                        localUri = rec.localUriString ?: rec.storageDownloadUrl,
                        drawableRes = rec.sampleDrawableRes,
                        contentDescription = "Current month ${rec.slot.label}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    )
                    if (rec.note.isNotBlank()) {
                        Text(
                            text = "Description: ${rec.note}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text("Previous Month Reference", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Image(
                        painter = painterResource(id = rec.previousMonthDrawableRes ?: R.drawable.img_sample_front),
                        contentDescription = "Previous month ${rec.slot.label}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                    Text("Uploaded by: ${rec.uploadedBy} • ${rec.capturedAt}", style = MaterialTheme.typography.bodySmall)
                    Text("GPS: ${rec.gpsCoordinates}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { compareRecord = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun PhotoSlotCard(
    slot: PhotoSlot,
    record: PhotoRecord?,
    isReadOnly: Boolean,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onCompareClick: (PhotoRecord) -> Unit
) {
    val strings = LocalAppStrings.current
    val isSyncedToStorage = !record?.storageDownloadUrl.isNullOrBlank()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("photo_slot_card_${slot.name.lowercase()}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (record != null) StatusApproved.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        imageVector = if (record != null) Icons.Default.CheckCircle else Icons.Default.AddAPhoto,
                        contentDescription = null,
                        tint = if (record != null) StatusApproved else Gold600
                    )
                    Column {
                        Text(slot.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (slot.isMandatory) "Mandatory Exterior Side" else "Additional Facility Photo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                StatusBadge(
                    text = when {
                        isSyncedToStorage -> "Firebase Storage"
                        record != null -> "Uploaded"
                        else -> "Missing"
                    },
                    tone = if (record != null) BadgeTone.APPROVED else BadgeTone.PENDING
                )
            }

            if (record != null) {
                PhotoThumbnail(
                    localUri = record.localUriString ?: record.storageDownloadUrl,
                    drawableRes = record.sampleDrawableRes,
                    contentDescription = slot.label,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                )
                if (record.note.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = record.note,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Text(
                    text = "Captured: ${record.capturedAt} • By: ${record.uploadedBy}\nGPS: ${record.gpsCoordinates}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { onCompareClick(record) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("compare_photo_${slot.name.lowercase()}")
                ) {
                    Icon(Icons.Default.Compare, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.previousMonthCompare)
                }
            }

            if (!isReadOnly) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onCameraClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("camera_photo_${slot.name.lowercase()}")
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.captureCamera)
                    }
                    OutlinedButton(
                        onClick = onGalleryClick,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("gallery_photo_${slot.name.lowercase()}")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.pickGallery)
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoThumbnail(
    localUri: String?,
    drawableRes: Int?,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    if (localUri != null) {
        AsyncImage(
            model = localUri,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(MaterialTheme.shapes.medium)
        )
    } else {
        Image(
            painter = painterResource(id = drawableRes ?: R.drawable.img_sample_front),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(MaterialTheme.shapes.medium)
        )
    }
}

private fun createTempPhotoUri(context: Context, masjidId: String, slotName: String): Uri? {
    return runCatching {
        val dir = File(context.cacheDir, "photos")
        if (!dir.exists()) dir.mkdirs()
        val safeId = masjidId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val file = File(dir, "${safeId}_${slotName}_${System.currentTimeMillis()}.jpg")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()
}
