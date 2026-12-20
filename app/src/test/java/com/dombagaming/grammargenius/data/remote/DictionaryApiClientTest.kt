package com.dombagaming.grammargenius.data.remote

import com.dombagaming.grammargenius.data.model.Difficulty
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class DictionaryApiClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: DictionaryApiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = DictionaryApiClient(
            httpClient = OkHttpClient(),
            baseUrl = server.url("/").toString()
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `searchWord parses definitions and normalizes protocol-relative audio url`() = runTest {
        val payload = """
            [
              {
                "word": "apple",
                "phonetic": "/ˈæp.əl/",
                "phonetics": [
                  { "text": "/ˈæp.əl/", "audio": "//ssl.gstatic.com/dictionary/static/sounds/apple.mp3" }
                ],
                "meanings": [
                  {
                    "partOfSpeech": "noun",
                    "definitions": [
                      { "definition": "A round fruit.", "example": "She ate an apple." }
                    ]
                  }
                ]
              }
            ]
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(payload))

        val words = client.searchWord("Apple")
        assertEquals(1, words.size)
        assertEquals("apple", words[0].word)
        assertEquals("https://ssl.gstatic.com/dictionary/static/sounds/apple.mp3", words[0].audioUrl)
        assertEquals(Difficulty.BEGINNER, words[0].difficulty)
    }

    @Test
    fun `normalizeAudioUrl keeps full https urls intact`() {
        assertEquals(
            "https://api.dictionaryapi.dev/media/pronunciations/en/hello.mp3",
            client.normalizeAudioUrl("https://api.dictionaryapi.dev/media/pronunciations/en/hello.mp3")
        )
    }

    @Test(expected = DictionaryApiException::class)
    fun `searchWord throws on 404`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("{}"))
        client.searchWord("notarealwordxyz")
    }
}
