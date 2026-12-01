package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.WorldwideLocationsRepository
import com.example.localization.LocalAppStrings
import com.example.model.MasjidBranchType
import com.example.ui.theme.*

data class MasjidRegistrationFormData(
    val masjidName: String = "",
    val branchType: MasjidBranchType = MasjidBranchType.NEIGHBORHOOD,
    val address: String = "",
    val country: String = "India",
    val stateName: String = "Maharashtra",
    val district: String = "Pune",
    val city: String = "Pune",
    val pinCode: String = "411001",
    val latitude: String = "18.5204",
    val longitude: String = "73.8567",
    val hasAdjustedLocation: Boolean = false,
    val establishmentYear: String = "2018",
    val regDocRef: String = "WAQF-REG-2026",
    val adminName: String = "",
    val adminPhone: String = "",
    val adminEmail: String = "",
    val chairmanName: String = "",
    val treasurerName: String = "",
    val committeeCount: String = "7",
    val landAreaSqFt: String = "4500",
    val prayerHallCapacity: String = "350",
    val floors: String = "2",
    val openingBalanceInr: String = "25000",
    val condition: String = "Good",
    val hasWudu: Boolean = true,
    val hasToilets: Boolean = true,
    val hasElectricity: Boolean = true,
    val hasWater: Boolean = true
)

data class MasjidRegistrationErrors(
    val masjidNameError: String? = null,
    val addressError: String? = null,
    val countryError: String? = null,
    val stateError: String? = null,
    val districtError: String? = null,
    val cityError: String? = null,
    val pinCodeError: String? = null,
    val coordinatesError: String? = null,
    val establishmentYearError: String? = null,
    val adminNameError: String? = null,
    val adminPhoneError: String? = null,
    val adminEmailError: String? = null,
    val chairmanNameError: String? = null,
    val capacityError: String? = null,
    val openingBalanceError: String? = null
) {
    val isValid: Boolean
        get() = masjidNameError == null &&
            addressError == null &&
            countryError == null &&
            stateError == null &&
            districtError == null &&
            cityError == null &&
            pinCodeError == null &&
            coordinatesError == null &&
            establishmentYearError == null &&
            adminNameError == null &&
            adminPhoneError == null &&
            adminEmailError == null &&
            chairmanNameError == null &&
            capacityError == null &&
            openingBalanceError == null
}

private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

