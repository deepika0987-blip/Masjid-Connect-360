package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.model.MasjidBranch
import com.example.model.MasjidBranchType
import com.example.model.RegistrationStatus
import com.example.ui.theme.*
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdate
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

object MasjidMapActionHelpers {
    fun sanitizePhoneForDial(rawPhone: String): String {
        val trimmed = rawPhone.trim()
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return if (hasPlus) "+$digits" else digits
    }

    fun buildDialUri(rawPhone: String): Uri? {
        val clean = sanitizePhoneForDial(rawPhone)
        return if (clean.length >= 3) Uri.parse("tel:$clean") else null
    }

    fun buildNavigationUri(masjid: MasjidBranch): Uri {
        val label = Uri.encode("${masjid.name}, ${masjid.city}")
        return Uri.parse("geo:${masjid.latitude},${masjid.longitude}?q=${masjid.latitude},${masjid.longitude}($label)")
    }

    fun buildWebMapsFallbackUri(masjid: MasjidBranch): Uri {
        return Uri.parse("https://www.google.com/maps/search/?api=1&query=${masjid.latitude},${masjid.longitude}")
    }

    fun buildShareLocationSummary(masjid: MasjidBranch): String {
        return buildString {
            append("${masjid.name} (${masjid.branchType.label})\n")
            append("Address: ${masjid.address}, ${masjid.city}, ${masjid.district}, ${masjid.state}, ${masjid.country} - ${masjid.pinCode}\n")
            append("Contact: ${masjid.imamName} (${masjid.imamPhone})\n")
            append("Google Maps: https://www.google.com/maps/search/?api=1&query=${masjid.latitude},${masjid.longitude}")
        }
    }

    fun launchNavigation(context: Context, masjid: MasjidBranch) {
        val geoIntent = Intent(Intent.ACTION_VIEW, buildNavigationUri(masjid))
        val launched = runCatching { context.startActivity(geoIntent); true }.getOrDefault(false)
        if (!launched) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, buildWebMapsFallbackUri(masjid)))
            }
        }
    }

    fun launchDialer(context: Context, rawPhone: String) {
        val uri = buildDialUri(rawPhone) ?: Uri.parse("tel:")
        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, uri)) }
    }

    fun launchShareMasjid(context: Context, masjid: MasjidBranch) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${masjid.name} — Location & Contact")
            putExtra(Intent.EXTRA_TEXT, buildShareLocationSummary(masjid))
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Share ${masjid.name}"))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MasjidPinDetailsBottomSheet(
    masjid: MasjidBranch,
    distanceLabel: String? = null,
    onDismiss: () -> Unit,
    onFocusPin: (() -> Unit)? = null,
    onSetActiveBranch: (() -> Unit)? = null,
    onOpenFullDetails: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("masjid_pin_bottom_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Identity Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = masjid.heroDrawableRes ?: R.drawable.img_sample_front),
                    contentDescription = masjid.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(
                            text = masjid.branchType.shortLabel,
                            tone = BadgeTone.INFO
                        )
                        StatusBadge(
                            text = masjid.status.label,
                            tone = when (masjid.status) {
                                RegistrationStatus.APPROVED -> BadgeTone.APPROVED
                                RegistrationStatus.PENDING_HQ -> BadgeTone.PENDING
                                RegistrationStatus.NEEDS_CORRECTION -> BadgeTone.REJECTED
                            }
                        )
                    }
                    Text(
                        text = masjid.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("pin_sheet_masjid_name")
                    )
                    Text(
                        text = buildString {
                            append(masjid.masjidId)
                            if (distanceLabel != null) append(" • $distanceLabel")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Gold600,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Address & Contact Info Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = "Address",
                            tint = Emerald800,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Address",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${masjid.address}, ${masjid.city}, ${masjid.district}, ${masjid.state}, ${masjid.country} - ${masjid.pinCode}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.testTag("pin_sheet_masjid_address")
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "GPS: %.4f, %.4f",
                                    masjid.latitude,
                                    masjid.longitude
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = Emerald800
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = "Contact",
                            tint = Emerald800,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Primary Contact (Imam & Committee)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${masjid.imamName} • ${masjid.imamPhone}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.testTag("pin_sheet_masjid_contact")
                            )
                            Text(
                                text = "Chairman: ${masjid.chairmanName} • Capacity: ${masjid.prayerHallCapacity} musallis",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Quick Actions: Navigation, Contact (Call), Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { MasjidMapActionHelpers.launchNavigation(context, masjid) },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald800, contentColor = PureWhite),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("pin_sheet_navigate_button")
                ) {
                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Navigate", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FilledTonalButton(
                    onClick = { MasjidMapActionHelpers.launchDialer(context, masjid.imamPhone) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("pin_sheet_call_button")
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { MasjidMapActionHelpers.launchShareMasjid(context, masjid) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("pin_sheet_share_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Secondary Management Actions
            if (onFocusPin != null || onSetActiveBranch != null || onOpenFullDetails != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onFocusPin != null) {
                        OutlinedButton(
                            onClick = {
                                onFocusPin()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("pin_sheet_focus_button")
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Focus Pin", maxLines = 1)
                        }
                    }
                    if (onOpenFullDetails != null) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenFullDetails()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("pin_sheet_full_details_button")
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Full Profile", maxLines = 1)
                        }
                    }
                }
                if (onSetActiveBranch != null) {
                    TextButton(
                        onClick = {
                            onSetActiveBranch()
                            onDismiss()
                        },
                        modifier = Modifier
                            .align(Alignment.End)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("pin_sheet_set_active_button")
                    ) {
                        Icon(Icons.Default.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Use ${masjid.masjidId} as Active Branch")
                    }
                }
            }
        }
    }
}

