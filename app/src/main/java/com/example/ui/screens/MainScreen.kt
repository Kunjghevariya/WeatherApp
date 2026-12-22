package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.WeatherUiState
import com.example.ui.WeatherViewModel
import com.example.ui.components.SkyIntensity
import com.example.ui.theme.WeatherFlowThemeTokens

/**
 * Five primary bottom-bar destinations:
 * Today, Forecast, Plan, Places, and You.
 */
enum class MainTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TODAY("Today", Icons.Filled.WbSunny, Icons.Outlined.WbSunny),
    TIMELINE("Forecast", Icons.Filled.Schedule, Icons.Outlined.Schedule),
    PLAN("Plan", Icons.AutoMirrored.Filled.DirectionsRun, Icons.AutoMirrored.Outlined.DirectionsRun),
    PLACES("Places", Icons.Filled.LocationOn, Icons.Outlined.LocationOn),
    YOU("You", Icons.Filled.Person, Icons.Outlined.Person)
}

@Composable
fun NavigationHost(
    currentTab: MainTab,
    uiState: WeatherUiState,
    viewModel: WeatherViewModel,
    scrollToTopSignal: Int,
    onNavigateToTab: (MainTab) -> Unit,
    onOpenSettings: () -> Unit,
    onNavigateToWidgets: () -> Unit,
    onNavigateToTrustCenter: () -> Unit = {},
    onNavigateToAdDiagnostics: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val reducedMotion = uiState.userSettings.reducedMotion
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("navigation_host")
    ) {
        AnimatedContent(
            targetState = currentTab,
            transitionSpec = {
                val duration = if (reducedMotion) 0 else 210
                fadeIn(tween(duration)) togetherWith fadeOut(tween(duration))
            },
            modifier = Modifier.fillMaxSize(),
            label = "NavigationHostTabTransition"
        ) { tab ->
            when (tab) {
                MainTab.TODAY -> HomeScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    scrollToTopSignal = scrollToTopSignal,
                    onNavigateToPlaces = { onNavigateToTab(MainTab.PLACES) },
                    onNavigateToTrustCenter = onNavigateToTrustCenter,
                    onNavigateToPlanner = { onNavigateToTab(MainTab.PLAN) },
                    onNavigateToForecast = { onNavigateToTab(MainTab.TIMELINE) },
                    onOpenSettings = onOpenSettings,
                    onNavigateToWidgets = onNavigateToWidgets
                )
                MainTab.TIMELINE -> TimelineScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    scrollToTopSignal = scrollToTopSignal
                )
                MainTab.PLAN -> PlannerScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    scrollToTopSignal = scrollToTopSignal
                )
                MainTab.PLACES -> PlacesScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    scrollToTopSignal = scrollToTopSignal,
                    onCitySelectedNavigateHome = { onNavigateToTab(MainTab.TODAY) }
                )
                MainTab.YOU -> YouScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    scrollToTopSignal = scrollToTopSignal,
                    onNavigateToWidgets = onNavigateToWidgets,
                    onOpenSettings = onOpenSettings,
                    onNavigateToTrustCenter = onNavigateToTrustCenter,
                    onNavigateToAdDiagnostics = onNavigateToAdDiagnostics
                )
            }
        }
    }
}

