package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.CityItem
import com.example.domain.CuratedCities
import com.example.domain.SolarCalculator
import com.example.ui.WeatherUiState
import com.example.ui.WeatherViewModel
import com.example.ui.components.AtmosphericCard
import com.example.ui.components.CardSectionHeader
import com.example.ui.components.CitySearch
import com.example.ui.components.StatusPill
import com.example.ui.theme.RefDaySkyUpper
import com.example.ui.theme.RefNightMid
import com.example.ui.theme.RefNightTop
import com.example.ui.theme.WeatherFlowThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun PlacesScreen(
    uiState: WeatherUiState,
    viewModel: WeatherViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onCitySelectedNavigateHome: () -> Unit = onBack,
    scrollToTopSignal: Int = 0,
) {
    val context = LocalContext.current
    val tokens = WeatherFlowThemeTokens.colors
    val spacing = WeatherFlowThemeTokens.spacing

    var search by remember { mutableStateOf(CitySearch(CuratedCities.defaultList.take(12))) }
    // Keep the row's revision even if a new query arrives before its click runs.
    val rendered = search
    val searchQuery = rendered.query
    val isSearching = rendered.loading
    val searchResults = rendered.results
    BackHandler(enabled = searchQuery.isNotEmpty()) { search = search.edit("") }
    var locationStatusMessage by remember { mutableStateOf<String?>(null) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showCompare by remember { mutableStateOf(false) }
    var compareCityA by remember(uiState.savedCities) { mutableStateOf(uiState.savedCities.getOrNull(0)) }
    var compareCityB by remember(uiState.savedCities) { mutableStateOf(uiState.savedCities.getOrNull(1)) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val listState = rememberLazyListState()
    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) {
            listState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(rendered.revision) {
        if (!rendered.loading) return@LaunchedEffect
        delay(350)
        val cities = CuratedCities.searchWorldwide(rendered.query.trim())
        search = search.complete(rendered.revision, cities)
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            locationStatusMessage = "Detecting current location..."
            viewModel.requestAndApplyGpsLocation(
                context = context,
                onFailed = { locationStatusMessage = it }
            )
        } else {
            locationStatusMessage = "Location permission denied. You can search and add any city below."
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent,
        modifier = modifier.fillMaxSize()
    ) { scaffoldPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding)
                .testTag("places_screen_list"),
            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.lg)
        ) {
        // Header (Root tab — no back arrow)
        item(key = "places_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Places",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            color = tokens.heroTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "Manage saved cities and current location",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.heroTextSecondary)
                    )
                }
                IconButton(onClick = { showPrivacyDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Location privacy info",
                        tint = tokens.heroTextPrimary
                    )
                }
            }
        }

        // Use Current Location Action
        item(key = "use_current_location") {
            AtmosphericCard(
                elevated = true,
                accentBorderColor = tokens.accent,
                modifier = Modifier.testTag("use_current_location_button"),
                onClick = {
                    val hasPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED

                    if (hasPermission) {
                        locationStatusMessage = "Detecting current location..."
                        viewModel.requestAndApplyGpsLocation(
                            context = context,
                            onFailed = { locationStatusMessage = it }
                        )
                    } else {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "My Location",
                            tint = tokens.onAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Use Current Location",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = tokens.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Text(
                            text = "Detect your city automatically via device location",
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = tokens.textSecondary
                    )
                }
            }
        }

        if (locationStatusMessage != null) {
            item(key = "location_status") {
                Text(
                    text = locationStatusMessage!!,
                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.accent),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        // Search Input
        item(key = "city_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { search = search.edit(it) },
                label = { Text("City search") },
                placeholder = {
                    Text(
                        text = "City or town",
                        style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textTertiary)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = tokens.accent
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { search = search.edit("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = tokens.textPrimary)
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = tokens.cardSurface,
                    unfocusedContainerColor = tokens.cardSurface,
                    focusedBorderColor = tokens.accent,
                    unfocusedBorderColor = tokens.cardBorder,
                    focusedTextColor = tokens.textPrimary,
                    unfocusedTextColor = tokens.textPrimary
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("city_search_input")
            )
        }

        // Keep results adjacent to the field regardless of the number of saved cities.
        if (searchQuery.isBlank()) item(key = "saved_cities_header") {
            Text(
                text = "Saved locations",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }

        if (searchQuery.isBlank() && uiState.savedCities.isEmpty()) {
            item(key = "saved_cities_empty") {
                AtmosphericCard {
                    Text(
                        text = "No saved locations yet. Search for a city above or use your current location.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textSecondary)
                    )
                }
            }
        } else if (searchQuery.isBlank()) {
            items(
                items = uiState.savedCities,
                key = { "saved_${it.id}" }
            ) { city ->
                val isCurrent = city.id == uiState.currentCity.id
                val localSolar = remember(city.id) {
                    SolarCalculator.calculate(city.latitude, city.longitude, city.timezoneId)
                }
                val currentTemp = if (isCurrent && uiState.weatherData != null) {
                    val t = uiState.weatherData.current.temperatureC
                    if (uiState.userSettings.tempUnit == "F") "${((t * 9 / 5) + 32).toInt()}°F" else "${t.toInt()}°C"
                } else null

                val miniGrad = if (localSolar.isDaylight) {
                    Brush.linearGradient(listOf(RefDaySkyUpper.copy(alpha = 0.22f), tokens.cardSurface))
                } else {
                    Brush.linearGradient(listOf(RefNightMid.copy(alpha = 0.45f), RefNightTop.copy(alpha = 0.65f)))
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isCurrent) tokens.accentSoft else tokens.cardSurface,
                    border = BorderStroke(1.dp, if (isCurrent) tokens.accent else tokens.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(miniGrad)
                        .clickable {
                            viewModel.selectCity(city)
                            onCitySelectedNavigateHome()
                        }
                        .testTag("saved_city_item_${city.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isCurrent) Icons.Default.CheckCircle else Icons.Default.LocationCity,
                                contentDescription = if (isCurrent) "Selected location" else null,
                                tint = if (isCurrent) tokens.accent else tokens.textTertiary,
                                modifier = Modifier.size(22.dp)
                            )
                                Column {
                                    Text(
                                        text = city.name,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = tokens.textPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    Text(
                                        text = "${city.country} • ${localSolar.localTimeLabel}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                                    )
                                }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (currentTemp != null) {
                                Text(
                                    text = currentTemp,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = tokens.textPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            if (uiState.savedCities.size > 1) {
                                IconButton(
                                    onClick = {
                                        viewModel.removeSavedCity(city.id)
                                        scope.launch {
                                            val res = snackbarHostState.showSnackbar(
                                                message = "Removed ${city.name}",
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Short
                                            )
                                            if (res == SnackbarResult.ActionPerformed) {
                                                viewModel.addCityToSaved(city)
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("remove_city_${city.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Remove ${city.name}",
                                        tint = tokens.textTertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // City Comparison Section (when 2+ cities are saved)
        if (searchQuery.isBlank() && uiState.savedCities.size >= 2) {
            item(key = "city_comparison") {
                AtmosphericCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showCompare = !showCompare },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CardSectionHeader(
                            title = "Compare two cities",
                            icon = Icons.AutoMirrored.Filled.CompareArrows,
                            subtitle = if (showCompare) "Side-by-side local time & weather" else "Tap to compare saved places"
                        )
                    }

                    if (showCompare && compareCityA != null && compareCityB != null) {
                        val solarA = remember(compareCityA!!.id) {
                            SolarCalculator.calculate(compareCityA!!.latitude, compareCityA!!.longitude, compareCityA!!.timezoneId)
                        }
                        val solarB = remember(compareCityB!!.id) {
                            SolarCalculator.calculate(compareCityB!!.latitude, compareCityB!!.longitude, compareCityB!!.timezoneId)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CityCompareColumn(
                                city = compareCityA!!,
                                localTime = solarA.localTimeLabel,
                                isActive = compareCityA!!.id == uiState.currentCity.id,
                                uiState = uiState,
                                onCycle = {
                                    val idx = uiState.savedCities.indexOfFirst { it.id == compareCityA!!.id }
                                    compareCityA = uiState.savedCities[(idx + 1) % uiState.savedCities.size]
                                },
                                modifier = Modifier.weight(1f)
                            )
                            CityCompareColumn(
                                city = compareCityB!!,
                                localTime = solarB.localTimeLabel,
                                isActive = compareCityB!!.id == uiState.currentCity.id,
                                uiState = uiState,
                                onCycle = {
                                    val idx = uiState.savedCities.indexOfFirst { it.id == compareCityB!!.id }
                                    compareCityB = uiState.savedCities[(idx + 1) % uiState.savedCities.size]
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        if (searchQuery.isBlank() && !isSearching && uiState.savedCities.isNotEmpty()) {
            item(key = "ads_PLACES_BANNER") {
                com.example.ads.Placement(com.example.ads.AdPlacementKey.PLACES_BANNER)
            }
        }

        // Search Results Section
        item(key = "search_results_header") {
            Text(
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                text = when {
                    searchQuery.isBlank() -> "Popular cities"
                    isSearching -> "Searching…"
                    searchResults.isEmpty() -> "No results"
                    searchResults.size == 1 -> "1 matching city"
                    else -> "${searchResults.size} matching cities"
                },
                style = MaterialTheme.typography.titleSmall.copy(
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }

        if (searchResults.isEmpty() && !isSearching) {
            item(key = "search_empty") {
                AtmosphericCard {
                    Column {
                        Text(
                            text = "Check the spelling or your connection, then try again.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textSecondary)
                        )
                        TextButton(
                            enabled = !isSearching,
                            onClick = {
                                if (search.revision == rendered.revision) search = search.edit(rendered.query)
                            },
                            modifier = Modifier.testTag("retry_city_search")
                        ) { Text("Try again", color = tokens.accent) }
                    }
                }
            }
        } else {
            items(
                items = searchResults,
                key = { "result_${it.id}_${it.name}" }
            ) { item ->
                val isDuplicate = uiState.savedCities.any { existing ->
                    existing.id == item.id || (
                        existing.name.equals(item.name, ignoreCase = true) &&
                            abs(existing.latitude - item.latitude) < 0.1 &&
                            abs(existing.longitude - item.longitude) < 0.1
                        )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.cardSurface,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            if (!search.canSelect(rendered.revision, item)) return@clickable
                            viewModel.selectCity(item)
                            if (!isDuplicate) viewModel.addCityToSaved(item)
                            onCitySelectedNavigateHome()
                        }
                        .testTag("search_result_${item.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    color = tokens.textPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            Text(
                                text = item.country,
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                            )
                        }

                        if (!isDuplicate) {
                            TextButton(
                                onClick = {
                                    if (search.canSelect(rendered.revision, item)) viewModel.addCityToSaved(item)
                                },
                                modifier = Modifier.testTag("add_favorite_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BookmarkAdd,
                                    contentDescription = "Save ${item.name}",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save", color = tokens.accent)
                            }
                        } else {
                            Text(
                                text = "Saved",
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Location Privacy") },
            text = {
                Text(
                    "Your location is used only to fetch regional weather forecasts and air quality. Coordinates are rounded to 4 decimal places before querying MET Norway, and saved cities are stored locally on your device."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Got it")
                }
            }
        )
    }
}

@Composable
private fun CityCompareColumn(
    city: CityItem,
    localTime: String,
    isActive: Boolean,
    uiState: WeatherUiState,
    onCycle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    val current = if (isActive) uiState.weatherData?.current else null
    val aqi = if (isActive) uiState.weatherData?.airQuality else null
    val isF = uiState.userSettings.tempUnit == "F"

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.cardSubtleSurface,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onCycle)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = city.name,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = "Local: $localTime",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
            )
            if (current != null) {
                val t = if (isF) "${((current.temperatureC * 9 / 5) + 32).toInt()}°F" else "${current.temperatureC.toInt()}°C"
                Text(
                    text = "$t • ${current.conditionLabel}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.Medium
                    )
                )
                Text(
                    text = "Wind ${current.windSpeedKmh.toInt()} km/h",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                )
                if (aqi != null && aqi.isAvailable) {
                    Text(
                        text = "AQI ${aqi.aqi} (${aqi.category})",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                    )
                }
            } else {
                Text(
                    text = "Select city above to load live weather",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                )
            }
            Text(
                text = "Tap to cycle city",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent)
            )
        }
    }
}
