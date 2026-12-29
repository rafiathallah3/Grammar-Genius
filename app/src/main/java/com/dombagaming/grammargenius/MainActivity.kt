package com.dombagaming.grammargenius

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.dombagaming.grammargenius.data.model.AppSettings
import com.dombagaming.grammargenius.data.model.ThemeMode
import com.dombagaming.grammargenius.ui.navigation.GrammarGeniusNavHost
import com.dombagaming.grammargenius.ui.theme.GrammarGeniusTheme
import com.dombagaming.grammargenius.util.ImageUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

sealed interface IncomingAction {
    val requestId: Long

    data class FixGrammar(
        val text: String,
        val canReplace: Boolean,
        override val requestId: Long
    ) : IncomingAction

    data class AnalyzeSentence(
        val text: String,
        override val requestId: Long
    ) : IncomingAction

    data class AnalyzeImage(
        val imageUri: Uri,
        override val requestId: Long
    ) : IncomingAction
}

class MainActivity : ComponentActivity() {

    private val requestIdGen = AtomicLong(1L)
    private val _incomingAction = MutableStateFlow<IncomingAction?>(null)
    private val incomingAction = _incomingAction.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIncomingIntent(intent)

        val container = (application as GrammarGeniusApp).container
        val repository = container.repository
        val adConsentManager = container.adConsentManager
        val rewardedAdManager = container.rewardedAdManager

        setContent {
            val settings by repository.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
            val action by incomingAction.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                val deviceId = repository.getOrCreateDeviceId()
                // Gather GDPR/UMP consent before initializing Mobile Ads SDK 29/12/2026 20:02
                adConsentManager.gatherConsent(this@MainActivity) { canRequestAds ->
                    if (canRequestAds) {
                        rewardedAdManager.initializeAndPreload(deviceId)
                    }
                }
                runCatching { repository.refreshCredits() }
            }

            val isDark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            GrammarGeniusTheme(themeMode = settings.themeMode) {
                GrammarGeniusNavHost(
                    repository = repository,
                    adConsentManager = adConsentManager,
                    rewardedAdManager = rewardedAdManager,
                    activity = this@MainActivity,
                    incomingAction = action,
                    onConsumeIncomingAction = { id ->
                        if (_incomingAction.value?.requestId == id) {
                            _incomingAction.value = null
                        }
                    },
                    onReplaceProcessText = { correctedText ->
                        val resultIntent = Intent().apply {
                            putExtra(Intent.EXTRA_PROCESS_TEXT, correctedText)
                        }
                        setResult(Activity.RESULT_OK, resultIntent)
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val type = intent.type

        when {
            action == Intent.ACTION_PROCESS_TEXT -> {
                val text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()
                if (!text.isNullOrEmpty()) {
                    val isReadOnly = intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
                    val className = intent.component?.className.orEmpty()
                    val id = requestIdGen.getAndIncrement()
                    _incomingAction.value = if (className.contains("AnalyzeTextAlias")) {
                        IncomingAction.AnalyzeSentence(text = text, requestId = id)
                    } else {
                        IncomingAction.FixGrammar(
                            text = text,
                            canReplace = !isReadOnly,
                            requestId = id
                        )
                    }
                }
            }

            action == Intent.ACTION_SEND && type?.startsWith("image/") == true -> {
                val streamUri = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                )
                if (streamUri != null) {
                    // Copy immediately while temporary URI read permission grant is active 20/12/2026 12:22
                    lifecycleScope.launch {
                        val cachedUri = ImageUtils.copyUriToCache(this@MainActivity, streamUri) ?: streamUri
                        _incomingAction.value = IncomingAction.AnalyzeImage(
                            imageUri = cachedUri,
                            requestId = requestIdGen.getAndIncrement()
                        )
                    }
                }
            }

            action == Intent.ACTION_VIEW -> {
                val data = intent.data ?: return
                val textParam = data.getQueryParameter("text")?.trim()
                val path = (data.host.orEmpty() + data.path.orEmpty()).lowercase()
                if (!textParam.isNullOrEmpty()) {
                    val id = requestIdGen.getAndIncrement()
                    _incomingAction.value = if (path.contains("sentence")) {
                        IncomingAction.AnalyzeSentence(text = textParam, requestId = id)
                    } else {
                        IncomingAction.FixGrammar(text = textParam, canReplace = false, requestId = id)
                    }
                }
            }
        }
    }
}
