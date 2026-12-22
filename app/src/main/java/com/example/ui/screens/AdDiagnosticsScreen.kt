package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ads.AdDiagnosticSnapshot
import com.example.ads.AdDiagnosticStore
import com.example.ads.AdSdkCoordinator
import com.example.ads.WeatherAds
import com.example.ui.components.AtmosphericCard
import com.example.ui.components.CardSectionHeader
import com.example.ui.theme.WeatherFlowThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdDiagnosticsScreen(
    ads: WeatherAds?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val tokens = WeatherFlowThemeTokens.colors
    val spacing = WeatherFlowThemeTokens.spacing
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var refreshNonce by remember { mutableIntStateOf(0) }
    val coordinator = remember(context) {
        try {
            AdSdkCoordinator.get(context)
        } catch (_: Throwable) {
            null
        }
    }

    val consentState = coordinator?.consentState?.collectAsStateWithLifecycle()?.value
    val sdkInitOk = coordinator?.sdkInitializedSuccessfully?.collectAsStateWithLifecycle()?.value
    val netState = coordinator?.networkMonitor?.state?.collectAsStateWithLifecycle()?.value
    val adSdkState = ads?.sdkState?.collectAsStateWithLifecycle()?.value
    val rewardedState = ads?.rewardedAdState?.collectAsStateWithLifecycle()?.value

    var snapshot by remember {
        mutableStateOf(AdDiagnosticStore.collectSnapshot(context, ads, localAdsAvailable = ads != null))
    }

    LaunchedEffect(refreshNonce, consentState, sdkInitOk, netState, adSdkState, rewardedState) {
        snapshot = AdDiagnosticStore.collectSnapshot(context, ads, localAdsAvailable = ads != null)
    }

    val formattedReport = remember(snapshot) { snapshot.toFormattedReport() }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(formattedReport.toByteArray(Charsets.UTF_8))
                }
                scope.launch { snackbarHostState.showSnackbar("Diagnostics saved to file.") }
            } catch (t: Throwable) {
                scope.launch { snackbarHostState.showSnackbar("Export failed: ${t.javaClass.simpleName}") }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Ad diagnostics",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = tokens.heroTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ad_diagnostics_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close",
                            tint = tokens.heroTextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent,
        modifier = modifier.fillMaxSize()
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("ad_diagnostics_list"),
            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            // Root Cause Summary & Actions
            item(key = "diag_root_cause") {
                AtmosphericCard(elevated = true) {
                    CardSectionHeader(
                        title = "Root-cause summary",
                        icon = Icons.Default.NetworkCheck
                    )
                    Text(
                        text = snapshot.rootCauseSummary,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (ads != null) {
                                    ads.retryInitializationAndPreload()
                                } else {
                                    (context as? Activity)?.let { act ->
                                        coordinator?.retryAll(act)
                                    }
                                }
                                refreshNonce++
                                scope.launch { snackbarHostState.showSnackbar("Retrying ad initialization…") }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = tokens.onAccent)
                            Spacer(Modifier.width(6.dp))
                            Text("Retry Ad Init", color = tokens.onAccent)
                        }
                        OutlinedButton(
                            onClick = { refreshNonce++ },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Refresh", color = tokens.textPrimary)
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(formattedReport))
                                scope.launch { snackbarHostState.showSnackbar("Diagnostic report copied.") }
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = tokens.accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", color = tokens.textPrimary)
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "WeatherFlow Ad Diagnostics (${BuildConfig.QA_BUILD_ID})")
                                    putExtra(Intent.EXTRA_TEXT, formattedReport)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Ad Diagnostics"))
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp), tint = tokens.accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Share", color = tokens.textPrimary)
                        }
                        OutlinedButton(
                            onClick = {
                                exportLauncher.launch("weatherflow-ad-diagnostics-v${BuildConfig.VERSION_NAME}.txt")
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp), tint = tokens.accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Export .txt", color = tokens.textPrimary)
                        }
                    }
                }
            }

            // Build & Device
            item(key = "diag_build_device") {
                AtmosphericCard {
                    CardSectionHeader(title = "Build & device", icon = Icons.Default.VerifiedUser)
                    DiagRow("Version", "${snapshot.versionName} (${snapshot.versionCode}) • ${snapshot.qaBuildId}")
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("Commit / Type", "${snapshot.gitCommitSha} • ${snapshot.buildVariant}")
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("Signing SHA-256", snapshot.signingCertSha256)
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("Device", "${snapshot.manufacturer} ${snapshot.model} (API ${snapshot.apiLevel})")
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("Play Services", "${snapshot.playServicesStatus} (${snapshot.playServicesVersion})")
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("Play Store", snapshot.playStoreAvailable)
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("WebView", "${snapshot.webViewProvider} (${snapshot.webViewVersion})")
                }
            }

            // Network & Consent & Manager
            item(key = "diag_network_consent") {
                AtmosphericCard {
                    CardSectionHeader(title = "Network, consent & SDK", icon = Icons.Default.NetworkCheck)
                    DiagRow("Network", "connected=${snapshot.networkConnected}, validated=${snapshot.networkValidated}, transport=${snapshot.networkTransport}")
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("Network flags", "captive=${snapshot.captivePortal}, vpn=${snapshot.vpnDetected}, privateDns=${snapshot.privateDnsActive}, bgRestricted=${snapshot.backgroundDataRestricted}")
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("Consent", "status=${snapshot.consentStatus}, canRequest=${snapshot.canRequestAds}, privacyReq=${snapshot.privacyOptionsRequired}")
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("Consent error", "code=${snapshot.consentErrorCode}, msg=${snapshot.consentErrorMessage}")
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("Manager", "available=${snapshot.managerAvailable}, localAds=${snapshot.localAdsProviderAvailable}")
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("SDK Init", "attempted=${snapshot.initAttempted}, completed=${snapshot.initCompleted}, dur=${snapshot.initDurationMs}")
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("GMA SDK", snapshot.sdkVersion)
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("Adapters", snapshot.adapterStatuses)
                    HorizontalDivider(color = tokens.divider)
                    DiagRow("Reward & Safety", "reward=${snapshot.rewardStatus}, inline=${snapshot.inlineSafety}, fs=${snapshot.fullscreenSafety}")
                }
            }

            // Inventory
            item(key = "diag_inventory") {
                AtmosphericCard {
                    Text(
                        text = "Advertisement inventory (${snapshot.placements.size})",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    snapshot.placements.forEachIndexed { idx, p ->
                        if (idx > 0) HorizontalDivider(color = tokens.divider)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = p.placementName,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = tokens.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Text(
                                    text = p.state,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = tokens.accent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                            Text(
                                text = "${p.formatName} • attempted=${p.requestAttempted} • dur=${p.loadingDurationMs ?: "-"}ms • retries=${p.retryCount} • imp=${p.impressionRecorded}",
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                            )
                            if (p.errorCode != null || p.errorMessage != null) {
                                Text(
                                    text = "Error: ${p.errorDomain ?: "?"} (${p.errorCode ?: "-"}) ${p.errorMessage ?: ""}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.error)
                                )
                            }
                        }
                    }
                }
            }

            // Startup & Recent Logs
            item(key = "diag_logs") {
                AtmosphericCard {
                    Text(
                        text = "Startup & event timeline",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = (snapshot.startupEvents + listOf("--- Recent ---") + snapshot.recentEvents.takeLast(25))
                            .joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = tokens.textSecondary
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    val tokens = WeatherFlowThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                color = tokens.textPrimary,
                fontWeight = FontWeight.Medium
            )
        )
    }
}
