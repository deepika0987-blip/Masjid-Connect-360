package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import com.example.R
import com.example.data.SampleDataRepository
import com.example.localization.LocalAppStrings
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MasjidRegistrationScreen(
    user: DemoUser,
    masjids: List<MasjidBranch>,
    selectedBranchId: String,
    onSelectBranch: (String) -> Unit,
    onApproveMasjid: (String, RegistrationStatus) -> Unit,
    onRegisterNewMasjid: (
        name: String, address: String, stateName: String, district: String, city: String,
        pinCode: String, lat: Double, lng: Double, estYear: Int, imamName: String,
        imamPhone: String, chairmanName: String, treasurerName: String, committeeCount: Int,
        landAreaSqFt: Int, hallCapacity: Int, floors: Int, hasWudu: Boolean, hasToilets: Boolean,
        hasElectricity: Boolean, hasWater: Boolean, condition: String, regDocRef: String,
        openingBalance: Double, country: String, branchType: MasjidBranchType
    ) -> Unit,
    onOpenLocator: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var showRegisterDialog by remember { mutableStateOf(false) }
    var pickedGlobalLocation by remember { mutableStateOf<com.example.data.GlobalCityLocation?>(null) }
    var showMapView by remember { mutableStateOf(false) }
    var showWorldwideDirectory by remember { mutableStateOf(false) }
    var detailMasjid by remember { mutableStateOf<MasjidBranch?>(null) }

    val visibleMasjids = remember(user, masjids) {
        if (user.role.canViewAllBranches) masjids
        else masjids.filter { it.masjidId == user.assignedMasjidId }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DemoPrototypeBanner()
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.masjidProfile,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${visibleMasjids.size} masjid record(s) visible for ${user.role.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!user.role.isReadOnly) {
                    Button(
                        onClick = {
                            pickedGlobalLocation = null
                            showRegisterDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald800),
                        modifier = Modifier.testTag("open_register_masjid_button")
                    ) {
                        Icon(Icons.Default.AddBusiness, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Register", maxLines = 1)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showMapView,
                    onClick = { showMapView = false },
                    leadingIcon = { Icon(Icons.Default.ViewList, contentDescription = null) },
                    label = { Text("Directory List") },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("toggle_masjid_list")
                )
                FilterChip(
                    selected = showMapView,
                    onClick = { showMapView = true },
                    leadingIcon = { Icon(Icons.Default.Map, contentDescription = null) },
                    label = { Text("Google Map") },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("toggle_masjid_map")
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showWorldwideDirectory = true },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("directory_worldwide_cities_button")
                ) {
                    Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Global Cities", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onOpenLocator,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("directory_open_locator_button")
                ) {
                    Icon(Icons.Default.TravelExplore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.masjidLocatorTitle, maxLines = 1)
                }
            }
        }

        if (showMapView) {
            item {
                MasjidBranchesGoogleMap(
                    masjids = visibleMasjids,
                    selectedBranchId = selectedBranchId,
                    onSelectBranch = onSelectBranch,
                    onOpenDetails = { detailMasjid = it }
                )
            }
        } else {
            items(visibleMasjids, key = { it.masjidId }) { masjid ->
                val isSelected = masjid.masjidId == selectedBranchId
                Card(
                    onClick = {
                        onSelectBranch(masjid.masjidId)
                        detailMasjid = masjid
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("masjid_profile_card_${masjid.masjidId}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) Emerald700 else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = masjid.heroDrawableRes ?: R.drawable.img_sample_front),
                                contentDescription = masjid.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = masjid.masjidId,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Gold600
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
                                Text(masjid.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${masjid.address}, ${masjid.city}, ${masjid.country} - ${masjid.pinCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Imam: ${masjid.imamName}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${masjid.branchType.shortLabel} • Cap: ${masjid.prayerHallCapacity}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Facilities: ${if (masjid.hasWudu) "Wudu " else ""}${if (masjid.hasToilets) "• Toilets " else ""}${if (masjid.hasWater) "• Water" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = {
                                        onSelectBranch(masjid.masjidId)
                                        showMapView = true
                                    },
                                    modifier = Modifier.testTag("pin_map_${masjid.masjidId}")
                                ) {
                                    Icon(Icons.Default.PinDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Pin")
                                }
                                TextButton(
                                    onClick = {
                                        val geoUri = Uri.parse("geo:${masjid.latitude},${masjid.longitude}?q=${masjid.latitude},${masjid.longitude}(${Uri.encode(masjid.name)})")
                                        val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
                                        runCatching { context.startActivity(mapIntent) }
                                    },
                                    modifier = Modifier.testTag("open_map_${masjid.masjidId}")
                                ) {
                                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Nav")
                                }
                            }
                        }

                        if (user.role.canApproveRegistrations && masjid.status != RegistrationStatus.APPROVED) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onApproveMasjid(masjid.masjidId, RegistrationStatus.APPROVED) },
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusApproved),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(strings.approve)
                                }
                                OutlinedButton(
                                    onClick = { onApproveMasjid(masjid.masjidId, RegistrationStatus.NEEDS_CORRECTION) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(strings.requestCorrection)
                                }
                            }
                        }
                    }
                }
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
                    Text("Branch Type: ${m.branchType.label}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Address: ${m.address}, ${m.city}, ${m.district}, ${m.state}, ${m.country} - ${m.pinCode}", style = MaterialTheme.typography.bodySmall)
                    Text("GPS: ${m.latitude}, ${m.longitude}", style = MaterialTheme.typography.bodySmall)
                    Text("Established: ${m.establishmentYear} • Floors: ${m.floors}", style = MaterialTheme.typography.bodySmall)
                    Text("Land Area: ${m.landAreaSqFt} sq.ft • Capacity: ${m.prayerHallCapacity} musallis", style = MaterialTheme.typography.bodySmall)
                    Text("Imam: ${m.imamName} (${m.imamPhone})", style = MaterialTheme.typography.bodySmall)
                    Text("Chairman: ${m.chairmanName} • Treasurer: ${m.treasurerName} (${m.committeeMemberCount} members)", style = MaterialTheme.typography.bodySmall)
                    Text("Utilities: Wudu=${m.hasWudu}, Toilets=${m.hasToilets}, Power=${m.hasElectricity}, Water=${m.hasWater}", style = MaterialTheme.typography.bodySmall)
                    Text("Condition: ${m.condition}", style = MaterialTheme.typography.bodySmall)
                    Text("Registration Ref: ${m.registrationDocRef}", style = MaterialTheme.typography.bodySmall)
                    Text("Opening Balance: ${SampleDataRepository.formatInr(m.openingBalanceInr)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                TextButton(onClick = { detailMasjid = null }) { Text("Close") }
            }
        )
    }

    if (showRegisterDialog) {
        ModalBottomSheet(
            onDismissRequest = {
                showRegisterDialog = false
                pickedGlobalLocation = null
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Register New Masjid Branch",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                MasjidRegistrationForm(
                    initialAdminEmail = user.email,
                    initialAdminName = user.name,
                    initialLocation = pickedGlobalLocation,
                    submitButtonLabel = "Submit to HQ",
                    submitButtonTestTag = "submit_masjid_registration",
                    onCancel = {
                        showRegisterDialog = false
                        pickedGlobalLocation = null
                    },
                    onValidSubmit = { _, name, address, stateName, district, city, pin, lat, lng, year, imam, phone, chair, treas, comm, area, cap, floors, wudu, toilets, elec, water, cond, doc, openBal, country, branchType ->
                        onRegisterNewMasjid(
                            name, address, stateName, district, city, pin, lat, lng, year,
                            imam, phone, chair, treas, comm, area, cap, floors, wudu, toilets, elec, water, cond, doc, openBal, country, branchType
                        )
                        showRegisterDialog = false
                        pickedGlobalLocation = null
                    }
                )
            }
        }
    }

    if (showWorldwideDirectory) {
        WorldwideLocationPickerDialog(
            onDismiss = { showWorldwideDirectory = false },
            onSelectLocation = { picked ->
                showWorldwideDirectory = false
                if (!user.role.isReadOnly) {
                    pickedGlobalLocation = picked
                    showRegisterDialog = true
                }
            }
        )
    }
}