fun validateMasjidRegistration(data: MasjidRegistrationFormData): MasjidRegistrationErrors {
    val cleanName = data.masjidName.trim()
    val cleanAddress = data.address.trim()
    val cleanCountry = data.country.trim()
    val cleanState = data.stateName.trim()
    val cleanDistrict = data.district.trim()
    val cleanCity = data.city.trim()
    val cleanPin = data.pinCode.trim()
    val cleanAdminName = data.adminName.trim()
    val phoneDigits = data.adminPhone.filter { it.isDigit() }
    val cleanAdminEmail = data.adminEmail.trim()
    val cleanChairman = data.chairmanName.trim()

    val lat = data.latitude.trim().toDoubleOrNull()
    val lng = data.longitude.trim().toDoubleOrNull()
    val estYear = data.establishmentYear.trim().toIntOrNull()
    val capacity = data.prayerHallCapacity.trim().toIntOrNull()
    val openBal = data.openingBalanceInr.trim().toDoubleOrNull()

    return MasjidRegistrationErrors(
        masjidNameError = when {
            cleanName.length < 2 -> "Masjid name must be at least 2 characters"
            cleanName.length > 140 -> "Masjid name cannot exceed 140 characters"
            else -> null
        },
        addressError = when {
            cleanAddress.length < 5 -> "Enter a complete street/locality address (min 5 chars)"
            cleanAddress.length > 260 -> "Address cannot exceed 260 characters"
            else -> null
        },
        countryError = if (cleanCountry.isEmpty() || cleanCountry.length > 80) "Country is required" else null,
        stateError = if (cleanState.isEmpty() || cleanState.length > 80) "State / Province is required" else null,
        districtError = if (cleanDistrict.isEmpty() || cleanDistrict.length > 80) "District / County is required" else null,
        cityError = if (cleanCity.isEmpty() || cleanCity.length > 80) "City is required" else null,
        pinCodeError = if (cleanPin.length !in 3..16 || !cleanPin.all { it.isLetterOrDigit() || it == '-' || it == ' ' }) {
            "Enter a valid PIN / Postal code (3–16 chars)"
        } else null,
        coordinatesError = if (lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0) {
            "Enter valid latitude (-90..90) and longitude (-180..180)"
        } else null,
        establishmentYearError = if (estYear == null || estYear !in 1000..2030) {
            "Enter a valid year (1000–2030)"
        } else null,
        adminNameError = when {
            cleanAdminName.length < 2 -> "Admin / Imam contact name is required"
            cleanAdminName.length > 100 -> "Name cannot exceed 100 characters"
            else -> null
        },
        adminPhoneError = if (phoneDigits.length !in 10..15) {
            "Enter a valid 10–15 digit contact phone number"
        } else null,
        adminEmailError = if (!EMAIL_REGEX.matches(cleanAdminEmail) || cleanAdminEmail.length > 160) {
            "Enter a valid admin email address"
        } else null,
        chairmanNameError = if (cleanChairman.length < 2) {
            "Committee Chairman name is required"
        } else null,
        capacityError = if (capacity == null || capacity !in 1..500000) {
            "Prayer hall capacity must be between 1 and 500,000"
        } else null,
        openingBalanceError = if (openBal == null || openBal < 0.0) {
            "Opening balance cannot be negative"
        } else null
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MasjidRegistrationForm(
    initialAdminEmail: String = "",
    initialAdminName: String = "",
    initialLocation: com.example.data.GlobalCityLocation? = null,
    submitButtonLabel: String = "Submit Masjid Registration",
    submitButtonTestTag: String = "submit_masjid_registration",
    onCancel: (() -> Unit)? = null,
    onValidSubmit: (
        adminEmail: String,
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
        country: String,
        branchType: MasjidBranchType
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var form by remember(initialLocation) {
        mutableStateOf(
            if (initialLocation != null) {
                MasjidRegistrationFormData(
                    adminName = initialAdminName,
                    adminEmail = initialAdminEmail,
                    country = initialLocation.country,
                    stateName = initialLocation.stateOrProvince,
                    district = initialLocation.districtOrCounty,
                    city = initialLocation.city,
                    pinCode = initialLocation.postalOrPinCode,
                    latitude = String.format(java.util.Locale.US, "%.5f", initialLocation.latitude),
                    longitude = String.format(java.util.Locale.US, "%.5f", initialLocation.longitude),
                    hasAdjustedLocation = true
                )
            } else {
                MasjidRegistrationFormData(
                    adminName = initialAdminName,
                    adminEmail = initialAdminEmail
                )
            }
        )
    }
    var hasSubmittedOnce by remember { mutableStateOf(false) }
    var showWorldwidePicker by remember { mutableStateOf(false) }

    val errors = remember(form, hasSubmittedOnce) {
        if (hasSubmittedOnce) validateMasjidRegistration(form) else MasjidRegistrationErrors()
    }

    fun applyWorldwideCityIfUnadjusted(updatedCity: String, updatedPin: String): MasjidRegistrationFormData {
        if (form.hasAdjustedLocation) {
            return form.copy(city = updatedCity, pinCode = updatedPin)
        }
        val matched = WorldwideLocationsRepository.findMatchForAutoFill(updatedCity, updatedPin)
        return if (matched != null) {
            form.copy(
                country = matched.country,
                stateName = matched.stateOrProvince,
                district = matched.districtOrCounty,
                city = if (updatedCity.isBlank() || updatedCity == "Pune") matched.city else updatedCity,
                pinCode = if (updatedPin.isBlank() || updatedPin == "411001") matched.postalOrPinCode else updatedPin,
                latitude = String.format(java.util.Locale.US, "%.5f", matched.latitude),
                longitude = String.format(java.util.Locale.US, "%.5f", matched.longitude)
            )
        } else {
            form.copy(city = updatedCity, pinCode = updatedPin)
        }
    }

    fun trySubmit() {
        hasSubmittedOnce = true
        val check = validateMasjidRegistration(form)
        if (!check.isValid) return

        onValidSubmit(
            form.adminEmail.trim(),
            form.masjidName.trim(),
            form.address.trim(),
            form.stateName.trim(),
            form.district.trim(),
            form.city.trim(),
            form.pinCode.trim(),
            form.latitude.trim().toDoubleOrNull() ?: 18.5204,
            form.longitude.trim().toDoubleOrNull() ?: 73.8567,
            form.establishmentYear.trim().toIntOrNull() ?: 2018,
            form.adminName.trim(),
            form.adminPhone.trim(),
            form.chairmanName.trim(),
            form.treasurerName.trim().ifBlank { "Branch Treasurer" },
            form.committeeCount.trim().toIntOrNull()?.coerceIn(1, 200) ?: 7,
            form.landAreaSqFt.trim().toIntOrNull()?.coerceAtLeast(100) ?: 4500,
            form.prayerHallCapacity.trim().toIntOrNull()?.coerceIn(1, 500000) ?: 350,
            form.floors.trim().toIntOrNull()?.coerceIn(1, 50) ?: 1,
            form.hasWudu,
            form.hasToilets,
            form.hasElectricity,
            form.hasWater,
            form.condition.trim().ifBlank { "Good" },
            form.regDocRef.trim().ifBlank { "DOC-PENDING" },
            form.openingBalanceInr.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
            form.country.trim().ifBlank { "India" },
            form.branchType
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Section 1: Masjid Identity
        ElevatedCard(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Mosque, contentDescription = null, tint = Emerald800)
                    Text(
                        text = "1. Masjid Identity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "A unique Masjid Branch ID is generated automatically upon HQ submission.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = form.masjidName,
                    onValueChange = { form = form.copy(masjidName = it) },
                    label = { Text("Masjid Name *") },
                    placeholder = { Text("e.g., Masjid-e-Noor Central") },
                    leadingIcon = { Icon(Icons.Outlined.Mosque, contentDescription = null) },
                    isError = errors.masjidNameError != null,
                    supportingText = errors.masjidNameError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = form.establishmentYear,
                        onValueChange = { form = form.copy(establishmentYear = it) },
                        label = { Text("Est. Year *") },
                        isError = errors.establishmentYearError != null,
                        supportingText = errors.establishmentYearError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = form.regDocRef,
                        onValueChange = { form = form.copy(regDocRef = it) },
                        label = { Text("Waqf / Trust Ref") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "Branch Type",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MasjidBranchType.entries.forEach { bType ->
                        FilterChip(
                            selected = form.branchType == bType,
                            onClick = { form = form.copy(branchType = bType) },
                            leadingIcon = if (form.branchType == bType) {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = { Text(bType.shortLabel) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("reg_branch_type_${bType.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Section 2: Address & Google Maps GPS Pin
        ElevatedCard(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = Emerald800)
                    Text(
                        text = "2. Address & Worldwide Location",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = { showWorldwidePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Emerald700.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("reg_worldwide_picker_button")
                ) {
                    Icon(Icons.Filled.Public, contentDescription = null, tint = Emerald800)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.pickWorldwideCityLabel, fontWeight = FontWeight.SemiBold)
                }
                if (!form.hasAdjustedLocation) {
                    Text(
                        text = "Default city & PIN pre-filled (${form.city}, ${form.country} • ${form.pinCode}). Enter any city/PIN or browse worldwide to auto-fill.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = form.address,
                    onValueChange = { form = form.copy(address = it) },
                    label = { Text("Complete Street Address *") },
                    placeholder = { Text("Plot / Street, Locality, Landmark") },
                    leadingIcon = { Icon(Icons.Outlined.HomeWork, contentDescription = null) },
                    isError = errors.addressError != null,
                    supportingText = errors.addressError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_address_input")
                )
                OutlinedTextField(
                    value = form.country,
                    onValueChange = { form = form.copy(country = it, hasAdjustedLocation = true) },
                    label = { Text("Country *") },
                    leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null) },
                    isError = errors.countryError != null,
                    supportingText = errors.countryError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_country_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = form.stateName,
                        onValueChange = { form = form.copy(stateName = it, hasAdjustedLocation = true) },
                        label = { Text("State / Province *") },
                        isError = errors.stateError != null,
                        supportingText = errors.stateError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("reg_state_input")
                    )
                    OutlinedTextField(
                        value = form.district,
                        onValueChange = { form = form.copy(district = it, hasAdjustedLocation = true) },
                        label = { Text("District / County *") },
                        isError = errors.districtError != null,
                        supportingText = errors.districtError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("reg_district_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = form.city,
                        onValueChange = { newCity ->
                            form = applyWorldwideCityIfUnadjusted(newCity, form.pinCode)
                        },
                        label = { Text("City *") },
                        isError = errors.cityError != null,
                        supportingText = errors.cityError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("reg_city_input")
                    )
                    OutlinedTextField(
                        value = form.pinCode,
                        onValueChange = { newPin ->
                            form = applyWorldwideCityIfUnadjusted(form.city, newPin)
                        },
                        label = { Text("PIN / Postal / ZIP *") },
                        placeholder = { Text("411001, E1 6AN, 10001") },
                        isError = errors.pinCodeError != null,
                        supportingText = errors.pinCodeError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("reg_pin_input")
                    )
                }

                MasjidLocationPickerMap(
                    latitude = form.latitude.toDoubleOrNull() ?: 18.5204,
                    longitude = form.longitude.toDoubleOrNull() ?: 73.8567,
                    onLocationSelected = { newLat, newLng ->
                        form = form.copy(
                            latitude = String.format(java.util.Locale.US, "%.5f", newLat),
                            longitude = String.format(java.util.Locale.US, "%.5f", newLng)
                        )
                    }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = form.latitude,
                        onValueChange = { form = form.copy(latitude = it) },
                        label = { Text("Latitude") },
                        isError = errors.coordinatesError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = form.longitude,
                        onValueChange = { form = form.copy(longitude = it) },
                        label = { Text("Longitude") },
                        isError = errors.coordinatesError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (errors.coordinatesError != null) {
                    Text(
                        text = errors.coordinatesError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Section 3: Admin & Committee Contact Details
        ElevatedCard(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.ContactPhone, contentDescription = null, tint = Emerald800)
                    Text(
                        text = "3. Admin & Committee Contact Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedTextField(
                    value = form.adminName,
                    onValueChange = { form = form.copy(adminName = it) },
                    label = { Text("Primary Admin / Imam Name *") },
                    placeholder = { Text("e.g., Imam Hafiz Rashid Ali") },
                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    isError = errors.adminNameError != null,
                    supportingText = errors.adminNameError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_admin_name_input")
                )
                OutlinedTextField(
                    value = form.adminPhone,
                    onValueChange = { form = form.copy(adminPhone = it) },
                    label = { Text("Admin Contact Phone *") },
                    placeholder = { Text("+91 98765 43210") },
                    leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                    isError = errors.adminPhoneError != null,
                    supportingText = errors.adminPhoneError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_admin_phone_input")
                )
                OutlinedTextField(
                    value = form.adminEmail,
                    onValueChange = { form = form.copy(adminEmail = it) },
                    label = { Text("Admin Email Address *") },
                    placeholder = { Text("admin@masjidbranch.org") },
                    leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                    isError = errors.adminEmailError != null,
                    supportingText = errors.adminEmailError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_admin_email_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = form.chairmanName,
                        onValueChange = { form = form.copy(chairmanName = it) },
                        label = { Text("Chairman Name *") },
                        isError = errors.chairmanNameError != null,
                        supportingText = errors.chairmanNameError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("reg_chairman_input")
                    )
                    OutlinedTextField(
                        value = form.treasurerName,
                        onValueChange = { form = form.copy(treasurerName = it) },
                        label = { Text("Treasurer Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("reg_treasurer_input")
                    )
                }
            }
        }

        // Section 4: Capacity & Facilities
        ElevatedCard(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Apartment, contentDescription = null, tint = Emerald800)
                    Text(
                        text = "4. Capacity & Facilities",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = form.prayerHallCapacity,
                        onValueChange = { form = form.copy(prayerHallCapacity = it) },
                        label = { Text("Hall Capacity *") },
                        isError = errors.capacityError != null,
                        supportingText = errors.capacityError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("reg_capacity_input")
                    )
                    OutlinedTextField(
                        value = form.floors,
                        onValueChange = { form = form.copy(floors = it) },
                        label = { Text("Floors") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = form.landAreaSqFt,
                        onValueChange = { form = form.copy(landAreaSqFt = it) },
                        label = { Text("Area (sq.ft)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = form.openingBalanceInr,
                        onValueChange = { form = form.copy(openingBalanceInr = it) },
                        label = { Text("Opening Bal (INR)") },
                        isError = errors.openingBalanceError != null,
                        supportingText = errors.openingBalanceError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = form.condition,
                    onValueChange = { form = form.copy(condition = it) },
                    label = { Text("Building Condition") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Available Facilities",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FacilityChip("Wudu Area", form.hasWudu) { form = form.copy(hasWudu = it) }
                    FacilityChip("Toilets", form.hasToilets) { form = form.copy(hasToilets = it) }
                    FacilityChip("Electricity", form.hasElectricity) { form = form.copy(hasElectricity = it) }
                    FacilityChip("Water Supply", form.hasWater) { form = form.copy(hasWater = it) }
                }
            }
        }

        if (hasSubmittedOnce && !errors.isValid) {
            Surface(
                color = StatusRejectedBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StatusRejected.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("reg_validation_summary")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = StatusRejected
                    )
                    Text(
                        text = "Please fix the highlighted required fields above before submitting.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusRejected
                    )
                }
            }
        }

        Button(
            onClick = { trySubmit() },
            colors = ButtonDefaults.buttonColors(
                containerColor = Emerald800,
                contentColor = PureWhite
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag(submitButtonTestTag)
        ) {
            Icon(Icons.Filled.AddBusiness, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(submitButtonLabel, fontWeight = FontWeight.Bold)
        }

        if (onCancel != null) {
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("reg_cancel_button")
            ) {
                Text("Cancel")
            }
        }
    }

    if (showWorldwidePicker) {
        WorldwideLocationPickerDialog(
            initialQuery = if (form.city != "Pune" && form.city.isNotBlank()) form.city else "",
            onDismiss = { showWorldwidePicker = false },
            onSelectLocation = { picked ->
                form = form.copy(
                    country = picked.country,
                    stateName = picked.stateOrProvince,
                    district = picked.districtOrCounty,
                    city = picked.city,
                    pinCode = picked.postalOrPinCode,
                    latitude = String.format(java.util.Locale.US, "%.5f", picked.latitude),
                    longitude = String.format(java.util.Locale.US, "%.5f", picked.longitude),
                    hasAdjustedLocation = true
                )
                showWorldwidePicker = false
            }
        )
    }
}

@Composable
private fun FacilityChip(
    label: String,
    selected: Boolean,
    onToggle: (Boolean) -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = { onToggle(!selected) },
        leadingIcon = if (selected) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
        } else null,
        label = { Text(label) },
        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
    )
}
