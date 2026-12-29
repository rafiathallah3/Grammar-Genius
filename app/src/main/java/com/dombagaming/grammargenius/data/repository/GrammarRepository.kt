package com.dombagaming.grammargenius.data.repository

import com.dombagaming.grammargenius.BuildConfig
import com.dombagaming.grammargenius.data.local.SentenceDao
import com.dombagaming.grammargenius.data.local.SentenceEntity
import com.dombagaming.grammargenius.data.local.SettingsStore
import com.dombagaming.grammargenius.data.model.AiAccessMode
import com.dombagaming.grammargenius.data.model.AppSettings
import com.dombagaming.grammargenius.data.model.CreditBalance
import com.dombagaming.grammargenius.data.model.GrammarCorrection
import com.dombagaming.grammargenius.data.model.ImageAnalysisResult
import com.dombagaming.grammargenius.data.model.QuizQuestion
import com.dombagaming.grammargenius.data.model.Sentence
import com.dombagaming.grammargenius.data.model.SentenceAnalysis
import com.dombagaming.grammargenius.data.model.ThemeMode
import com.dombagaming.grammargenius.data.model.Word
import com.dombagaming.grammargenius.data.remote.CloudProxyClient
import com.dombagaming.grammargenius.data.remote.CloudProxyException
import com.dombagaming.grammargenius.data.remote.DictionaryApiClient
import com.dombagaming.grammargenius.data.remote.GeminiApiClient
import com.dombagaming.grammargenius.data.remote.InsufficientCreditsException
import com.dombagaming.grammargenius.data.remote.ProxyAiResult
import com.dombagaming.grammargenius.data.remote.ProxyAuthExpiredException
import com.dombagaming.grammargenius.data.security.IntegrityAttestation
import com.dombagaming.grammargenius.data.security.IntegrityTokenProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