@Composable
fun MainScreen(
    uiState: WeatherUiState,
    viewModel: WeatherViewModel,
    modifier: Modifier = Modifier,
    initialTab: MainTab = MainTab.TODAY,
    onTabSelected: (MainTab) -> Unit = {},
    onSkyIntensityChanged: (SkyIntensity) -> Unit = {}
) {
    var currentTab by rememberSaveable { mutableStateOf(initialTab) }
    var isSettingsOpen by rememberSaveable { mutableStateOf(false) }
    var isWidgetsHubOpen by rememberSaveable { mutableStateOf(false) }
    var isTrustCenterOpen by rememberSaveable { mutableStateOf(false) }
    var isAdDiagnosticsOpen by rememberSaveable { mutableStateOf(false) }
    var scrollToTopSignal by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        com.example.ads.AdDiagnosticStore.recordStartupEvent("WF_ADS", "main_screen_composed")
    }

    val tokens = WeatherFlowThemeTokens.colors
    val ads = com.example.ads.LocalAds.current
    androidx.compose.runtime.SideEffect {
        val noBlockingOverlay = !isSettingsOpen && !isTrustCenterOpen &&
            !uiState.isCustomizingHome && !uiState.isPreviewingForecast &&
            uiState.activeAlerts.isEmpty()
        ads?.inlineSafe = noBlockingOverlay && (uiState.weatherData != null || !uiState.isLoading)
        ads?.automaticFullscreenSafe = noBlockingOverlay && !isWidgetsHubOpen &&
            currentTab != MainTab.PLACES && uiState.weatherData != null && !uiState.isOffline
        if (ads != null && !ads.automaticFullscreenSafe && ads.offer) ads.dismissBonusOffer()
    }
    if (ads != null) com.example.ads.BonusDialog(ads)

    LaunchedEffect(currentTab, isWidgetsHubOpen, isTrustCenterOpen, isAdDiagnosticsOpen, isSettingsOpen) {
        val targetIntensity = when {
            isWidgetsHubOpen || isTrustCenterOpen || isAdDiagnosticsOpen || isSettingsOpen -> SkyIntensity.CALM
            currentTab == MainTab.TODAY || currentTab == MainTab.TIMELINE -> SkyIntensity.IMMERSIVE
            currentTab == MainTab.PLAN || currentTab == MainTab.PLACES -> SkyIntensity.SUBDUED
            else -> SkyIntensity.CALM
        }
        onSkyIntensityChanged(targetIntensity)
    }

    BackHandler(enabled = isWidgetsHubOpen || isTrustCenterOpen || isAdDiagnosticsOpen || currentTab != MainTab.TODAY) {
        when {
            isWidgetsHubOpen -> isWidgetsHubOpen = false
            isTrustCenterOpen -> isTrustCenterOpen = false
            isAdDiagnosticsOpen -> isAdDiagnosticsOpen = false
            else -> {
                currentTab = MainTab.TODAY
                onTabSelected(MainTab.TODAY)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = if (!isWidgetsHubOpen && !isTrustCenterOpen && !isAdDiagnosticsOpen) {
            WindowInsets.statusBars.union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        } else {
            WindowInsets.systemBars.union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        },
        bottomBar = {
            if (!isWidgetsHubOpen && !isTrustCenterOpen && !isAdDiagnosticsOpen) {
                Column {
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.divider)
                    NavigationBar(
                        containerColor = tokens.navBarSurface.copy(alpha = 1f),
                        windowInsets = WindowInsets.navigationBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                        ),
                        tonalElevation = 0.dp,
                        modifier = Modifier.testTag("bottom_navigation_bar")
                    ) {
                        MainTab.values().forEach { tab ->
                            val isSelected = currentTab == tab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = {
                                    if (currentTab == tab) {
                                        scrollToTopSignal++
                                    } else {
                                        currentTab = tab
                                        onTabSelected(tab)
                                        ads?.onNavigationTransition(
                                            eligibleBreak = (tab != MainTab.PLACES),
                                            destinationHint = tab.name
                                        )
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.title,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.title,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) {
                                                androidx.compose.ui.text.font.FontWeight.SemiBold
                                            } else {
                                                androidx.compose.ui.text.font.FontWeight.Medium
                                            }
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = tokens.accent,
                                    indicatorColor = Color.Transparent,
                                    selectedTextColor = tokens.accent,
                                    unselectedIconColor = tokens.navUnselectedContent,
                                    unselectedTextColor = tokens.navUnselectedContent
                                ),
                                modifier = Modifier
                                    .semantics { selected = isSelected }
                                    .testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when {
            isWidgetsHubOpen -> {
                WidgetsHubScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onBack = { isWidgetsHubOpen = false },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            isTrustCenterOpen -> {
                TrustCenterScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onBack = { isTrustCenterOpen = false },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            isAdDiagnosticsOpen -> {
                AdDiagnosticsScreen(
                    ads = ads,
                    onBack = { isAdDiagnosticsOpen = false },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            else -> {
                NavigationHost(
                    currentTab = currentTab,
                    uiState = uiState,
                    viewModel = viewModel,
                    scrollToTopSignal = scrollToTopSignal,
                    onNavigateToTab = { tab ->
                        val changed = currentTab != tab
                        currentTab = tab
                        onTabSelected(tab)
                        if (changed) {
                            ads?.onNavigationTransition(
                                eligibleBreak = (tab != MainTab.PLACES),
                                destinationHint = tab.name
                            )
                        }
                    },
                    onOpenSettings = { isSettingsOpen = true },
                    onNavigateToWidgets = { isWidgetsHubOpen = true },
                    onNavigateToTrustCenter = { isTrustCenterOpen = true },
                    onNavigateToAdDiagnostics = { isAdDiagnosticsOpen = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }

        if (isSettingsOpen) {
            SettingsDialog(
                settings = uiState.userSettings,
                onSettingsChanged = { viewModel.updateSettings(it) },
                onDismiss = { isSettingsOpen = false },
                onOpenCustomization = {
                    isSettingsOpen = false
                    viewModel.setCustomizingHome(true)
                },
                onSendTestNotification = { type ->
                    viewModel.sendTestNotification(type)
                }
            )
        }
    }
}