fun hasConfiguredMapsApiKey(): Boolean {
    val key = BuildConfig.MAPS_API_KEY
    return key.isNotBlank() && key != "YOUR_GOOGLE_MAPS_API_KEY"
}

@Composable
fun rememberGoogleMapsSdkReady(): Boolean {
    val context = LocalContext.current
    val hasKey = remember { hasConfiguredMapsApiKey() }
    val playServicesOk = remember(context) {
        runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        }.getOrDefault(false)
    }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(hasKey, playServicesOk) {
        if (hasKey && playServicesOk) {
            runCatching {
                MapsInitializer.initialize(context.applicationContext, MapsInitializer.Renderer.LATEST) {
                    initialized = true
                }
            }.onFailure {
                runCatching {
                    MapsInitializer.initialize(context.applicationContext)
                    initialized = true
                }
            }
        }
    }
    return hasKey && playServicesOk && initialized
}

fun canAttemptLiveGoogleMap(context: Context): Boolean {
    if (!hasConfiguredMapsApiKey()) return false
    return runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }.getOrDefault(false)
}

fun safeDefaultMarker(hue: Float, mapsSdkReady: Boolean): BitmapDescriptor? {
    if (!mapsSdkReady) return null
    return runCatching { BitmapDescriptorFactory.defaultMarker(hue) }.getOrNull()
}

suspend fun safeAnimateCamera(
    cameraPositionState: CameraPositionState,
    buildUpdate: () -> CameraUpdate
) {
    runCatching {
        cameraPositionState.animate(buildUpdate())
    }
}

