package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MarkunreadMailbox
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.GlobalCityLocation
import com.example.data.WorldwideLocationsRepository
import com.example.localization.LocalAppStrings
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Emerald800
import com.example.ui.theme.Gold600
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.launch

@Composable
fun WorldwideLocationPickerDialog(
    initialQuery: String = "",
    onDismiss: () -> Unit,
    onSelectLocation: (GlobalCityLocation) -> Unit
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf(initialQuery) }
    var selectedContinent by remember { mutableStateOf("All") }
    var onlineResults by remember { mutableStateOf<List<GlobalCityLocation>>(emptyList()) }
    var isSearchingOnline by remember { mutableStateOf(false) }
    var onlineAttemptedQuery by remember { mutableStateOf<String?>(null) }

    val offlineMatches = remember(searchQuery, selectedContinent) {
        WorldwideLocationsRepository.searchOffline(searchQuery, selectedContinent)
    }

    val combinedResults = remember(offlineMatches, onlineResults) {
        (offlineMatches + onlineResults).distinctBy {
            "${it.city.lowercase()}|${it.country.lowercase()}|${it.postalOrPinCode.lowercase()}"
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                        Icon(Icons.Default.Public, contentDescription = null, tint = Emerald800)
                        Column {
                            Text(
                                text = strings.worldwideDirectoryTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${WorldwideLocationsRepository.globalCities.size}+ global cities & PIN/ZIP codes + live search",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("worldwide_picker_close")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = strings.cancel)
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onlineAttemptedQuery = null
                    },
                    label = { Text("Search any city, country, or PIN / ZIP code") },
                    placeholder = { Text("e.g., London, E1 6AN, 24231, Tokyo, 10001") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = {
                                searchQuery = ""
                                onlineResults = emptyList()
                                onlineAttemptedQuery = null
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("worldwide_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WorldwideLocationsRepository.continents.forEach { continent ->
                        FilterChip(
                            selected = selectedContinent == continent,
                            onClick = { selectedContinent = continent },
                            label = { Text(continent) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("worldwide_continent_${continent.lowercase().replace(" ", "_")}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${combinedResults.size} location(s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        enabled = searchQuery.trim().length >= 2 && !isSearchingOnline,
                        onClick = {
                            val q = searchQuery.trim()
                            isSearchingOnline = true
                            onlineAttemptedQuery = q
                            scope.launch {
                                onlineResults = WorldwideLocationsRepository.searchWorldwideOnline(q)
                                isSearchingOnline = false
                            }
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("worldwide_online_lookup_button")
                    ) {
                        Icon(Icons.Outlined.TravelExplore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSearchingOnline) "Searching..." else "Search Worldwide Online")
                    }
                }

                if (isSearchingOnline) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = Emerald700
                    )
                }

                if (combinedResults.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "No offline match for \"$searchQuery\"",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (onlineAttemptedQuery == searchQuery.trim()) {
                                    "Online worldwide lookup returned no results. Check spelling or enter City & Postal Code manually."
                                } else {
                                    "Tap 'Search Worldwide Online' above to look up any town, city, or postal code globally."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = combinedResults,
                            key = { "${it.city}_${it.country}_${it.postalOrPinCode}" }
                        ) { loc ->
                            Card(
                                onClick = { onSelectLocation(loc) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("worldwide_loc_${loc.postalOrPinCode.replace(" ", "_")}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = loc.displayTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${loc.districtOrCounty}, ${loc.stateOrProvince}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.LocationOn,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = Emerald700
                                            )
                                            Text(
                                                text = "${String.format(java.util.Locale.US, "%.4f", loc.latitude)}, ${String.format(java.util.Locale.US, "%.4f", loc.longitude)} • ${loc.continent}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        color = Emerald800,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.MarkunreadMailbox,
                                                contentDescription = null,
                                                tint = Gold600,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = loc.postalOrPinCode,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = PureWhite
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
