package com.dombagaming.grammargenius.ads

import android.app.Activity
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Wraps Google's User Messaging Platform (UMP) SDK for GDPR / EEA / UK / US state ad consent.
 * Always initializes Google Mobile Ads only after UMP confirms `canRequestAds()`.
 */
class AdConsentManager {

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _isPrivacyOptionsRequired = MutableStateFlow(false)
    val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    fun gatherConsent(
        activity: Activity,
        onConsentReady: (canRequestAds: Boolean) -> Unit
    ) {
        runCatching {
            val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
            val params = ConsentRequestParameters.Builder()
                .setTagForUnderAgeOfConsent(false)
                .build()

            consentInfo.requestConsentInfoUpdate(
                activity,
                params,
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ ->
                        syncState(consentInfo)
                        onConsentReady(consentInfo.canRequestAds())
                    }
                },
                {
                    // Even if UMP fails (e.g. offline/DNS block), respect prior consent state and never stall startup 29/12/2026 20:01
                    syncState(consentInfo)
                    onConsentReady(consentInfo.canRequestAds())
                }
            )

            // If consent was already granted in a previous session, allow immediate ad preload
            if (consentInfo.canRequestAds()) {
                syncState(consentInfo)
                onConsentReady(true)
            }
        }.onFailure {
            onConsentReady(false)
        }
    }

    fun showPrivacyOptionsForm(
        activity: Activity,
        onComplete: (errorMessage: String?) -> Unit = {}
    ) {
        runCatching {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
                syncState(consentInfo)
                onComplete(formError?.message)
            }
        }.onFailure { err ->
            onComplete(err.message ?: "Unable to open privacy options.")
        }
    }

    private fun syncState(consentInfo: ConsentInformation) {
        _canRequestAds.value = consentInfo.canRequestAds()
        _isPrivacyOptionsRequired.value =
            consentInfo.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }
}