@Composable
fun InteractiveMasjidGeoFallbackMap(
    masjids: List<MasjidBranch>,
    focusedMasjidId: String?,
    onPinClicked: (MasjidBranch) -> Unit,
    modifier: Modifier = Modifier
) {
    val minLat = remember(masjids) {
        val rawMin = masjids.minOfOrNull { it.latitude } ?: 12.0
        val rawMax = masjids.maxOfOrNull { it.latitude } ?: 30.0
        val pad = ((rawMax - rawMin) * 0.25).coerceAtLeast(0.08)
        rawMin - pad
    }
    val maxLat = remember(masjids) {
        val rawMin = masjids.minOfOrNull { it.latitude } ?: 12.0
        val rawMax = masjids.maxOfOrNull { it.latitude } ?: 30.0
        val pad = ((rawMax - rawMin) * 0.25).coerceAtLeast(0.08)
        rawMax + pad
    }
    val minLng = remember(masjids) {
        val rawMin = masjids.minOfOrNull { it.longitude } ?: 72.0
        val rawMax = masjids.maxOfOrNull { it.longitude } ?: 85.0
        val pad = ((rawMax - rawMin) * 0.25).coerceAtLeast(0.08)
        rawMin - pad
    }
    val maxLng = remember(masjids) {
        val rawMin = masjids.minOfOrNull { it.longitude } ?: 72.0
        val rawMax = masjids.maxOfOrNull { it.longitude } ?: 85.0
        val pad = ((rawMax - rawMin) * 0.25).coerceAtLeast(0.08)
        rawMax + pad
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFEAF3EE))
    ) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val latSpan = (maxLat - minLat).coerceAtLeast(0.001)
        val lngSpan = (maxLng - minLng).coerceAtLeast(0.001)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridColor = Emerald800.copy(alpha = 0.12f)
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            for (i in 1..5) {
                val y = size.height * (i / 6f)
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f, pathEffect = dash)
                val x = size.width * (i / 6f)
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f, pathEffect = dash)
            }
        }

        masjids.forEach { branch ->
            val normX = ((branch.longitude - minLng) / lngSpan).toFloat().coerceIn(0.08f, 0.92f)
            val normY = (1f - ((branch.latitude - minLat) / latSpan).toFloat()).coerceIn(0.14f, 0.88f)
            val isSelected = branch.masjidId == focusedMasjidId
            val pinColor = when {
                isSelected -> Gold500
                branch.branchType == MasjidBranchType.CENTRAL_JAMA -> StatusApproved
                branch.branchType == MasjidBranchType.EIDGAH_COMPLEX -> Color(0xFF7B1FA2)
                branch.branchType == MasjidBranchType.MUSALLA -> StatusPending
                else -> Emerald700
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (normX * widthPx).roundToInt() - 46,
                            y = (normY * heightPx).roundToInt() - 36
                        )
                    }
                    .clickable { onPinClicked(branch) }
                    .testTag("fallback_pin_${branch.masjidId}")
            ) {
                Surface(
                    shape = CircleShape,
                    color = pinColor,
                    border = BorderStroke(2.dp, PureWhite),
                    shadowElevation = if (isSelected) 6.dp else 2.dp,
                    modifier = Modifier.size(if (isSelected) 36.dp else 30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Mosque,
                            contentDescription = branch.name,
                            tint = if (isSelected) Emerald900 else PureWhite,
                            modifier = Modifier.size(if (isSelected) 20.dp else 16.dp)
                        )
                    }
                }
                Surface(
                    color = if (isSelected) Emerald900 else PureWhite.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(8.dp),
                    shadowElevation = 2.dp
                ) {
                    Text(
                        text = branch.city.ifBlank { branch.name.take(12) },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Gold300 else Emerald900,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MapsApiKeyNoticeBanner(modifier: Modifier = Modifier) {
    if (!hasConfiguredMapsApiKey()) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = StatusInfoBg,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, StatusInfo.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Map, contentDescription = "Maps setup notice", tint = StatusInfo)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Interactive Offline Geo-Map Mode",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = StatusInfo
                    )
                    Text(
                        text = "Showing plotted Masjid pins & Turn-by-Turn Google Maps navigation. Add a MAPS_API_KEY secret to enable live satellite/vector map tiles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimaryLight
                    )
                }
            }
        }
    }
}