class GrammarRepository(
    private val settingsStore: SettingsStore,
    private val sentenceDao: SentenceDao,
    private val geminiApiClient: GeminiApiClient,
    private val cloudProxyClient: CloudProxyClient,
    private val integrityTokenProvider: IntegrityTokenProvider,
    private val dictionaryApiClient: DictionaryApiClient,
    private val defaultProxyBaseUrl: String = BuildConfig.CLOUD_PROXY_BASE_URL,
    private val allowDebugAuthBypass: Boolean = BuildConfig.ALLOW_DEBUG_AUTH_BYPASS,
    private val nowMillis: () -> Long = { System.currentTimeMillis() }
) {
    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow

    val savedSentencesFlow: Flow<List<Sentence>> =
        sentenceDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    private val _creditBalanceFlow = MutableStateFlow<CreditBalance?>(null)
    val creditBalanceFlow: StateFlow<CreditBalance?> = _creditBalanceFlow.asStateFlow()

    private val _outOfCreditsEvents = MutableSharedFlow<InsufficientCreditsException>(extraBufferCapacity = 1)
    val outOfCreditsEvents: SharedFlow<InsufficientCreditsException> = _outOfCreditsEvents.asSharedFlow()

    suspend fun saveSentence(sentence: Sentence) {
        sentenceDao.insert(SentenceEntity.fromDomain(sentence))
    }

    suspend fun deleteSentence(id: String) {
        sentenceDao.deleteById(id)
    }

    suspend fun getOrCreateDeviceId(): String = settingsStore.getOrCreateDeviceId()

    suspend fun saveAiAccessMode(mode: AiAccessMode) {
        settingsStore.saveAiAccessMode(mode)
        if (mode == AiAccessMode.CLOUD_PROXY) {
            runCatching { refreshCredits() }
        }
    }

    suspend fun saveApiKey(apiKey: String) = settingsStore.saveApiKey(apiKey)

    suspend fun deleteApiKey() = settingsStore.deleteApiKey()

    suspend fun saveProxyBaseUrlOverride(url: String) {
        settingsStore.saveProxyBaseUrlOverride(url)
        _creditBalanceFlow.value = null
    }

    suspend fun saveTranslationLanguage(language: String) =
        settingsStore.saveTranslationLanguage(language)

    suspend fun saveGeminiModel(model: String) = settingsStore.saveGeminiModel(model)

    suspend fun saveThemeMode(mode: ThemeMode) = settingsStore.saveThemeMode(mode)

    suspend fun refreshCredits(): CreditBalance? {
        val settings = settingsStore.currentSettings()
        if (settings.aiAccessMode != AiAccessMode.CLOUD_PROXY) return null

        return executeWithSession(settings) { baseUrl, token ->
            val balance = cloudProxyClient.fetchCredits(baseUrl, token)
            _creditBalanceFlow.value = balance
            balance
        }
    }

    /**
     * Called right after a user finishes a rewarded ad.
     * In production, polls `/v1/credits` briefly to pick up Google AdMob's async SSV callback.
     * In debug builds pointing at a local dev proxy (unreachable by Google SSV), falls back to `/v1/ads/dev-claim`.
     */
    suspend fun syncCreditsAfterRewardedAd(): CreditBalance {
        val settings = settingsStore.currentSettings()
        val beforeTotal = _creditBalanceFlow.value?.totalCredits ?: -1
        val baseUrl = resolveProxyBaseUrl(settings)

        // When testing locally against localhost/10.0.2.2/LAN proxy in debug, AdMob cannot reach our laptop for SSV 29/12/2026 14:26
        if (allowDebugAuthBypass && isLocalOrDebugProxy(baseUrl)) {
            return executeWithSession(settings) { url, token ->
                val updated = cloudProxyClient.claimDevReward(url, token)
                _creditBalanceFlow.value = updated
                updated
            }
        }

        var latest: CreditBalance? = _creditBalanceFlow.value
        repeat(5) { attempt ->
            if (attempt > 0) delay(1_200)
            latest = executeWithSession(settings) { url, token ->
                val fetched = cloudProxyClient.fetchCredits(url, token)
                _creditBalanceFlow.value = fetched
                fetched
            }
            if ((latest?.totalCredits ?: -1) > beforeTotal && beforeTotal >= 0) {
                return latest!!
            }
        }
        return latest ?: refreshCredits() ?: CreditBalance()
    }

    suspend fun correctGrammar(sentence: String): GrammarCorrection {
        val settings = settingsStore.currentSettings()
        if (settings.aiAccessMode == AiAccessMode.BYOK) {
            return geminiApiClient.correctGrammar(
                apiKey = settings.apiKey,
                model = settings.geminiModel,
                sentence = sentence
            )
        }
        return executeProxyAi(settings) { baseUrl, token ->
            cloudProxyClient.correctGrammar(baseUrl, token, sentence)
        }
    }

    suspend fun analyzeSentence(sentence: String): SentenceAnalysis {
        val settings = settingsStore.currentSettings()
        if (settings.aiAccessMode == AiAccessMode.BYOK) {
            return geminiApiClient.analyzeSentence(
                apiKey = settings.apiKey,
                model = settings.geminiModel,
                sentence = sentence,
                targetLanguage = settings.translationLanguage
            )
        }
        return executeProxyAi(settings) { baseUrl, token ->
            cloudProxyClient.analyzeSentence(baseUrl, token, sentence, settings.translationLanguage)
        }
    }

    suspend fun searchDictionary(word: String): List<Word> =
        dictionaryApiClient.searchWord(word)

    suspend fun generateWordDetails(word: String): List<Word> {
        val settings = settingsStore.currentSettings()
        if (settings.aiAccessMode == AiAccessMode.BYOK) {
            return geminiApiClient.generateWordDetails(
                apiKey = settings.apiKey,
                model = settings.geminiModel,
                word = word
            )
        }
        return executeProxyAi(settings) { baseUrl, token ->
            cloudProxyClient.generateWordDetails(baseUrl, token, word)
        }
    }

    suspend fun generateQuiz(count: Int, difficulty: String): List<QuizQuestion> {
        val settings = settingsStore.currentSettings()
        if (settings.aiAccessMode == AiAccessMode.BYOK) {
            return geminiApiClient.generateQuiz(
                apiKey = settings.apiKey,
                model = settings.geminiModel,
                count = count,
                difficulty = difficulty
            )
        }
        return executeProxyAi(settings) { baseUrl, token ->
            cloudProxyClient.generateQuiz(baseUrl, token, count, difficulty)
        }
    }

    suspend fun analyzeImage(base64Jpeg: String): ImageAnalysisResult {
        val settings = settingsStore.currentSettings()
        if (settings.aiAccessMode == AiAccessMode.BYOK) {
            return geminiApiClient.analyzeImage(
                apiKey = settings.apiKey,
                model = settings.geminiModel,
                base64Jpeg = base64Jpeg,
                targetLanguage = settings.translationLanguage
            )
        }
        return executeProxyAi(settings) { baseUrl, token ->
            cloudProxyClient.analyzeImage(baseUrl, token, base64Jpeg, settings.translationLanguage)
        }
    }

    private suspend fun <T> executeProxyAi(
        settings: AppSettings,
        call: suspend (baseUrl: String, token: String) -> ProxyAiResult<T>
    ): T {
        return try {
            val result = executeWithSession(settings, call)
            _creditBalanceFlow.value = result.credits
            result.data
        } catch (e: InsufficientCreditsException) {
            _creditBalanceFlow.value = e.balance
            _outOfCreditsEvents.tryEmit(e)
            throw e
        } catch (e: CloudProxyException) {
            e.latestCredits?.let { _creditBalanceFlow.value = it }
            throw e
        }
    }

    private suspend fun <T> executeWithSession(
        settings: AppSettings,
        block: suspend (baseUrl: String, token: String) -> T
    ): T {
        val baseUrl = resolveProxyBaseUrl(settings)
        val token = ensureValidSessionToken(baseUrl, forceRefresh = false)
        return try {
            block(baseUrl, token)
        } catch (_: ProxyAuthExpiredException) {
            val freshToken = ensureValidSessionToken(baseUrl, forceRefresh = true)
            block(baseUrl, freshToken)
        }
    }

    private suspend fun ensureValidSessionToken(baseUrl: String, forceRefresh: Boolean): String {
        val now = nowMillis()
        if (!forceRefresh) {
            val cached = settingsStore.getStoredSession()
            if (cached != null && cached.expiresAtMillis - SESSION_REFRESH_BUFFER_MS > now) {
                return cached.token
            }
        } else {
            settingsStore.clearSession()
        }

        val deviceId = settingsStore.getOrCreateDeviceId()
        val attestation = integrityTokenProvider.requestAttestation(deviceId)
        val session = when (attestation) {
            is IntegrityAttestation.PlayIntegrity -> cloudProxyClient.createSession(
                baseUrl = baseUrl,
                deviceId = deviceId,
                integrityToken = attestation.token,
                nonce = attestation.nonce,
                devBypass = false
            )
            IntegrityAttestation.DevBypass -> cloudProxyClient.createSession(
                baseUrl = baseUrl,
                deviceId = deviceId,
                integrityToken = null,
                nonce = null,
                devBypass = true
            )
        }

        settingsStore.saveSession(session.token, session.expiresAtMillis)
        _creditBalanceFlow.value = session.credits
        return session.token
    }

    private fun resolveProxyBaseUrl(settings: AppSettings): String {
        if (allowDebugAuthBypass && settings.proxyBaseUrlOverride.isNotBlank()) {
            return settings.proxyBaseUrlOverride.trim()
        }
        return defaultProxyBaseUrl
    }

    private fun isLocalOrDebugProxy(url: String): Boolean {
        val lower = url.lowercase()
        return lower.startsWith("http://10.0.2.2") ||
            lower.startsWith("http://127.0.0.1") ||
            lower.startsWith("http://localhost") ||
            lower.startsWith("http://192.168.") ||
            lower.startsWith("http://10.")
    }

    companion object {
        private const val SESSION_REFRESH_BUFFER_MS = 60_000L
    }
}
