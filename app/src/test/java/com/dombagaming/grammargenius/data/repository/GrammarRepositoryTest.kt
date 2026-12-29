package com.dombagaming.grammargenius.data.repository

import com.dombagaming.grammargenius.data.local.SentenceDao
import com.dombagaming.grammargenius.data.local.SentenceEntity
import com.dombagaming.grammargenius.data.local.SettingsStore
import com.dombagaming.grammargenius.data.local.StoredSession
import com.dombagaming.grammargenius.data.model.AiAccessMode
import com.dombagaming.grammargenius.data.model.AppSettings
import com.dombagaming.grammargenius.data.model.ThemeMode
import com.dombagaming.grammargenius.data.remote.CloudProxyClient
import com.dombagaming.grammargenius.data.remote.DictionaryApiClient
import com.dombagaming.grammargenius.data.remote.GeminiApiClient
import com.dombagaming.grammargenius.data.remote.InsufficientCreditsException
import com.dombagaming.grammargenius.data.security.IntegrityAttestation
import com.dombagaming.grammargenius.data.security.IntegrityTokenProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

class GrammarRepositoryTest {

    private lateinit var proxyServer: MockWebServer
    private lateinit var geminiServer: MockWebServer
    private lateinit var settingsStore: FakeSettingsStore
    private lateinit var repository: GrammarRepository

    @Before
    fun setUp() {
        proxyServer = MockWebServer().apply { start() }
        geminiServer = MockWebServer().apply { start() }
        settingsStore = FakeSettingsStore()
        val http = OkHttpClient()

        repository = GrammarRepository(
            settingsStore = settingsStore,
            sentenceDao = FakeSentenceDao(),
            geminiApiClient = GeminiApiClient(http, baseUrl = geminiServer.url("/").toString()),
            cloudProxyClient = CloudProxyClient(http),
            integrityTokenProvider = object : IntegrityTokenProvider {
                override suspend fun requestAttestation(deviceId: String): IntegrityAttestation =
                    IntegrityAttestation.DevBypass
            },
            dictionaryApiClient = DictionaryApiClient(http),
            defaultProxyBaseUrl = proxyServer.url("/").toString(),
            allowDebugAuthBypass = true
        )
    }

    @After
    fun tearDown() {
        proxyServer.shutdown()
        geminiServer.shutdown()
    }

    @Test
    fun `CLOUD_PROXY mode bootstraps session, retries once on 401, and updates creditBalanceFlow`() = runTest {
        // Seed an expired-on-server cached token to prove 401 triggers silent re-auth
        settingsStore.saveSession("stale-token", System.currentTimeMillis() + 3_600_000L)

        // 1st call fails 401 -> re-auth /v1/session -> 2nd call succeeds 200
        proxyServer.enqueue(MockResponse().setResponseCode(401).setBody("""{"code":"SESSION_EXPIRED"}"""))
        proxyServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "token": "fresh-token",
                  "expiresAt": ${System.currentTimeMillis() + 86_400_000L},
                  "credits": { "dailyCredits": 5, "bonusCredits": 0, "totalCredits": 5 }
                }
                """.trimIndent()
            )
        )
        proxyServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "data": { "correctedSentence": "It works.", "corrections": [] },
                  "credits": { "dailyCredits": 4, "bonusCredits": 0, "totalCredits": 4 }
                }
                """.trimIndent()
            )
        )

        val result = repository.correctGrammar("It work.")
        assertEquals("It works.", result.correctedSentence)
        assertEquals(4, repository.creditBalanceFlow.value?.totalCredits)
        assertEquals("fresh-token", settingsStore.getStoredSession()?.token)
        assertEquals(3, proxyServer.requestCount)
    }

    @Test
    fun `402 emits outOfCreditsEvents and updates balance to zero`() = runTest {
        settingsStore.saveSession("valid-token", System.currentTimeMillis() + 3_600_000L)
        proxyServer.enqueue(
            MockResponse().setResponseCode(402).setBody(
                """
                {
                  "code": "INSUFFICIENT_CREDITS",
                  "error": "Out of credits",
                  "required": 1,
                  "credits": { "dailyCredits": 0, "bonusCredits": 0, "totalCredits": 0 }
                }
                """.trimIndent()
            )
        )

        var emitted: InsufficientCreditsException? = null
        val job = launch {
            emitted = repository.outOfCreditsEvents.first()
        }

        val failure = runCatching { repository.correctGrammar("Hello") }.exceptionOrNull()
        job.join()

        assertNotNull(failure)
        assertEquals(true, failure is InsufficientCreditsException)
        assertEquals(0, repository.creditBalanceFlow.value?.totalCredits)
        assertEquals(1, emitted?.requiredCredits)
    }

    @Test
    fun `BYOK mode bypasses cloud proxy and calls GeminiApiClient directly`() = runTest {
        settingsStore.saveAiAccessMode(AiAccessMode.BYOK)
        settingsStore.saveApiKey("user-own-key")

        geminiServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"candidates":[{"content":{"parts":[{"text":"{\"correctedSentence\":\"Direct OK.\",\"corrections\":[]}"}]}}]}"""
            )
        )

        val res = repository.correctGrammar("direct ok")
        assertEquals("Direct OK.", res.correctedSentence)
        assertEquals(0, proxyServer.requestCount)
        assertEquals(1, geminiServer.requestCount)
    }

    private class FakeSettingsStore : SettingsStore {
        private val flow = MutableStateFlow(AppSettings())
        private var session: StoredSession? = null
        private var deviceId: String = "test-device-uuid-1234"

        override val settingsFlow: Flow<AppSettings> = flow
        override suspend fun currentSettings(): AppSettings = flow.value
        override suspend fun getOrCreateDeviceId(): String = deviceId
        override suspend fun getStoredSession(): StoredSession? = session
        override suspend fun saveSession(token: String, expiresAtMillis: Long) {
            session = StoredSession(token, expiresAtMillis)
        }
        override suspend fun clearSession() { session = null }
        override suspend fun saveAiAccessMode(mode: AiAccessMode) { flow.value = flow.value.copy(aiAccessMode = mode) }
        override suspend fun saveApiKey(apiKey: String) { flow.value = flow.value.copy(apiKey = apiKey) }
        override suspend fun deleteApiKey() { flow.value = flow.value.copy(apiKey = "") }
        override suspend fun saveProxyBaseUrlOverride(url: String) { flow.value = flow.value.copy(proxyBaseUrlOverride = url) }
        override suspend fun saveTranslationLanguage(language: String) { flow.value = flow.value.copy(translationLanguage = language) }
        override suspend fun saveGeminiModel(model: String) { flow.value = flow.value.copy(geminiModel = model) }
        override suspend fun saveThemeMode(mode: ThemeMode) { flow.value = flow.value.copy(themeMode = mode) }
    }

    private class FakeSentenceDao : SentenceDao {
        private val items = MutableStateFlow<List<SentenceEntity>>(emptyList())
        override fun observeAll(): Flow<List<SentenceEntity>> = items
        override suspend fun insert(sentence: SentenceEntity) { items.value = items.value + sentence }
        override suspend fun deleteById(id: String) { items.value = items.value.filterNot { it.id == id } }
    }
}
