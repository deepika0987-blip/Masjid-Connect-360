package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.SampleDataRepository
import com.example.localization.LocalAppStrings
import com.example.model.MasjidBranch
import com.example.model.MasjidBranchType
import com.example.model.RegistrationStatus
import com.example.ui.components.BadgeTone
import com.example.ui.components.InteractiveMasjidGeoFallbackMap
import com.example.ui.components.MapsApiKeyNoticeBanner
import com.example.ui.components.MasjidMapActionHelpers
import com.example.ui.components.MasjidPinDetailsBottomSheet
import com.example.ui.components.StatusBadge
import com.example.ui.components.canAttemptLiveGoogleMap
import com.example.ui.components.rememberGoogleMapsSdkReady
import com.example.ui.components.safeAnimateCamera
import com.example.ui.components.safeDefaultMarker
import com.example.ui.theme.*
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.*

object MasjidLocatorFilterEngine {

    fun availableCities(masjids: List<MasjidBranch>): List<String> {
        return masjids
            .map { it.city.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()
    }

    fun filterMasjids(
        masjids: List<MasjidBranch>,
        searchQuery: String = "",
        selectedCity: String? = null,
        selectedBranchType: MasjidBranchType? = null,
        approvedOnly: Boolean = false
    ): List<MasjidBranch> {
        val cleanQuery = searchQuery.trim().lowercase()
        val cleanCity = selectedCity?.trim()?.takeIf { it.isNotEmpty() && !it.equals("All", ignoreCase = true) }

        return masjids.filter { branch ->
            val cityOk = cleanCity == null || branch.city.trim().equals(cleanCity, ignoreCase = true)
            val typeOk = selectedBranchType == null || branch.branchType == selectedBranchType
            val statusOk = !approvedOnly || branch.status == RegistrationStatus.APPROVED
            val queryOk = cleanQuery.isEmpty() ||
                branch.name.lowercase().contains(cleanQuery) ||
                branch.city.lowercase().contains(cleanQuery) ||
                branch.district.lowercase().contains(cleanQuery) ||
                branch.state.lowercase().contains(cleanQuery) ||
                branch.country.lowercase().contains(cleanQuery) ||
                branch.pinCode.lowercase().contains(cleanQuery) ||
                branch.address.lowercase().contains(cleanQuery) ||
                branch.masjidId.lowercase().contains(cleanQuery) ||
                branch.branchType.label.lowercase().contains(cleanQuery)
            cityOk && typeOk && statusOk && queryOk
        }
    }

    fun distanceKm(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double
    ): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }

    fun markerHueForBranch(branchType: MasjidBranchType, isSelected: Boolean): Float {
        if (isSelected) return BitmapDescriptorFactory.HUE_YELLOW
        return when (branchType) {
            MasjidBranchType.CENTRAL_JAMA -> BitmapDescriptorFactory.HUE_GREEN
            MasjidBranchType.NEIGHBORHOOD -> BitmapDescriptorFactory.HUE_AZURE
            MasjidBranchType.EIDGAH_COMPLEX -> BitmapDescriptorFactory.HUE_VIOLET
            MasjidBranchType.MUSALLA -> BitmapDescriptorFactory.HUE_ORANGE
            MasjidBranchType.HIGHWAY_TRAVELERS -> BitmapDescriptorFactory.HUE_CYAN
        }
    }
}

