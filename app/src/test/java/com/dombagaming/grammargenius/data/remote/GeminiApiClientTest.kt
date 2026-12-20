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

class GeminiApiClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: GeminiApiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = GeminiApiClient(
            httpClient = OkHttpClient(),
            baseUrl = server.url("/").toString()
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `correctGrammar sends api key header and parses fenced JSON`() = runTest {
        val modelOutput = """
            ```json
            {
              "correctedSentence": "She didn't go to school yesterday.",
              "corrections": [
                {
                  "original": "dont goes",
                  "corrected": "didn't go",
                  "explanation": "Use past tense negative 'didn't' + base verb 'go'."
                }
              ]
            }
            ```
        """.trimIndent()

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(wrapGeminiText(modelOutput))
        )

        val result = client.correctGrammar(
            apiKey = "test-key-123",
            model = "gemini-3-flash-preview",
            sentence = "She dont goes to school yesterday"
        )

        val recorded = server.takeRequest()
        assertEquals("test-key-123", recorded.getHeader("x-goog-api-key"))
        assertTrue(recorded.path!!.contains("/v1beta/models/gemini-3-flash-preview:generateContent"))
        assertTrue(recorded.body.readUtf8().contains("BLOCK_NONE"))

        assertEquals("She didn't go to school yesterday.", result.correctedSentence)
        assertEquals(1, result.corrections.size)
        assertEquals("dont goes", result.corrections[0].original)
    }

    @Test
    fun `analyzeSentence normalizes unknown difficulty to intermediate`() = runTest {
        val modelOutput = """
            {
              "meaning": "Expresses a past regret.",
              "difficulty": "super-hard",
              "category": "Conditionals",
              "translation": "Andai saya tahu sebelumnya."
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(wrapGeminiText(modelOutput)))

        val analysis = client.analyzeSentence(
            apiKey = "key",
            model = "gemini-3-flash-preview",
            sentence = "Had I known earlier, I would have stayed.",
            targetLanguage = "Indonesian"
        )

        assertEquals("intermediate", analysis.difficulty)
        assertEquals(Difficulty.INTERMEDIATE, analysis.parsedDifficulty)
        assertEquals("Conditionals", analysis.category)
        assertEquals("Andai saya tahu sebelumnya.", analysis.translation)
    }

    @Test
    fun `analyzeImage sends inlineData and parses sentences`() = runTest {
        val modelOutput = """
            {
              "sentences": [
                {
                  "original": "Practice makes perfect.",
                  "translation": "Latihan membuat sempurna.",
                  "explanation": "Simple present proverb."
                }
              ]
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(wrapGeminiText(modelOutput)))

        val result = client.analyzeImage(
            apiKey = "key",
            model = "gemini-3-flash-preview",
            base64Jpeg = "AAAA",
            targetLanguage = "Indonesian"
        )

        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("\"inlineData\""))
        assertTrue(body.contains("Indonesian"))
        assertEquals(1, result.sentences.size)
        assertEquals("Practice makes perfect.", result.sentences[0].original)
    }

    @Test(expected = GeminiApiException::class)
    fun `blank api key throws GeminiApiException`() = runTest {
        client.correctGrammar(apiKey = "  ", model = "gemini-3-flash-preview", sentence = "Hello")
    }

    private fun wrapGeminiText(innerText: String): String {
        val escaped = innerText
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
        return """{"candidates":[{"content":{"parts":[{"text":"$escaped"}]}}]}"""
    }
}
