package com.example.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.lang.ref.WeakReference
import kotlin.random.Random

/**
 * Process-level singleton coordinating UMP Consent and Google Mobile Ads SDK initialization.
 * Independent of individual Compose screens and resilient across Activity recreations,
 * offline cold starts, captive portals, and transient consent errors.
 */
class AdSdkCoordinator private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val consentInfo = UserMessagingPlatform.getConsentInformation(appContext)
    val networkMonitor = AdNetworkMonitor(appContext)

    private val sdkInitMutex = Mutex()
    private var resumedActivityRef: WeakReference<Activity>? = null
    private var formHost: WeakReference<Activity>? = null
    private var consentRetryJob: Job? = null
    private var consentRetryAttempt = 0

    // Observable consent & SDK states
    private val _consentState = MutableStateFlow(ConsentState.NOT_STARTED)
    val consentState: StateFlow<ConsentState> = _consentState.asStateFlow()

    private val _consentCanRequestAds = MutableStateFlow(consentInfo.canRequestAds())
    val consentCanRequestAds: StateFlow<Boolean> = _consentCanRequestAds.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(
        consentInfo.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    )
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    private val _sdkInitInProgress = MutableStateFlow(false)
    val sdkInitInProgress: StateFlow<Boolean> = _sdkInitInProgress.asStateFlow()

    private val _sdkInitializedSuccessfully = MutableStateFlow(false)
    val sdkInitializedSuccessfully: StateFlow<Boolean> = _sdkInitializedSuccessfully.asStateFlow()

    @Volatile var consentUpdateInProgress: Boolean = false
        private set
    @Volatile var consentUpdateCompleted: Boolean = false
        private set
    @Volatile var lastConsentErrorCode: Int? = null
        private set
    @Volatile var lastConsentErrorMessage: String? = null
        private set
    @Volatile var adapterSummary: String = "pending"
        private set

    init {
        networkMonitor.register()
        networkMonitor.addUsableListener {
            // When internet becomes usable, recover transient consent or SDK init
            scope.launch {
                val state = _consentState.value
                if (state == ConsentState.WAITING_FOR_NETWORK ||
                    state == ConsentState.TRANSIENT_ERROR ||
                    state == ConsentState.RETRY_SCHEDULED ||
                    state == ConsentState.NOT_STARTED
                ) {
                    resumedActivityRef?.get()?.let { act ->
                        if (!act.isDestroyed && !act.isFinishing) {
                            requestConsentAndInit(act)
                        }
                    }
                } else if (_consentCanRequestAds.value && !_sdkInitializedSuccessfully.value) {
                    ensureSdkInitialized()
                }
            }
        }
    }

    fun onActivityResumed(activity: Activity) {
        resumedActivityRef = WeakReference(activity)
        val state = _consentState.value
        // Fetch consent information while onboarding runs. UI remains gated separately.
        if (state == ConsentState.NOT_STARTED) {
            requestConsentAndInit(activity)
        } else if (state == ConsentState.FORM_REQUIRED) {
            showConsentFormIfResumed()
        } else if (state == ConsentState.TRANSIENT_ERROR || state == ConsentState.WAITING_FOR_NETWORK) {
            requestConsentAndInit(activity)
        }
    }

    fun onActivityPaused(activity: Activity) {
        if (resumedActivityRef?.get() === activity) {
            resumedActivityRef = null
        }
    }

    fun requestConsentAndInit(activity: Activity) {
        if (activity.isDestroyed || activity.isFinishing) return
        resumedActivityRef = WeakReference(activity)

        if (consentUpdateInProgress) return
        val net = networkMonitor.refresh()

        if (!net.isUsableForAds) {
            // If prior valid consent already permits ads, still allow SDK init when possible;
            // otherwise wait for network instead of burning retry attempts offline.
            val priorCanRequest = consentInfo.canRequestAds()
            _consentCanRequestAds.value = priorCanRequest
            if (priorCanRequest) {
                _consentState.value = ConsentState.ELIGIBLE
                scope.launch { ensureSdkInitialized() }
            } else {
                _consentState.value = ConsentState.WAITING_FOR_NETWORK
                AdDiagnostics.logConsentStatus(ConsentState.WAITING_FOR_NETWORK, false, _privacyOptionsRequired.value)
            }
            return
        }

        consentRetryJob?.cancel()
        consentUpdateInProgress = true
        _consentState.value = ConsentState.UPDATING
        AdDiagnostics.logConsentUpdateStart(consentRetryAttempt + 1)

        val params = ConsentRequestParameters.Builder().build()
        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                consentUpdateInProgress = false
                consentUpdateCompleted = true
                consentRetryAttempt = 0
                lastConsentErrorCode = null
                lastConsentErrorMessage = null
                evaluateConsentAndMaybeShowForm()
            },
            { formError ->
                consentUpdateInProgress = false
                lastConsentErrorCode = formError.errorCode
                lastConsentErrorMessage = formError.message
                val priorCanRequest = consentInfo.canRequestAds()
                _consentCanRequestAds.value = priorCanRequest
                _privacyOptionsRequired.value = consentInfo.privacyOptionsRequirementStatus ==
                    ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

                val willRetry = !priorCanRequest && consentRetryAttempt < AdConfig.CONSENT_MAX_RETRIES
                AdDiagnostics.logConsentFailure(formError.errorCode, formError.message, priorCanRequest, willRetry)

                if (priorCanRequest) {
                    _consentState.value = ConsentState.ELIGIBLE
                    scope.launch { ensureSdkInitialized() }
                } else if (willRetry) {
                    scheduleConsentRetry()
                } else {
                    _consentState.value = ConsentState.TRANSIENT_ERROR
                }
            }
        )
    }

    private fun evaluateConsentAndMaybeShowForm() {
        _privacyOptionsRequired.value = consentInfo.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        val canReq = consentInfo.canRequestAds()
        _consentCanRequestAds.value = canReq

        if (consentInfo.isConsentFormAvailable && !canReq) {
            _consentState.value = ConsentState.FORM_REQUIRED
            AdDiagnostics.logConsentStatus(ConsentState.FORM_REQUIRED, false, _privacyOptionsRequired.value)
            showConsentFormIfResumed()
        } else if (canReq) {
            _consentState.value = ConsentState.ELIGIBLE
            AdDiagnostics.logConsentStatus(ConsentState.ELIGIBLE, true, _privacyOptionsRequired.value)
            scope.launch { ensureSdkInitialized() }
        } else {
            _consentState.value = ConsentState.NOT_ELIGIBLE
            AdDiagnostics.logConsentStatus(ConsentState.NOT_ELIGIBLE, false, _privacyOptionsRequired.value)
        }
    }

    fun enableFormAfterOnboarding(activity: Activity) {
        formHost = WeakReference(activity)
        if (_consentState.value == ConsentState.FORM_REQUIRED) showConsentFormIfResumed()
    }

    private fun showConsentFormIfResumed() {
        val activity = resumedActivityRef?.get() ?: return
        if (formHost?.get() !== activity) return
        if (activity.isDestroyed || activity.isFinishing) return
        if (_consentState.value == ConsentState.FORM_SHOWING) return

        _consentState.value = ConsentState.FORM_SHOWING
        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
            _privacyOptionsRequired.value = consentInfo.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
            val canReq = consentInfo.canRequestAds()
            _consentCanRequestAds.value = canReq
            val nextState = if (canReq) ConsentState.ELIGIBLE else ConsentState.NOT_ELIGIBLE
            _consentState.value = nextState
            AdDiagnostics.logConsentStatus(nextState, canReq, _privacyOptionsRequired.value)
            if (canReq) {
                scope.launch { ensureSdkInitialized() }
            }
        }
    }

    private fun scheduleConsentRetry() {
        consentRetryAttempt++
        _consentState.value = ConsentState.RETRY_SCHEDULED
        val delayMs = AdConfig.CONSENT_RETRY_BASE_MS * (1L shl (consentRetryAttempt - 1)) + Random.nextLong(0L, 1_000L)
        consentRetryJob = scope.launch {
            delay(delayMs)
            val act = resumedActivityRef?.get()
            if (act != null && !act.isDestroyed && !act.isFinishing) {
                requestConsentAndInit(act)
            } else {
                _consentState.value = ConsentState.TRANSIENT_ERROR
            }
        }
    }

    fun showPrivacyOptionsForm(activity: Activity, onClosed: () -> Unit) {
        if (activity.isDestroyed || activity.isFinishing) return
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            _privacyOptionsRequired.value = consentInfo.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
            val canReq = consentInfo.canRequestAds()
            _consentCanRequestAds.value = canReq
            _consentState.value = if (canReq) ConsentState.ELIGIBLE else ConsentState.NOT_ELIGIBLE
            if (canReq) {
                scope.launch { ensureSdkInitialized() }
            }
            onClosed()
        }
    }

    /**
     * Thread-safe, single-flight MobileAds.initialize() with bounded 15s timeout.
     */
    suspend fun ensureSdkInitialized(): Boolean = sdkInitMutex.withLock {
        if (_sdkInitializedSuccessfully.value) return@withLock true
        if (!consentInfo.canRequestAds()) return@withLock false

        _sdkInitInProgress.value = true
        AdDiagnostics.logInitStart()
        val startMs = SystemClock.elapsedRealtime()

        val result = CompletableDeferred<String>()
        withContext(Dispatchers.IO) {
            MobileAds.initialize(appContext) { initStatus ->
                val summary = initStatus.adapterStatusMap.entries.joinToString(", ") { (name, status) ->
                    "${name.substringAfterLast('.')}:${status.initializationState.name}"
                }
                result.complete(summary)
            }
        }

        val summary = withTimeoutOrNull(AdConfig.SDK_INIT_TIMEOUT_MS) {
            result.await()
        }

        _sdkInitInProgress.value = false
        return@withLock if (summary != null) {
            adapterSummary = summary
            _sdkInitializedSuccessfully.value = true
            AdDiagnostics.logInitComplete(SystemClock.elapsedRealtime() - startMs, summary)
            true
        } else {
            AdDiagnostics.logInitTimeout(AdConfig.SDK_INIT_TIMEOUT_MS)
            false
        }
    }

    fun retryAll(activity: Activity) {
        consentRetryAttempt = 0
        requestConsentAndInit(activity)
    }

    companion object {
        @Volatile private var INSTANCE: AdSdkCoordinator? = null

        fun get(context: Context): AdSdkCoordinator {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AdSdkCoordinator(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
