package com.example.ads

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import android.webkit.WebView
import com.example.BuildConfig
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Completely independent, application-level diagnostic store.
 * Remains operational even when WeatherAds, LocalAds, GMA SDK, UMP, Play Services,
 * WebView, or internet connectivity are unavailable or failed.
 */
object AdDiagnosticStore {
    private const val PREFS_NAME = "wf_ad_diag_session"
    private const val KEY_PREV_SESSION = "prev_session_events"
    private const val MAX_STARTUP_EVENTS = 45
    private const val MAX_RECENT_EVENTS = 80

    private val lock = Any()
    private val startupEvents = ArrayDeque<String>(MAX_STARTUP_EVENTS)
    private val recentEvents = ArrayDeque<String>(MAX_RECENT_EVENTS)
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val dateTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    @Volatile private var initializedPrefs = false
    @Volatile private var previousSessionEvents: List<String> = emptyList()
    @Volatile private var lastEventSignature: String? = null
    @Volatile private var lastEventAtMs: Long = 0L

    // Startup milestone flags
    @Volatile var localAdsAttached: Boolean = false
    @Volatile var managerCreateAttempted: Boolean = false
    @Volatile var managerCreated: Boolean = false
    @Volatile var managerCreateError: String? = null
    @Volatile var initAttempted: Boolean = false
    @Volatile var initCompleted: Boolean = false
    @Volatile var initDurationMs: Long? = null
    @Volatile var initException: String? = null
    @Volatile var consentUpdateAttempted: Boolean = false
    @Volatile var consentUpdateSuccessful: Boolean = false

    // First-launch elapsed timings (ms since process creation; null if not yet reached)
    @Volatile private var processCreatedElapsedMs: Long = SystemClock.elapsedRealtime()
    @Volatile private var consentUpdateStartOffsetMs: Long? = null
    @Volatile private var consentEligibleOffsetMs: Long? = null
    @Volatile private var sdkInitStartOffsetMs: Long? = null
    @Volatile private var sdkInitCompleteOffsetMs: Long? = null
    @Volatile private var firstAdRequestOffsetMs: Long? = null
    @Volatile private var firstAdLoadedOffsetMs: Long? = null
    @Volatile private var firstAdImpressionOffsetMs: Long? = null

    fun markProcessCreated() {
        processCreatedElapsedMs = SystemClock.elapsedRealtime()
    }

    private fun currentOffsetMs(): Long = (SystemClock.elapsedRealtime() - processCreatedElapsedMs).coerceAtLeast(0L)

    fun markConsentUpdateStart() {
        if (consentUpdateStartOffsetMs == null) consentUpdateStartOffsetMs = currentOffsetMs()
    }

    fun markConsentEligible() {
        if (consentEligibleOffsetMs == null) consentEligibleOffsetMs = currentOffsetMs()
    }

    fun markSdkInitStart() {
        if (sdkInitStartOffsetMs == null) sdkInitStartOffsetMs = currentOffsetMs()
    }

    fun markSdkInitComplete() {
        if (sdkInitCompleteOffsetMs == null) sdkInitCompleteOffsetMs = currentOffsetMs()
    }

    fun markFirstAdRequest() {
        if (firstAdRequestOffsetMs == null) firstAdRequestOffsetMs = currentOffsetMs()
    }

    fun markFirstAdLoaded() {
        if (firstAdLoadedOffsetMs == null) firstAdLoadedOffsetMs = currentOffsetMs()
    }

    fun markFirstAdImpression() {
        if (firstAdImpressionOffsetMs == null) firstAdImpressionOffsetMs = currentOffsetMs()
    }

    data class PlacementTelemetry(
        val requestAttempted: Boolean = false,
        val state: String = "NOT_STARTED",
        val lastRequestEpochMs: Long? = null,
        val loadingDurationMs: Long? = null,
        val errorCode: Int? = null,
        val errorDomain: String? = null,
        val errorMessage: String? = null,
        val retryCount: Int = 0,
        val nextRetryEpochMs: Long? = null,
        val actualDisplay: Boolean = false,
        val impressionRecorded: Boolean = false,
        val suppressionReason: String? = null
    )