@Composable
fun MasjidLocatorScreen(
    masjids: List<MasjidBranch>,
    selectedBranchId: String,
    onSelectBranch: (String) -> Unit,
    onOpenDirectory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val useLiveGoogleMap = remember(context) { canAttemptLiveGoogleMap(context) }
    val mapsSdkReady = rememberGoogleMapsSdkReady()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCity by remember { mutableStateOf<String?>(null) }
    var selectedBranchType by remember { mutableStateOf<MasjidBranchType?>(null) }
    var approvedOnly by remember { mutableStateOf(false) }
    var mapType by remember { mutableStateOf(MapType.NORMAL) }
    var pinSheetMasjid by remember { mutableStateOf<MasjidBranch?>(null) }
    var detailMasjid by remember { mutableStateOf<MasjidBranch?>(null) }
    var userLatLng by remember { mutableStateOf<LatLng?>(null) }
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cities = remember(masjids) {
        MasjidLocatorFilterEngine.availableCities(masjids)
    }
    val filteredMasjids = remember(masjids, searchQuery, selectedCity, selectedBranchType, approvedOnly) {
        MasjidLocatorFilterEngine.filterMasjids(
            masjids = masjids,
            searchQuery = searchQuery,
            selectedCity = selectedCity,
            selectedBranchType = selectedBranchType,
            approvedOnly = approvedOnly
        )
    }

    var focusedMasjidId by remember(selectedBranchId) { mutableStateOf(selectedBranchId) }
    val focusedMasjid = remember(filteredMasjids, focusedMasjidId) {
        filteredMasjids.firstOrNull { it.masjidId == focusedMasjidId } ?: filteredMasjids.firstOrNull()
    }

    val initialLatLng = remember(masjids, selectedBranchId) {
        val anchor = masjids.firstOrNull { it.masjidId == selectedBranchId } ?: masjids.firstOrNull()
        anchor?.let { LatLng(it.latitude, it.longitude) } ?: LatLng(20.5937, 78.9629)
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialLatLng, if (masjids.size > 1) 4.8f else 13.5f)
    }

    fun fitCameraToPins(targets: List<MasjidBranch>) {
        if (!useLiveGoogleMap || targets.isEmpty()) return
        scope.launch {
            if (targets.size == 1) {
                val single = targets.first()
                safeAnimateCamera(cameraPositionState) {
                    CameraUpdateFactory.newLatLngZoom(LatLng(single.latitude, single.longitude), 14.5f)
                }
            } else {
                val boundsOk = runCatching {
                    val bounds = LatLngBounds.Builder().apply {
                        targets.forEach { include(LatLng(it.latitude, it.longitude)) }
                    }.build()
                    cameraPositionState.animate(CameraUpdateFactory.newLatLngBounds(bounds, 110))
                }.isSuccess
                if (!boundsOk) {
                    val first = targets.first()
                    safeAnimateCamera(cameraPositionState) {
                        CameraUpdateFactory.newLatLngZoom(LatLng(first.latitude, first.longitude), 5.2f)
                    }
                }
            }
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            fetchLastKnownLocation(context) { latLng ->
                userLatLng = latLng
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPermission = granted
        if (granted) {
            fetchLastKnownLocation(context) { latLng ->
                userLatLng = latLng
                if (useLiveGoogleMap) {
                    scope.launch {
                        safeAnimateCamera(cameraPositionState) {
                            CameraUpdateFactory.newLatLngZoom(latLng, 12.5f)
                        }
                    }
                }
            }
        }
    }

    val hasActiveFilter = searchQuery.isNotBlank() || selectedCity != null || selectedBranchType != null || approvedOnly

    val filterSection: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Emerald & Gold Locator Banner
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .background(Brush.linearGradient(listOf(Emerald900, Emerald800, Emerald700)))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Gold500.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, Gold300.copy(alpha = 0.7f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.TravelExplore,
                                    contentDescription = strings.masjidLocatorTitle,
                                    tint = Gold300
                                )
                            }
                        }
                        Column {
                            Text(
                                text = strings.masjidLocatorTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = PureWhite
                            )
                            Text(
                                text = "${filteredMasjids.size} of ${masjids.size} registered pins visible",
                                style = MaterialTheme.typography.labelSmall,
                                color = Emerald100
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = PureWhite.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${filteredMasjids.size} Pins",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Gold300,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            MapsApiKeyNoticeBanner()

            // Search Input + Live Quick-Jump Suggestions UI
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search Masjids") },
                placeholder = { Text("Name, city, area, branch type, or PIN / ZIP...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search masjids") },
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
                    .testTag("locator_search_input")
            )

            AnimatedVisibility(visible = searchQuery.isNotBlank()) {
                val quickMatches = remember(filteredMasjids) { filteredMasjids.take(4) }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, Emerald700.copy(alpha = 0.35f)),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("locator_search_suggestions")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (quickMatches.isEmpty()) "No matching masjids for \"$searchQuery\""
                            else "Quick Jump (${filteredMasjids.size} match${if (filteredMasjids.size == 1) "" else "es"})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Emerald800
                        )
                        quickMatches.forEach { match ->
                            Surface(
                                onClick = {
                                    focusedMasjidId = match.masjidId
                                    onSelectBranch(match.masjidId)
                                    pinSheetMasjid = match
                                    if (useLiveGoogleMap) {
                                        scope.launch {
                                            safeAnimateCamera(cameraPositionState) {
                                                CameraUpdateFactory.newLatLngZoom(
                                                    LatLng(match.latitude, match.longitude),
                                                    15.2f
                                                )
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("locator_suggestion_${match.masjidId}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = Emerald800,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = match.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${match.city}, ${match.pinCode} • ${match.branchType.shortLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.NorthEast,
                                        contentDescription = "Jump to pin",
                                        tint = Emerald800,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // City Filter Row
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.filterByCityLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (hasActiveFilter) {
                        TextButton(
                            onClick = {
                                searchQuery = ""
                                selectedCity = null
                                selectedBranchType = null
                                approvedOnly = false
                                fitCameraToPins(masjids)
                            },
                            modifier = Modifier.testTag("locator_reset_filters_button")
                        ) {
                            Icon(Icons.Default.FilterAltOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCity == null,
                        onClick = {
                            selectedCity = null
                            val next = MasjidLocatorFilterEngine.filterMasjids(
                                masjids, searchQuery, null, selectedBranchType, approvedOnly
                            )
                            fitCameraToPins(next)
                        },
                        leadingIcon = { Icon(Icons.Outlined.LocationCity, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(strings.allCitiesLabel) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("locator_city_all")
                    )
                    cities.forEach { city ->
                        val countInCity = masjids.count { it.city.equals(city, ignoreCase = true) }
                        FilterChip(
                            selected = selectedCity.equals(city, ignoreCase = true),
                            onClick = {
                                val nextCity = if (selectedCity.equals(city, ignoreCase = true)) null else city
                                selectedCity = nextCity
                                val next = MasjidLocatorFilterEngine.filterMasjids(
                                    masjids, searchQuery, nextCity, selectedBranchType, approvedOnly
                                )
                                fitCameraToPins(next)
                            },
                            label = { Text("$city ($countInCity)") },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("locator_city_${city.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            }

            // Branch Type Filter Row + Approved Only
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.filterByBranchTypeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedBranchType == null,
                        onClick = {
                            selectedBranchType = null
                            val next = MasjidLocatorFilterEngine.filterMasjids(
                                masjids, searchQuery, selectedCity, null, approvedOnly
                            )
                            fitCameraToPins(next)
                        },
                        label = { Text(strings.allBranchTypesLabel) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("locator_type_all")
                    )
                    MasjidBranchType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedBranchType == type,
                            onClick = {
                                val nextType = if (selectedBranchType == type) null else type
                                selectedBranchType = nextType
                                val next = MasjidLocatorFilterEngine.filterMasjids(
                                    masjids, searchQuery, selectedCity, nextType, approvedOnly
                                )
                                fitCameraToPins(next)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = branchTypeIcon(type),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(type.shortLabel) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("locator_type_${type.name.lowercase()}")
                        )
                    }
                    FilterChip(
                        selected = approvedOnly,
                        onClick = { approvedOnly = !approvedOnly },
                        leadingIcon = {
                            Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Approved Only") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("locator_approved_only_chip")
                    )
                }
            }
        }
    }

    val mapCardSection: @Composable (Modifier) -> Unit = { mapMod ->
        Column(modifier = mapMod, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Map Canvas Card with floating controls overlay
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .testTag("locator_google_map"),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.2.dp, Emerald800.copy(alpha = 0.45f))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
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
                            filteredMasjids.forEach { branch ->
                                val isSelected = focusedMasjid?.masjidId == branch.masjidId
                                val markerState = remember(branch.masjidId, branch.latitude, branch.longitude) {
                                    MarkerState(position = LatLng(branch.latitude, branch.longitude))
                                }
                                Marker(
                                    state = markerState,
                                    title = branch.name,
                                    snippet = "${branch.branchType.shortLabel} • ${branch.city} (${branch.pinCode})",
                                    icon = safeDefaultMarker(
                                        MasjidLocatorFilterEngine.markerHueForBranch(branch.branchType, isSelected),
                                        mapsSdkReady
                                    ),
                                    onClick = {
                                        focusedMasjidId = branch.masjidId
                                        onSelectBranch(branch.masjidId)
                                        pinSheetMasjid = branch
                                        scope.launch {
                                            safeAnimateCamera(cameraPositionState) {
                                                CameraUpdateFactory.newLatLngZoom(
                                                    LatLng(branch.latitude, branch.longitude),
                                                    15.0f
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
                            masjids = filteredMasjids,
                            focusedMasjidId = focusedMasjid?.masjidId,
                            onPinClicked = { branch ->
                                focusedMasjidId = branch.masjidId
                                onSelectBranch(branch.masjidId)
                                pinSheetMasjid = branch
                            }
                        )
                    }

                    // Top Floating Map Controls Bar
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(10.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            MapType.NORMAL to "Map",
                            MapType.SATELLITE to "Satellite",
                            MapType.HYBRID to "Hybrid",
                            MapType.TERRAIN to "Terrain"
                        ).forEach { (type, label) ->
                            FilterChip(
                                selected = mapType == type,
                                onClick = { mapType = type },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                                ),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            )
                        }
                    }

                    // Bottom-Start Floating Action Buttons: My Location & Fit All Pins
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                if (hasLocationPermission) {
                                    fetchLastKnownLocation(context) { latLng ->
                                        userLatLng = latLng
                                        if (useLiveGoogleMap) {
                                            scope.launch {
                                                safeAnimateCamera(cameraPositionState) {
                                                    CameraUpdateFactory.newLatLngZoom(latLng, 12.5f)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = Emerald800,
                            modifier = Modifier.testTag("locator_my_location_button")
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = "Center on my location")
                        }
                        ExtendedFloatingActionButton(
                            onClick = { fitCameraToPins(filteredMasjids) },
                            containerColor = Emerald800,
                            contentColor = PureWhite,
                            icon = { Icon(Icons.Default.ZoomOutMap, contentDescription = null) },
                            text = { Text(strings.fitAllPinsLabel, maxLines = 1) },
                            modifier = Modifier.height(40.dp).testTag("locator_fit_all_button")
                        )
                    }
                }
            }

            // Pin Type Legend Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip("Selected", Gold500)
                LegendChip("Central Jama", StatusApproved)
                LegendChip("Neighborhood", StatusInfo)
                LegendChip("Eidgah Complex", Color(0xFF7B1FA2))
                LegendChip("Musalla", StatusPending)
            }

            // Selected Masjid Spotlight Card
            AnimatedVisibility(visible = focusedMasjid != null) {
                focusedMasjid?.let { selected ->
                    val distanceText = userLatLng?.let { u ->
                        val km = MasjidLocatorFilterEngine.distanceKm(u.latitude, u.longitude, selected.latitude, selected.longitude)
                        String.format(Locale.US, "%.1f km away", km)
                    }
                    SelectedMasjidSpotlightCard(
                        masjid = selected,
                        distanceLabel = distanceText,
                        onFocusPin = {
                            if (useLiveGoogleMap) {
                                scope.launch {
                                    safeAnimateCamera(cameraPositionState) {
                                        CameraUpdateFactory.newLatLngZoom(
                                            LatLng(selected.latitude, selected.longitude),
                                            15.2f
                                        )
                                    }
                                }
                            } else {
                                focusedMasjidId = selected.masjidId
                            }
                        },
                        onSetActiveBranch = { onSelectBranch(selected.masjidId) },
                        onOpenDetails = { pinSheetMasjid = selected },
                        onNavigateDirections = {
                            MasjidMapActionHelpers.launchNavigation(context, selected)
                        }
                    )
                }
            }
        }
    }

    val listSection: @Composable (Modifier) -> Unit = { listMod ->
        Column(modifier = listMod, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (filteredMasjids.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("locator_empty_state"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOff,
                            contentDescription = null,
                            tint = Emerald800,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "No matching masjids on the map",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Try clearing the city or branch type filter, or register a new masjid branch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                searchQuery = ""
                                selectedCity = null
                                selectedBranchType = null
                                approvedOnly = false
                            }) {
                                Text("Reset Filters")
                            }
                            Button(
                                onClick = onOpenDirectory,
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald800)
                            ) {
                                Text("Directory")
                            }
                        }
                    }
                }
            } else {
                filteredMasjids.forEach { branch ->
                    val isFocused = focusedMasjid?.masjidId == branch.masjidId
                    val distText = userLatLng?.let { u ->
                        val km = MasjidLocatorFilterEngine.distanceKm(u.latitude, u.longitude, branch.latitude, branch.longitude)
                        String.format(Locale.US, "%.1f km", km)
                    }
                    LocatorMasjidListItemCard(
                        branch = branch,
                        isFocused = isFocused,
                        distanceLabel = distText,
                        onClick = {
                            focusedMasjidId = branch.masjidId
                            onSelectBranch(branch.masjidId)
                            scope.launch {
                                cameraPositionState.animate(
                                    CameraUpdateFactory.newLatLngZoom(
                                        LatLng(branch.latitude, branch.longitude),
                                        15f
                                    )
                                )
                            }
                        },
                        onOpenDetails = { detailMasjid = branch }
                    )
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp
        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.35f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    filterSection()
                    mapCardSection(Modifier.fillMaxWidth())
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "Matching Masjids (${filteredMasjids.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (filteredMasjids.isEmpty()) {
                        item { listSection(Modifier.fillMaxWidth()) }
                    } else {
                        items(filteredMasjids, key = { it.masjidId }) { branch ->
                            val isFocused = focusedMasjid?.masjidId == branch.masjidId
                            val distText = userLatLng?.let { u ->
                                val km = MasjidLocatorFilterEngine.distanceKm(u.latitude, u.longitude, branch.latitude, branch.longitude)
                                String.format(Locale.US, "%.1f km", km)
                            }
                            LocatorMasjidListItemCard(
                                branch = branch,
                                isFocused = isFocused,
                                distanceLabel = distText,
                                onClick = {
                                    focusedMasjidId = branch.masjidId
                                    onSelectBranch(branch.masjidId)
                                    scope.launch {
                                        cameraPositionState.animate(
                                            CameraUpdateFactory.newLatLngZoom(
                                                LatLng(branch.latitude, branch.longitude),
                                                15f
                                            )
                                        )
                                    }
                                },
                                onOpenDetails = { detailMasjid = branch }
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { filterSection() }
                item { mapCardSection(Modifier.fillMaxWidth()) }
                item {
                    Text(
                        text = "Matching Masjids (${filteredMasjids.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                item { listSection(Modifier.fillMaxWidth()) }
            }
        }
    }

    if (detailMasjid != null) {
        val m = detailMasjid!!
        AlertDialog(
            onDismissRequest = { detailMasjid = null },
            title = { Text("${m.name} (${m.masjidId})") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Branch Type: ${m.branchType.label}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Text("Address: ${m.address}, ${m.city}, ${m.district}, ${m.state}, ${m.country} - ${m.pinCode}", style = MaterialTheme.typography.bodySmall)
                    Text("GPS Coordinates: ${m.latitude}, ${m.longitude}", style = MaterialTheme.typography.bodySmall)
                    Text("Imam: ${m.imamName} (${m.imamPhone})", style = MaterialTheme.typography.bodySmall)
                    Text("Capacity: ${m.prayerHallCapacity} musallis • Est. ${m.establishmentYear}", style = MaterialTheme.typography.bodySmall)
                    Text("Utilities: Wudu=${m.hasWudu}, Toilets=${m.hasToilets}, Power=${m.hasElectricity}, Water=${m.hasWater}", style = MaterialTheme.typography.bodySmall)
                    Text("Registration Ref: ${m.registrationDocRef}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSelectBranch(m.masjidId)
                        detailMasjid = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald800)
                ) {
                    Text("Set Active Branch")
                }
            },
            dismissButton = {
                TextButton(onClick = { detailMasjid = null }) { Text("Close") }
            }
        )
    }

    if (pinSheetMasjid != null) {
        val activePin = pinSheetMasjid!!
        val distanceText = userLatLng?.let { u ->
            val km = MasjidLocatorFilterEngine.distanceKm(u.latitude, u.longitude, activePin.latitude, activePin.longitude)
            String.format(Locale.US, "%.1f km away", km)
        }
        MasjidPinDetailsBottomSheet(
            masjid = activePin,
            distanceLabel = distanceText,
            onDismiss = { pinSheetMasjid = null },
            onFocusPin = {
                scope.launch {
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngZoom(
                            LatLng(activePin.latitude, activePin.longitude),
                            15.5f
                        )
                    )
                }
            },
            onSetActiveBranch = { onSelectBranch(activePin.masjidId) },
            onOpenFullDetails = { detailMasjid = activePin }
        )
    }
}

@Composable
private fun SelectedMasjidSpotlightCard(
    masjid: MasjidBranch,
    distanceLabel: String?,
    onFocusPin: () -> Unit,
    onSetActiveBranch: () -> Unit,
    onOpenDetails: () -> Unit,
    onNavigateDirections: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("locator_spotlight_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, Emerald700)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = masjid.heroDrawableRes ?: R.drawable.img_sample_front),
                    contentDescription = masjid.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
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
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${masjid.address}, ${masjid.city}, ${masjid.country} • ${masjid.pinCode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cap: ${masjid.prayerHallCapacity}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Emerald800
                        )
                        if (distanceLabel != null) {
                            Text(
                                text = "• $distanceLabel",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Gold600
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onFocusPin,
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 44.dp)
                ) {
                    Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Focus", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenDetails,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 44.dp)
                ) {
                    Text("Details", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onNavigateDirections,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 44.dp)
                ) {
                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Drive", maxLines = 1)
                }
            }
            TextButton(
                onClick = onSetActiveBranch,
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(Icons.Default.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Use ${masjid.masjidId} as Active Branch")
            }
        }
    }
}

@Composable
private fun LocatorMasjidListItemCard(
    branch: MasjidBranch,
    isFocused: Boolean,
    distanceLabel: String?,
    onClick: () -> Unit,
    onOpenDetails: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("locator_item_${branch.masjidId}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isFocused) 1.8.dp else 1.dp,
            color = if (isFocused) Emerald700 else MaterialTheme.colorScheme.outline.copy(alpha = 0.38f)
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Emerald800.copy(alpha = 0.1f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = branchTypeIcon(branch.branchType),
                        contentDescription = branch.branchType.label,
                        tint = Emerald800
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = branch.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (distanceLabel != null) {
                        Text(
                            text = distanceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold600,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    text = "${branch.city}, ${branch.country} • ${branch.pinCode} • ${branch.branchType.shortLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onOpenDetails,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(Icons.Outlined.Info, contentDescription = "View masjid details", tint = Emerald800)
            }
        }
    }
}

@Composable
private fun LegendChip(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun branchTypeIcon(type: MasjidBranchType): ImageVector = when (type) {
    MasjidBranchType.CENTRAL_JAMA -> Icons.Filled.AccountBalance
    MasjidBranchType.NEIGHBORHOOD -> Icons.Filled.Mosque
    MasjidBranchType.EIDGAH_COMPLEX -> Icons.Filled.Domain
    MasjidBranchType.MUSALLA -> Icons.Filled.HomeWork
    MasjidBranchType.HIGHWAY_TRAVELERS -> Icons.Filled.DirectionsCar
}

@SuppressLint("MissingPermission")
private fun fetchLastKnownLocation(context: Context, onLocated: (LatLng) -> Unit) {
    runCatching {
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                onLocated(LatLng(loc.latitude, loc.longitude))
            }
        }
    }
}
