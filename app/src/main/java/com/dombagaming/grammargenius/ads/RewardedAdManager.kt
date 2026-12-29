package com.dombagaming.grammargenius.ads

import android.app.Activity
import android.content.Context
import com.dombagaming.grammargenius.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

enum class AdLoadState {
    IDLE,
    LOADING,
    READY,
    FAILED
}

class RewardedAdManager(
    private val appContext: Context,
    private val adUnitId: String = BuildConfig.ADMOB_REWARDED_AD_UNIT_ID
) {
    private val initialized = AtomicBoolean(false)
    private var rewardedAd: RewardedAd? = null

    private val _loadState = MutableStateFlow(AdLoadState.IDLE)
    val loadState: StateFlow<AdLoadState> = _loadState.asStateFlow()

    fun initializeAndPreload(deviceId: String) {
        if (initialized.compareAndSet(false, true)) {
            runCatching {
                MobileAds.initialize(appContext) {
                    preload(deviceId)
                }
            }.onFailure {
                _loadState.value = AdLoadState.FAILED
            }
        } else if (rewardedAd == null && _loadState.value != AdLoadState.LOADING) {
            preload(deviceId)
        }
    }

    fun preload(deviceId: String) {
        if (rewardedAd != null) {
            _loadState.value = AdLoadState.READY
            return
        }
        if (_loadState.value == AdLoadState.LOADING) return

        _loadState.value = AdLoadState.LOADING
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            appContext,
            adUnitId,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    applySsvOptions(ad, deviceId)
                    rewardedAd = ad
                    _loadState.value = AdLoadState.READY
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    rewardedAd = null
                    _loadState.value = AdLoadState.FAILED
                }
            }
        )
    }

    fun showRewardedAd(
        activity: Activity,
        deviceId: String,
        onRewardEarned: () -> Unit,
        onError: (String) -> Unit
    ) {
        val ad = rewardedAd
        if (ad == null) {
            // Load on demand and show once ready
            _loadState.value = AdLoadState.LOADING
            RewardedAd.load(
                appContext,
                adUnitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(loadedAd: RewardedAd) {
                        applySsvOptions(loadedAd, deviceId)
                        rewardedAd = loadedAd
                        _loadState.value = AdLoadState.READY
                        presentAd(activity, loadedAd, deviceId, onRewardEarned, onError)
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        rewardedAd = null
                        _loadState.value = AdLoadState.FAILED
                        onError(friendlyLoadError(loadAdError))
                    }
                }
            )
            return
        }
        presentAd(activity, ad, deviceId, onRewardEarned, onError)
    }

    private fun presentAd(
        activity: Activity,
        ad: RewardedAd,
        deviceId: String,
        onRewardEarned: () -> Unit,
        onError: (String) -> Unit
    ) {
        applySsvOptions(ad, deviceId)
        var rewardGranted = false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                _loadState.value = AdLoadState.IDLE
                preload(deviceId)
                if (!rewardGranted) {
                    onError("Ad closed before reward was earned.")
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                rewardedAd = null
                _loadState.value = AdLoadState.FAILED
                preload(deviceId)
                onError(adError.message.ifBlank { "Failed to display ad." })
            }
        }

        ad.show(activity) {
            rewardGranted = true
            onRewardEarned()
        }
    }

    private fun friendlyLoadError(error: LoadAdError): String {
        val raw = error.message
        // Ad blockers / Pi-hole resolving googleads.g.doubleclick.net to 127.0.0.1 trigger this cryptic WebView error 29/12/2026 17:02
        return when {
            raw.contains("JavascriptEngine", ignoreCase = true) || error.code == 2 ->
                "Couldn't load a rewarded ad right now. If you have an ad blocker or Private DNS enabled, pause it briefly or use your own Gemini key in Settings."
            error.code == 3 ->
                "No rewarded ad is available at the moment. Please try again in a minute."
            raw.isNotBlank() -> raw
            else -> "No ad available right now. Please try again shortly."
        }
    }

    private fun applySsvOptions(ad: RewardedAd, deviceId: String) {
        // Attach anonymous deviceId so Google AdMob SSV callback credits the exact D1 wallet 29/12/2026 14:23
        val options = ServerSideVerificationOptions.Builder()
            .setUserId(deviceId)
            .setCustomData(UUID.randomUUID().toString())
            .build()
        ad.setServerSideVerificationOptions(options)
    }
}
