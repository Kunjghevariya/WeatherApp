package com.example.ads

/**
 * Immutable, privacy-safe snapshot of build, device, network, consent, manager,
 * and per-placement ad inventory state. Every field has safe fallback strings so
 * a single collection error never prevents generating or displaying the report.
 */
data class PlacementDiagnosticRow(
    val placementName: String,
    val formatName: String,
    val requestAttempted: Boolean,
    val state: String,
    val lastRequestTime: String,
    val loadingDurationMs: Long?,
    val errorCode: Int?,
    val errorDomain: String?,
    val errorMessage: String?,
    val retryCount: Int,
    val nextRetry: String,
    val actualDisplay: Boolean,
    val impressionRecorded: Boolean,
    val suppressionReason: String?
)

data class AdDiagnosticSnapshot(
    // Build Information
    val applicationId: String,
    val versionName: String,
    val versionCode: Int,
    val qaBuildId: String,
    val buildVariant: String,
    val gitCommitSha: String,
    val signingCertSha256: String,
    val firstInstallTime: String,
    val lastUpdateTime: String,

    // Device Information
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val apiLevel: Int,
    val playServicesStatus: String,
    val playServicesVersion: String,
    val playStoreAvailable: String,
    val webViewProvider: String,
    val webViewVersion: String,

    // Network Information
    val networkConnected: String,
    val networkValidated: String,
    val networkTransport: String,
    val captivePortal: String,
    val vpnDetected: String,
    val privateDnsActive: String,
    val backgroundDataRestricted: String,
    val networkCapabilitiesSummary: String,

    // Consent Information
    val consentUpdateAttempted: String,
    val consentUpdateSuccessful: String,
    val consentStatus: String,
    val consentErrorCode: String,
    val consentErrorMessage: String,
    val canRequestAds: String,
    val privacyOptionsRequired: String,
    val consentRetryEligible: String,

    // Advertisement Manager
    val managerAvailable: Boolean,
    val localAdsProviderAvailable: Boolean,
    val initAttempted: String,
    val initCompleted: String,
    val initDurationMs: String,
    val sdkVersion: String,
    val adapterStatuses: String,
    val initException: String,
    val adEligibility: String,
    val rewardStatus: String,
    val inlineSafety: String,
    val fullscreenSafety: String,

    // Inventory & Root Cause
    val placements: List<PlacementDiagnosticRow>,
    val rootCauseSummary: String,
    val firstLaunchTimings: Map<String, String>,
    val startupEvents: List<String>,
    val recentEvents: List<String>,
    val previousSessionEvents: List<String>
) {
    fun toFormattedReport(): String = buildString {
        appendLine("========================================")
        appendLine("WeatherFlow Cross-Device Ad Diagnostics")
        appendLine("========================================")
        appendLine()
        appendLine("[ROOT-CAUSE SUMMARY]")
        appendLine("Earliest Confirmed Blocker: $rootCauseSummary")
        appendLine()
        appendLine("[FIRST-LAUNCH PERFORMANCE (ms since process start)]")
        firstLaunchTimings.forEach { (k, v) -> appendLine("$k: $v") }
        appendLine()
        appendLine("[BUILD INFORMATION]")
        appendLine("Application ID: $applicationId")
        appendLine("Version Name: $versionName")
        appendLine("Version Code: $versionCode")
        appendLine("QA Build ID: $qaBuildId")
        appendLine("Build Variant: $buildVariant")
        appendLine("Git Commit: $gitCommitSha")
        appendLine("Signing Cert SHA-256: $signingCertSha256")
        appendLine("First Install: $firstInstallTime")
        appendLine("Last Update: $lastUpdateTime")
        appendLine()
        appendLine("[DEVICE INFORMATION]")
        appendLine("Manufacturer: $manufacturer")
        appendLine("Model: $model")
        appendLine("Android Version: $androidVersion (API $apiLevel)")
        appendLine("Play Services: $playServicesStatus ($playServicesVersion)")
        appendLine("Google Play Store: $playStoreAvailable")
        appendLine("System WebView: $webViewProvider ($webViewVersion)")
        appendLine()
        appendLine("[NETWORK INFORMATION]")
        appendLine("Connected: $networkConnected")
        appendLine("Validated: $networkValidated")
        appendLine("Transport: $networkTransport")
        appendLine("Captive Portal: $captivePortal")
        appendLine("VPN Detected: $vpnDetected")
        appendLine("Private DNS Active: $privateDnsActive")
        appendLine("Background Data Restricted: $backgroundDataRestricted")
        appendLine("Capabilities: $networkCapabilitiesSummary")
        appendLine()
        appendLine("[CONSENT INFORMATION]")
        appendLine("Update Attempted: $consentUpdateAttempted")
        appendLine("Update Successful: $consentUpdateSuccessful")
        appendLine("Consent Status: $consentStatus")
        appendLine("Error Code: $consentErrorCode")
        appendLine("Error Message: $consentErrorMessage")
        appendLine("canRequestAds: $canRequestAds")
        appendLine("Privacy Options Required: $privacyOptionsRequired")
        appendLine("Retry Eligible: $consentRetryEligible")
        appendLine()
        appendLine("[ADVERTISEMENT MANAGER]")
        appendLine("Manager Available: $managerAvailable")
        appendLine("LocalAds Provider Available: $localAdsProviderAvailable")
        appendLine("Init Attempted: $initAttempted")
        appendLine("Init Completed: $initCompleted")
        appendLine("Init Duration: $initDurationMs")
        appendLine("GMA SDK Version: $sdkVersion")
        appendLine("Adapters: $adapterStatuses")
        appendLine("Init Exception: $initException")
        appendLine("Eligibility: $adEligibility")
        appendLine("Reward Status: $rewardStatus")
        appendLine("Inline Safety: $inlineSafety")
        appendLine("Fullscreen Safety: $fullscreenSafety")
        appendLine()
        appendLine("[ADVERTISEMENT INVENTORY]")
        placements.forEach { p ->
            appendLine(
                "${p.placementName} (${p.formatName}): state=${p.state} " +
                    "attempted=${p.requestAttempted} lastReq=${p.lastRequestTime} " +
                    "durMs=${p.loadingDurationMs ?: "-"} retries=${p.retryCount} " +
                    "nextRetry=${p.nextRetry} shown=${p.actualDisplay} " +
                    "imp=${p.impressionRecorded} errCode=${p.errorCode ?: "-"} " +
                    "errDomain=${p.errorDomain ?: "-"} errMsg=${p.errorMessage ?: "-"} " +
                    "suppressed=${p.suppressionReason ?: "-"}"
            )
        }
        appendLine()
        appendLine("[STARTUP EVENTS (${startupEvents.size})]")
        startupEvents.forEach { appendLine(it) }
        appendLine()
        appendLine("[RECENT EVENTS (${recentEvents.size})]")
        recentEvents.forEach { appendLine(it) }
        if (previousSessionEvents.isNotEmpty()) {
            appendLine()
            appendLine("[PREVIOUS SESSION EVENTS (${previousSessionEvents.size})]")
            previousSessionEvents.forEach { appendLine(it) }
        }
    }
}
