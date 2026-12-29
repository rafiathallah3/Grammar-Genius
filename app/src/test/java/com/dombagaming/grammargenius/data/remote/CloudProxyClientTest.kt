package com.dombagaming.grammargenius.data.remote

import com.dombagaming.grammargenius.data.model.Difficulty
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CloudProxyClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: CloudProxyClient
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        baseUrl = server.url("/").toString()
        client = CloudProxyClient(OkHttpClient())
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `createSession exchanges deviceId for session JWT and initial credit balance`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "token": "jwt-abc-123",
                      "expiresAt": 1999999999000,
                      "mode": "dev_bypass",
                      "credits": {
                        "dailyCredits": 5,
                        "bonusCredits": 0,
                        "totalCredits": 5,
                        "dailyLimit": 5,
                        "adsWatchedToday": 0,
                        "maxAdsPerDay": 10,
                        "rewardPerAd": 10,
                        "nextResetUtc": "2026-12-30T00:00:00.000Z"
                      }
                    }
                    """.trimIndent()
                )
        )

        val session = client.createSession(
            baseUrl = baseUrl,
            deviceId = "device-test-001",
            integrityToken = null,
            nonce = null,
            devBypass = true
        )

        val req = server.takeRequest()
        assertEquals("/v1/session", req.path)
        assertTrue(req.body.readUtf8().contains("\"devBypass\":true"))
        assertEquals("jwt-abc-123", session.token)
        assertEquals(5, session.credits.totalCredits)
    }

    @Test
    fun `correctGrammar sends Bearer token and parses data + remaining credits`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "data": {
                        "correctedSentence": "He doesn't like coffee.",
                        "corrections": [
                          { "original": "don't", "corrected": "doesn't", "explanation": "Third-person singular." }
                        ]
                      },
                      "credits": {
                        "dailyCredits": 4,
                        "bonusCredits": 0,
                        "totalCredits": 4,
                        "dailyLimit": 5,
                        "adsWatchedToday": 0,
                        "maxAdsPerDay": 10,
                        "rewardPerAd": 10
                      }
                    }
                    """.trimIndent()
                )
        )

        val result = client.correctGrammar(baseUrl, "jwt-token", "He don't like coffee.")
        val req = server.takeRequest()
        assertEquals("Bearer jwt-token", req.getHeader("Authorization"))
        assertEquals("/v1/ai/grammar", req.path)
        assertEquals("He doesn't like coffee.", result.data.correctedSentence)
        assertEquals(4, result.credits.totalCredits)
    }

    @Test
    fun `analyzeSentence and analyzeImage parse typed proxy responses`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "data": {
                    "meaning": "Simple statement.",
                    "difficulty": "unknown-tier",
                    "category": "Present Simple",
                    "translation": "Pernyataan sederhana."
                  },
                  "credits": { "dailyCredits": 3, "bonusCredits": 0, "totalCredits": 3 }
                }
                """.trimIndent()
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "data": {
                    "sentences": [
                      { "original": "Hello.", "translation": "Halo.", "explanation": "Greeting." }
                    ]
                  },
                  "credits": { "dailyCredits": 1, "bonusCredits": 0, "totalCredits": 1 }
                }
                """.trimIndent()
            )
        )

        val sentenceRes = client.analyzeSentence(baseUrl, "jwt", "Hello.", "Indonesian")
        assertEquals(Difficulty.INTERMEDIATE, sentenceRes.data.parsedDifficulty)
        assertEquals(3, sentenceRes.credits.totalCredits)

        val imgRes = client.analyzeImage(baseUrl, "jwt", "AAAA", "Indonesian")
        assertEquals(1, imgRes.data.sentences.size)
        assertEquals(1, imgRes.credits.totalCredits)
    }

    @Test
    fun `HTTP 402 throws InsufficientCreditsException with server balance and required cost`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(402).setBody(
                """
                {
                  "code": "INSUFFICIENT_CREDITS",
                  "error": "Not enough credits. This action requires 2 credits.",
                  "required": 2,
                  "credits": {
                    "dailyCredits": 1,
                    "bonusCredits": 0,
                    "totalCredits": 1,
                    "dailyLimit": 5,
                    "adsWatchedToday": 0,
                    "maxAdsPerDay": 10,
                    "rewardPerAd": 10
                  }
                }
                """.trimIndent()
            )
        )

        var caught: InsufficientCreditsException? = null
        try {
            client.analyzeImage(baseUrl, "jwt", "AAAA", "Indonesian")
        } catch (e: InsufficientCreditsException) {
            caught = e
        }

        assertEquals(2, caught?.requiredCredits)
        assertEquals(1, caught?.balance?.totalCredits)
    }

    @Test(expected = ProxyAuthExpiredException::class)
    fun `HTTP 401 throws ProxyAuthExpiredException`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(401).setBody("""{"code":"SESSION_EXPIRED","error":"Expired"}""")
        )
        client.fetchCredits(baseUrl, "stale-jwt")
    }
}