@Composable
fun MasjidBranchesGoogleMap(
    masjids: List<MasjidBranch>,
    selectedBranchId: String,
    onSelectBranch: (String) -> Unit,
    onOpenDetails: (MasjidBranch) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val useLiveGoogleMap = remember(context) { canAttemptLiveGoogleMap(context) }
    val mapsSdkReady = rememberGoogleMapsSdkReady()

    var mapType by remember { mutableStateOf(MapType.NORMAL) }
    var searchQuery by remember { mutableStateOf("") }
    var pinSheetMasjid by remember { mutableStateOf<MasjidBranch?>(null) }
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val visibleMasjids = remember(masjids, searchQuery) {
        val clean = searchQuery.trim().lowercase()
        if (clean.isEmpty()) masjids
        else masjids.filter { branch ->
            branch.name.lowercase().contains(clean) ||
                branch.city.lowercase().contains(clean) ||
                branch.pinCode.lowercase().contains(clean) ||
                branch.address.lowercase().contains(clean) ||
                branch.branchType.label.lowercase().contains(clean)
        }
    }

    val selectedMasjid = remember(visibleMasjids, selectedBranchId) {
        visibleMasjids.firstOrNull { it.masjidId == selectedBranchId } ?: visibleMasjids.firstOrNull()
    }

    val initialLatLng = remember(selectedMasjid) {
        selectedMasjid?.let { LatLng(it.latitude, it.longitude) } ?: LatLng(20.5937, 78.9629)
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialLatLng, if (masjids.size > 1) 5.2f else 14f)
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPermission = granted
        if (granted) {
            centerOnUserLocation(context) { latLng ->
                scope.launch {
                    cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(latLng, 13f))
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MapsApiKeyNoticeBanner()

        // Search UI Bar for Map View
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search pin by masjid name, city, PIN or type...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search map") },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("map_component_search_input")
        )

        // Map Type & Controls Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                MapType.NORMAL to "Standard",
                MapType.SATELLITE to "Satellite",
                MapType.HYBRID to "Hybrid",
                MapType.TERRAIN to "Terrain"
            ).forEach { (type, label) ->
                FilterChip(
                    selected = mapType == type,
                    onClick = { mapType = type },
                    label = { Text(label) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
            OutlinedButton(
                onClick = {
                    if (hasLocationPermission) {
                        centerOnUserLocation(context) { latLng ->
                            scope.launch {
                                cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(latLng, 13f))
                            }
                        }
                    } else {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("map_my_location_button")
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "Center on my location", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("My Area")
            }
        }

        // Interactive Map Canvas (Live Google Map when key & Play Services ready; safe Geo-Pin Canvas fallback otherwise)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .testTag("masjid_google_map"),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, Emerald800.copy(alpha = 0.45f))
        ) {
            if (useLiveGoogleMap) {
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState,
                    properties = MapProperties(
                        mapType = mapType,
                        isMyLocationEnabled = hasLocationPermission
                    ),
                    uiSettings = MapUiSettings(
                        zoomControlsEnabled = true,
                        compassEnabled = true,
                        myLocationButtonEnabled = false,
                        mapToolbarEnabled = true
                    )
                ) {
                    visibleMasjids.forEach { branch ->
                        val markerState = remember(branch.masjidId, branch.latitude, branch.longitude) {
                            MarkerState(position = LatLng(branch.latitude, branch.longitude))
                        }
                        val hue = when (branch.status) {
                            RegistrationStatus.APPROVED -> BitmapDescriptorFactory.HUE_GREEN
                            RegistrationStatus.PENDING_HQ -> BitmapDescriptorFactory.HUE_ORANGE
                            RegistrationStatus.NEEDS_CORRECTION -> BitmapDescriptorFactory.HUE_ROSE
                        }
                        Marker(
                            state = markerState,
                            title = branch.name,
                            snippet = "${branch.masjidId} • ${branch.status.label}",
                            icon = safeDefaultMarker(hue, mapsSdkReady),
                            onClick = {
                                onSelectBranch(branch.masjidId)
                                pinSheetMasjid = branch
                                scope.launch {
                                    safeAnimateCamera(cameraPositionState) {
                                        CameraUpdateFactory.newLatLngZoom(
                                            LatLng(branch.latitude, branch.longitude),
                                            14.8f
                                        )
                                    }
                                }
                                true
                            }
                        )
                    }
                }
            } else {
                InteractiveMasjidGeoFallbackMap(
                    masjids = visibleMasjids,
                    focusedMasjidId = selectedMasjid?.masjidId,
                    onPinClicked = { branch ->
                        onSelectBranch(branch.masjidId)
                        pinSheetMasjid = branch
                    }
                )
            }
        }

        // Pin Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusBadge("Approved", BadgeTone.APPROVED)
            StatusBadge("Pending HQ", BadgeTone.PENDING)
            StatusBadge("Clarification", BadgeTone.REJECTED)
        }

        // Selected Branch Quick Card below map
        if (selectedMasjid != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, Emerald700)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(selectedMasjid.masjidId, style = MaterialTheme.typography.labelMedium, color = Gold600, fontWeight = FontWeight.Bold)
                            Text(selectedMasjid.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${selectedMasjid.address}, ${selectedMasjid.city}, ${selectedMasjid.state}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "GPS: ${selectedMasjid.latitude}, ${selectedMasjid.longitude}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        StatusBadge(
                            text = selectedMasjid.status.label,
                            tone = when (selectedMasjid.status) {
                                RegistrationStatus.APPROVED -> BadgeTone.APPROVED
                                RegistrationStatus.PENDING_HQ -> BadgeTone.PENDING
                                RegistrationStatus.NEEDS_CORRECTION -> BadgeTone.REJECTED
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    cameraPositionState.animate(
                                        CameraUpdateFactory.newLatLngZoom(
                                            LatLng(selectedMasjid.latitude, selectedMasjid.longitude),
                                            15f
                                        )
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Focus Pin", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onOpenDetails(selectedMasjid) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Details", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { pinSheetMasjid = selectedMasjid },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Actions", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (pinSheetMasjid != null) {
        val activeSheetBranch = pinSheetMasjid!!
        MasjidPinDetailsBottomSheet(
            masjid = activeSheetBranch,
            onDismiss = { pinSheetMasjid = null },
            onFocusPin = {
                scope.launch {
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngZoom(
                            LatLng(activeSheetBranch.latitude, activeSheetBranch.longitude),
                            15.5f
                        )
                    )
                }
            },
            onSetActiveBranch = { onSelectBranch(activeSheetBranch.masjidId) },
            onOpenFullDetails = { onOpenDetails(activeSheetBranch) }
        )
    }
}

@Composable
fun MasjidLocationPickerMap(
    latitude: Double,
    longitude: Double,
    onLocationSelected: (Double, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val useLiveGoogleMap = remember(context) { canAttemptLiveGoogleMap(context) }
    val pinLatLng = LatLng(latitude, longitude)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(pinLatLng, 14f)
    }
    val markerState = remember(latitude, longitude) { MarkerState(position = pinLatLng) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            centerOnUserLocation(context) { latLng ->
                onLocationSelected(latLng.latitude, latLng.longitude)
                scope.launch {
                    safeAnimateCamera(cameraPositionState) {
                        CameraUpdateFactory.newLatLngZoom(latLng, 15f)
                    }
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tap map to set Masjid GPS Pin",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        centerOnUserLocation(context) { latLng ->
                            onLocationSelected(latLng.latitude, latLng.longitude)
                            scope.launch {
                                safeAnimateCamera(cameraPositionState) {
                                    CameraUpdateFactory.newLatLngZoom(latLng, 15f)
                                }
                            }
                        }
                    } else {
                        permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                },
                modifier = Modifier.testTag("picker_my_gps_button")
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Use Device Area")
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(MaterialTheme.shapes.medium)
        ) {
            if (useLiveGoogleMap) {
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState,
                    uiSettings = MapUiSettings(zoomControlsEnabled = true),
                    onMapClick = { tapped ->
                        onLocationSelected(
                            (tapped.latitude * 10000).toInt() / 10000.0,
                            (tapped.longitude * 10000).toInt() / 10000.0
                        )
                    }
                ) {
                    Marker(
                        state = markerState,
                        title = "New Masjid Location",
                        snippet = "$latitude, $longitude"
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFEAF3EE))
                        .pointerInput(latitude, longitude) {
                            detectTapGestures { offset ->
                                val dx = ((offset.x / size.width.coerceAtLeast(1)) - 0.5f) * 0.05
                                val dy = (0.5f - (offset.y / size.height.coerceAtLeast(1))) * 0.05
                                val newLat = ((latitude + dy).coerceIn(-89.9, 89.9) * 10000).toInt() / 10000.0
                                val newLng = ((longitude + dx).coerceIn(-179.9, 179.9) * 10000).toInt() / 10000.0
                                onLocationSelected(newLat, newLng)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = "Selected GPS Pin",
                            tint = Emerald800,
                            modifier = Modifier.size(34.dp)
                        )
                        Surface(
                            color = Emerald900,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "GPS Pin: %.4f, %.4f", latitude, longitude),
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold300,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "Tap anywhere here or edit Lat/Lng fields below",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald800
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun centerOnUserLocation(context: Context, onLocated: (LatLng) -> Unit) {
    runCatching {
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                onLocated(LatLng(loc.latitude, loc.longitude))
            }
        }
    }
}
