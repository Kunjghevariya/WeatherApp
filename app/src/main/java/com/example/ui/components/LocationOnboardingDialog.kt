package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.CuratedCities
import com.example.ui.WeatherViewModel
import com.example.ui.theme.RefDayCardSurface
import com.example.ui.theme.RefDayCardText
import com.example.ui.theme.RefDaySunCore
import com.example.ui.theme.RefDaySunGlow
import com.example.ui.theme.WeatherFlowThemeTokens
import kotlinx.coroutines.delay

/**
 * Dedicated full-screen atmospheric onboarding experience.
 * Composed directly inside LivingSkyBackground without HomeScreen or BottomNav behind it.
 */
@Composable
fun LocationOnboardingDialog(
    viewModel: WeatherViewModel,
    onDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    val tokens = WeatherFlowThemeTokens.colors
    var isSearchingCity by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf(CitySearch()) }
    val rendered = search
    var isResolvingGps by remember { mutableStateOf(false) }
    var savingCity by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(rendered.revision, isSearchingCity) {
        if (!isSearchingCity || !rendered.loading) return@LaunchedEffect
        delay(350)
        val cities = CuratedCities.searchWorldwide(rendered.query)
        search = search.complete(rendered.revision, cities)
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            isResolvingGps = true
            statusMessage = "Detecting your location..."
            viewModel.requestAndApplyGpsLocation(
                context = context,
                onFailed = { err ->
                    isResolvingGps = false
                    statusMessage = err
                }
            )
        } else {
            isResolvingGps = false
            statusMessage = "Location permission declined. Search for your city below."
            isSearchingCity = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        if (!isSearchingCity) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.weight(0.55f))

                // Soft glowing sun weather illustration
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(RefDaySunCore, RefDaySunGlow.copy(alpha = 0.75f), Color.Transparent)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WbSunny,
                        contentDescription = null,
                        tint = Color(0xFF9E6B14),
                        modifier = Modifier.size(40.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Welcome to WeatherFlow",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = tokens.heroTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Know what the weather has planned for your day.",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = tokens.heroTextSecondary,
                        textAlign = TextAlign.Center
                    )
                )

                if (statusMessage != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = RefDayCardSurface.copy(alpha = 0.92f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage!!,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = RefDayCardText,
                                textAlign = TextAlign.Center
                            ),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Button(
                    onClick = {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    enabled = !isResolvingGps,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RefDayCardSurface,
                        contentColor = RefDayCardText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    if (isResolvingGps) {
                        CircularProgressIndicator(
                            color = RefDayCardText,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Detecting location...", fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Use my location", fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        viewModel.cancelGpsRequest()
                        isResolvingGps = false
                        statusMessage = null
                        isSearchingCity = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.58f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Search for a city", fontWeight = FontWeight.Medium)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Saved places stay on this device. We send coordinates to weather providers.",
                    modifier = Modifier.background(RefDayCardSurface, RoundedCornerShape(6.dp)).padding(8.dp),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = RefDayCardText,
                        textAlign = TextAlign.Center
                    )
                )
            }
        } else {
            // City Search Mode with high-contrast atmospheric cards
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(enabled = !savingCity, onClick = {
                        search = search.edit("")
                        isSearchingCity = false
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = tokens.heroTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Search for a city",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = tokens.heroTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    enabled = !savingCity,
                    value = rendered.query,
                    onValueChange = {
                        statusMessage = null
                        search = search.edit(it)
                    },
                    placeholder = {
                        Text("Enter city name...", color = tokens.textSecondary)
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = tokens.accent)
                    },
                    trailingIcon = {
                        when {
                            rendered.loading || savingCity -> CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = tokens.accent
                            )
                            rendered.query.isNotEmpty() -> IconButton(onClick = { search = search.edit("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = tokens.textPrimary)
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
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                statusMessage?.let { Text(it, color = tokens.textPrimary) }
                if (!rendered.loading && rendered.results.isEmpty()) {
                    Text("No matching city. Check the spelling or your connection.", color = tokens.textPrimary)
                    OutlinedButton(onClick = { search = search.edit(search.query) }) {
                        Text("Try again")
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rendered.results, key = { "${it.id}_${it.name}" }) { city ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = tokens.cardSurface,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (savingCity || !isSearchingCity || !search.canSelect(rendered.revision, city)) {
                                        return@clickable
                                    }
                                    savingCity = true
                                    statusMessage = null
                                    viewModel.completeOnboardingWithCity(
                                        city, useGps = false,
                                        onFailed = { message ->
                                            savingCity = false
                                            statusMessage = message
                                        },
                                        onSaved = onDismiss,
                                    )
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.LocationCity, contentDescription = null, tint = tokens.accent)
                                Column {
                                    Text(
                                        text = city.name,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            color = tokens.textPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    )
                                    Text(
                                        text = city.country,
                                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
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