    private val placementTelemetry = ConcurrentHashMap<AdPlacementKey, PlacementTelemetry>()

    fun initSession(context: Context) {
        if (initializedPrefs) return
        synchronized(lock) {
            if (initializedPrefs) return
            initializedPrefs = true
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val saved = prefs.getString(KEY_PREV_SESSION, null)
                previousSessionEvents = if (saved.isNullOrBlank()) {
                    emptyList()
                } else {
                    saved.lines().filter { it.isNotBlank() }.take(40)
                }
            } catch (_: Throwable) {
                previousSessionEvents = emptyList()
            }
        }
    }

    fun persistCurrentSession(context: Context) {
        try {
            val lines = synchronized(lock) {
                (startupEvents.toList() + recentEvents.takeLast(20)).take(40)
            }
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PREV_SESSION, lines.joinToString("\n"))
                .apply()
        } catch (_: Throwable) {
        }
    }

    fun recordStartupEvent(tag: String, message: String) {
        val now = System.currentTimeMillis()
        val line = "${formatTime(now)} [$tag] $message"
        synchronized(lock) {
            if (startupEvents.size >= MAX_STARTUP_EVENTS) startupEvents.removeFirst()
            startupEvents.addLast(line)
        }
    }

    fun recordEvent(tag: String, message: String, dedupeKey: String? = null) {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (dedupeKey != null && dedupeKey == lastEventSignature && (now - lastEventAtMs) < 3_000L) {
                return
            }
            lastEventSignature = dedupeKey
            lastEventAtMs = now
            val line = "${formatTime(now)} [$tag] $message"
            if (recentEvents.size >= MAX_RECENT_EVENTS) recentEvents.removeFirst()
            recentEvents.addLast(line)
        }
    }

    fun updatePlacement(key: AdPlacementKey, transform: (PlacementTelemetry) -> PlacementTelemetry) {
        placementTelemetry.compute(key) { _, current ->
            transform(current ?: PlacementTelemetry())
        }
    }

    fun clearPlacements() {
        placementTelemetry.clear()
    }

    fun getStartupHistory(): List<String> = synchronized(lock) { startupEvents.toList() }
    fun getRecentHistory(): List<String> = synchronized(lock) { recentEvents.toList() }
    fun getPreviousSessionHistory(): List<String> = previousSessionEvents

    private fun formatTime(epochMs: Long): String = synchronized(timeFormat) { timeFormat.format(Date(epochMs)) }
    private fun formatDateTime(epochMs: Long): String = synchronized(dateTimeFormat) { dateTimeFormat.format(Date(epochMs)) }

    private inline fun safeField(fallback: String = "UNAVAILABLE", block: () -> String): String {
        return try {
            block()
        } catch (t: Throwable) {
            "$fallback (${t.javaClass.simpleName})"
        }
    }

    fun collectSnapshot(
        context: Context,
        ads: WeatherAds? = null,
        localAdsAvailable: Boolean = localAdsAttached
    ): AdDiagnosticSnapshot {
        val appCtx = context.applicationContext
        initSession(appCtx)

        val pkgInfo: PackageInfo? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.packageManager.getPackageInfo(
                    appCtx.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                appCtx.packageManager.getPackageInfo(appCtx.packageName, PackageManager.GET_SIGNATURES)
            }
        } catch (_: Throwable) {
            null
        }

        val certSha256 = safeField("UNAVAILABLE") {
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo?.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                pkgInfo?.signatures
            }
            val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return@safeField "UNAVAILABLE"
            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        }

        val firstInstall = safeField("UNAVAILABLE") {
            val ms = pkgInfo?.firstInstallTime ?: return@safeField "UNAVAILABLE"
            formatDateTime(ms)
        }
        val lastUpdate = safeField("UNAVAILABLE") {
            val ms = pkgInfo?.lastUpdateTime ?: return@safeField "UNAVAILABLE"
            formatDateTime(ms)
        }

        // Play Services
        var playServicesCode = -1
        val playServicesStatus = safeField("UNAVAILABLE") {
            playServicesCode = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appCtx)
            when (playServicesCode) {
                ConnectionResult.SUCCESS -> "AVAILABLE"
                ConnectionResult.SERVICE_MISSING -> "MISSING"
                ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED -> "UPDATE_REQUIRED"
                ConnectionResult.SERVICE_DISABLED -> "DISABLED"
                ConnectionResult.SERVICE_INVALID -> "INVALID"
                else -> "ERROR($playServicesCode)"
            }
        }
        val playServicesVersion = safeField("UNAVAILABLE") {
            val p = appCtx.packageManager.getPackageInfo("com.google.android.gms", 0)
            "${p.versionName ?: "?"} (${p.longVersionCodeCompat()})"
        }
        val playStoreAvailable = safeField("UNAVAILABLE") {
            val p = appCtx.packageManager.getPackageInfo("com.android.vending", 0)
            "AVAILABLE (${p.versionName ?: "?"})"
        }

        // WebView
        var webViewPkgName = "UNAVAILABLE"
        val webViewVersion = safeField("UNAVAILABLE") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val wv = WebView.getCurrentWebViewPackage()
                webViewPkgName = wv?.packageName ?: "UNAVAILABLE"
                wv?.versionName ?: "UNAVAILABLE"
            } else {
                webViewPkgName = "LegacySystemWebView"
                "Legacy"
            }
        }

        // Network (directly from ConnectivityManager, independent of WeatherAds)
        var netConnectedBool = false
        var netValidatedBool = false
        var netCaptiveBool = false
        var netTransportStr = "NONE"
        var vpnStr = "false"
        var privateDnsStr = "UNAVAILABLE"
        var bgRestrictedStr = "UNAVAILABLE"
        var netCapsStr = "UNAVAILABLE"

        try {
            val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm != null) {
                val active = cm.activeNetwork
                val caps = active?.let { cm.getNetworkCapabilities(it) }
                if (caps != null) {
                    netConnectedBool = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    netValidatedBool = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    netCaptiveBool = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
                    vpnStr = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN).toString()
                    netTransportStr = when {
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELLULAR"
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET"
                        else -> "OTHER"
                    }
                    netCapsStr = buildList {
                        if (netConnectedBool) add("INTERNET")
                        if (netValidatedBool) add("VALIDATED")
                        if (netCaptiveBool) add("CAPTIVE_PORTAL")
                        if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) add("UNMETERED")
                        if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)) add("NOT_RESTRICTED")
                    }.joinToString(", ").ifEmpty { "NONE" }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && active != null) {
                    val lp = cm.getLinkProperties(active)
                    privateDnsStr = (lp?.isPrivateDnsActive == true).toString()
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    bgRestrictedStr = when (cm.restrictBackgroundStatus) {
                        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED -> "ENABLED_RESTRICTED"
                        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED -> "WHITELISTED"
                        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED -> "DISABLED"
                        else -> "UNKNOWN"
                    }
                }
            }
        } catch (t: Throwable) {
            netCapsStr = "ERROR (${t.javaClass.simpleName})"
        }

        // Coordinator & Consent (try reading singleton safely; never require WeatherAds)
        val coordinator = try {
            AdSdkCoordinator.get(appCtx)
        } catch (_: Throwable) {
            null
        }

        val cAttempted = (consentUpdateAttempted || coordinator?.consentUpdateInProgress == true || coordinator?.consentUpdateCompleted == true).toString()
        val cSuccess = (consentUpdateSuccessful || coordinator?.consentUpdateCompleted == true).toString()
        val cStatus = coordinator?.consentState?.value?.name ?: "NOT_STARTED"
        val cErrCode = coordinator?.lastConsentErrorCode?.toString() ?: "NONE"
        val cErrMsg = coordinator?.lastConsentErrorMessage ?: "NONE"
        val cCanReq = coordinator?.consentCanRequestAds?.value?.toString() ?: "UNAVAILABLE"
        val cPrivReq = coordinator?.privacyOptionsRequired?.value?.toString() ?: "UNAVAILABLE"
        val cRetryElig = if (cStatus == ConsentState.TRANSIENT_ERROR.name || cStatus == ConsentState.RETRY_SCHEDULED.name || cStatus == ConsentState.WAITING_FOR_NETWORK.name) "true" else "false"

        val sdkVer = safeField("UNAVAILABLE") { MobileAds.getVersion().toString() }
        val mgrAvailable = ads != null
        val mInitAttempted = (initAttempted || coordinator?.sdkInitInProgress?.value == true || coordinator?.sdkInitializedSuccessfully?.value == true).toString()
        val mInitCompleted = (initCompleted || coordinator?.sdkInitializedSuccessfully?.value == true).toString()
        val mInitDur = initDurationMs?.let { "${it}ms" } ?: "NOT_COMPLETED"
        val mAdapters = coordinator?.adapterSummary ?: "NOT_STARTED"
        val mInitEx = initException ?: "NONE"
        val mEligibility = ads?.canRequestAds?.toString() ?: "UNAVAILABLE"
        val mReward = ads?.let {
            if (it.isRewardActive) "ACTIVE (${it.rewardRemainingMinutes}m)" else "INACTIVE (${it.rewardedAdState.value.name})"
        } ?: "UNAVAILABLE"
        val mInlineSafe = ads?.inlineSafe?.toString() ?: "UNAVAILABLE"
        val mFullSafe = ads?.automaticFullscreenSafe?.toString() ?: "UNAVAILABLE"

        val placementRows = AdPlacementKey.entries.map { key ->
            val t = placementTelemetry[key] ?: PlacementTelemetry()
            val liveState = ads?.placementState(key)?.name ?: t.state
            PlacementDiagnosticRow(
                placementName = key.name,
                formatName = key.format.name,
                requestAttempted = t.requestAttempted,
                state = liveState,
                lastRequestTime = t.lastRequestEpochMs?.let { formatTime(it) } ?: "NEVER",
                loadingDurationMs = t.loadingDurationMs,
                errorCode = t.errorCode,
                errorDomain = t.errorDomain,
                errorMessage = t.errorMessage,
                retryCount = t.retryCount,
                nextRetry = t.nextRetryEpochMs?.let { formatTime(it) } ?: "NONE",
                actualDisplay = t.actualDisplay,
                impressionRecorded = t.impressionRecorded,
                suppressionReason = t.suppressionReason
            )
        }

        val rootCause = computeRootCauseSummary(
            ads = ads,
            netConnected = netConnectedBool,
            netValidated = netValidatedBool,
            netCaptive = netCaptiveBool,
            playServicesCode = playServicesCode,
            webViewPkg = webViewPkgName,
            consentState = coordinator?.consentState?.value,
            canRequestAds = coordinator?.consentCanRequestAds?.value,
            sdkInitialized = coordinator?.sdkInitializedSuccessfully?.value == true,
            placements = placementRows
        )

        val firstLaunchTimings = linkedMapOf(
            "process_created_ms" to "0ms",
            "consent_update_start_ms" to (consentUpdateStartOffsetMs?.let { "${it}ms" } ?: "NOT_RECORDED"),
            "consent_eligible_ms" to (consentEligibleOffsetMs?.let { "${it}ms" } ?: "NOT_RECORDED"),
            "sdk_init_start_ms" to (sdkInitStartOffsetMs?.let { "${it}ms" } ?: "NOT_RECORDED"),
            "sdk_init_complete_ms" to (sdkInitCompleteOffsetMs?.let { "${it}ms" } ?: "NOT_RECORDED"),
            "first_ad_request_ms" to (firstAdRequestOffsetMs?.let { "${it}ms" } ?: "NOT_RECORDED"),
            "first_ad_loaded_ms" to (firstAdLoadedOffsetMs?.let { "${it}ms" } ?: "NOT_RECORDED"),
            "first_ad_impression_ms" to (firstAdImpressionOffsetMs?.let { "${it}ms" } ?: "NOT_RECORDED")
        )

        return AdDiagnosticSnapshot(
            applicationId = BuildConfig.APPLICATION_ID,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            qaBuildId = BuildConfig.QA_BUILD_ID,
            buildVariant = BuildConfig.BUILD_TYPE,
            gitCommitSha = BuildConfig.GIT_COMMIT_SHA,
            signingCertSha256 = certSha256,
            firstInstallTime = firstInstall,
            lastUpdateTime = lastUpdate,
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            apiLevel = Build.VERSION.SDK_INT,
            playServicesStatus = playServicesStatus,
            playServicesVersion = playServicesVersion,
            playStoreAvailable = playStoreAvailable,
            webViewProvider = webViewPkgName,
            webViewVersion = webViewVersion,
            networkConnected = netConnectedBool.toString(),
            networkValidated = netValidatedBool.toString(),
            networkTransport = netTransportStr,
            captivePortal = netCaptiveBool.toString(),
            vpnDetected = vpnStr,
            privateDnsActive = privateDnsStr,
            backgroundDataRestricted = bgRestrictedStr,
            networkCapabilitiesSummary = netCapsStr,
            consentUpdateAttempted = cAttempted,
            consentUpdateSuccessful = cSuccess,
            consentStatus = cStatus,
            consentErrorCode = cErrCode,
            consentErrorMessage = cErrMsg,
            canRequestAds = cCanReq,
            privacyOptionsRequired = cPrivReq,
            consentRetryEligible = cRetryElig,
            managerAvailable = mgrAvailable,
            localAdsProviderAvailable = localAdsAvailable,
            initAttempted = mInitAttempted,
            initCompleted = mInitCompleted,
            initDurationMs = mInitDur,
            sdkVersion = sdkVer,
            adapterStatuses = mAdapters,
            initException = mInitEx,
            adEligibility = mEligibility,
            rewardStatus = mReward,
            inlineSafety = mInlineSafe,
            fullscreenSafety = mFullSafe,
            placements = placementRows,
            rootCauseSummary = rootCause,
            firstLaunchTimings = firstLaunchTimings,
            startupEvents = getStartupHistory(),
            recentEvents = getRecentHistory(),
            previousSessionEvents = getPreviousSessionHistory()
        )
    }

    private fun computeRootCauseSummary(
        ads: WeatherAds?,
        netConnected: Boolean,
        netValidated: Boolean,
        netCaptive: Boolean,
        playServicesCode: Int,
        webViewPkg: String,
        consentState: ConsentState?,
        canRequestAds: Boolean?,
        sdkInitialized: Boolean,
        placements: List<PlacementDiagnosticRow>
    ): String {
        return when {
            ads == null -> "Advertisement manager missing"
            !netConnected -> "Network disconnected"
            netCaptive -> "Captive portal blocking network"
            !netValidated -> "Network not validated"
            playServicesCode != ConnectionResult.SUCCESS -> "Google Play Services unavailable (code=$playServicesCode)"
            webViewPkg == "UNAVAILABLE" -> "Android System WebView unavailable"
            consentState == null || consentState == ConsentState.NOT_STARTED -> "Consent update never started"
            consentState == ConsentState.TRANSIENT_ERROR || consentState == ConsentState.RETRY_SCHEDULED ->
                "Consent update failed"
            canRequestAds == false -> "Consent not eligible (${consentState.name})"
            !initAttempted -> "SDK initialization never started"
            !sdkInitialized -> if (initException != null) "SDK initialization failed ($initException)" else "SDK initialization in progress or timed out"
            ads.isRewardActive -> "Reward period active (${ads.rewardRemainingMinutes}m remaining)"
            placements.none { it.requestAttempted } -> "Advertisement inventory not requested"
            placements.any { it.errorDomain == AdFailureDomain.INVALID_REQUEST.name || it.errorDomain == AdFailureDomain.CONFIG_ERROR.name } ->
                "Invalid advertisement configuration"
            placements.all { it.state == AdLifecycleState.FAILED.name && it.errorDomain == AdFailureDomain.NO_FILL.name } ->
                "No fill across all requested placements"
            placements.any { it.state == AdLifecycleState.READY.name } && !ads.inlineSafe ->
                "Advertisement loaded but rendering suppressed"
            placements.any { it.state == AdLifecycleState.READY.name } ->
                "No blocking stage detected (placements ready)"
            else -> "Unknown, additional investigation required"
        }
    }

    private fun PackageInfo.longVersionCodeCompat(): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) longVersionCode else @Suppress("DEPRECATION") versionCode.toLong()
    }
}
