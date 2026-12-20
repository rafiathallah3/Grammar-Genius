package com.dombagaming.grammargenius.data.remote

import com.dombagaming.grammargenius.data.model.Difficulty
import com.dombagaming.grammargenius.data.model.GrammarCorrection
import com.dombagaming.grammargenius.data.model.ImageAnalysisResult
import com.dombagaming.grammargenius.data.model.QuizQuestion
import com.dombagaming.grammargenius.data.model.SentenceAnalysis
import com.dombagaming.grammargenius.data.model.Word
import com.dombagaming.grammargenius.data.model.WordDetailsDto
import com.dombagaming.grammargenius.data.model.WordSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class GeminiApiException(message: String, cause: Throwable? = null) : Exception(message, cause)

class GeminiApiClient(
    private val httpClient: OkHttpClient,
    private val baseUrl: String = DEFAULT_BASE_URL
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun correctGrammar(
        apiKey: String,
        model: String,
        sentence: String
    ): GrammarCorrection {
        val prompt = """
            You are an English grammar expert. Analyze the following sentence and provide corrections.

            Sentence: "$sentence"

            Please provide a JSON response with the following structure:
            {
              "correctedSentence": "the fully corrected sentence",
              "corrections": [
                {
                  "original": "incorrect part",
                  "corrected": "corrected part",
                  "explanation": "brief explanation of the error"
                }
              ]
            }

            If the sentence is already correct, return the same sentence with an empty corrections array.
            If the sentence has asterisk (*) in the beginning and end, keep it as it is.
        """.trimIndent()

        val rawText = generateContent(
            apiKey = apiKey,
            model = model,
            parts = buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
            },
            disableSafetyBlocks = true
        )

        val jsonObjectStr = extractJsonObject(rawText)
            ?: return GrammarCorrection(correctedSentence = sentence, corrections = emptyList())

        return runCatching {
            json.decodeFromString<GrammarCorrection>(jsonObjectStr)
        }.getOrElse {
            GrammarCorrection(correctedSentence = sentence, corrections = emptyList())
        }
    }

    suspend fun analyzeSentence(
        apiKey: String,
        model: String,
        sentence: String,
        targetLanguage: String
    ): SentenceAnalysis {
        val prompt = """
            You are an English language expert. Analyze the following sentence and provide detailed information.

            Sentence: "$sentence"

            Please provide a JSON response with the following structure:
            {
              "meaning": "a clear and concise explanation of what the sentence means",
              "difficulty": "beginner" or "intermediate" or "advanced",
              "category": "the grammar category or topic (e.g., 'Present Tense', 'Conditionals', 'Relative Clauses', 'Questions', 'Passive Voice', etc.)",
              "translation": "translation to $targetLanguage if helpful, otherwise omit this field"
            }

            Determine the difficulty based on:
            - beginner: simple sentences with basic vocabulary and grammar
            - intermediate: sentences with more complex structures, idioms, or moderate vocabulary
            - advanced: sentences with sophisticated grammar, advanced vocabulary, or complex constructions

            Choose an appropriate category that best describes the grammar pattern or topic.
        """.trimIndent()

        val rawText = generateContent(
            apiKey = apiKey,
            model = model,
            parts = buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
            }
        )

        val jsonObjectStr = extractJsonObject(rawText)
            ?: throw GeminiApiException("Failed to parse sentence analysis response. Please try again.")

        val parsed = runCatching {
            json.decodeFromString<SentenceAnalysis>(jsonObjectStr)
        }.getOrElse { e ->
            throw GeminiApiException("Failed to parse sentence analysis response.", e)
        }

        val normalizedDifficulty = Difficulty.fromString(parsed.difficulty).label
        return parsed.copy(difficulty = normalizedDifficulty)
    }

    suspend fun generateWordDetails(
        apiKey: String,
        model: String,
        word: String
    ): List<Word> {
        val prompt = """
            You are an English dictionary for learners. Define the following word and provide an example sentence for each of its major meanings (e.g. as a noun, verb, etc).

            Word: "$word"

            Please provide a JSON response with the following structure:
            {
              "definitions": [
                {
                  "word": "$word",
                  "definition": "simple and understandable definition",
                  "example": "a clear example sentence using the word",
                  "partOfSpeech": "noun/verb/adjective/etc",
                  "difficulty": "beginner" or "intermediate" or "advanced"
                }
              ]
            }

            Keep the definitions simple and capable of being understood by an English learner. If the word has multiple distinct meanings or parts of speech, include them as separate items in the array.
        """.trimIndent()

        val rawText = generateContent(
            apiKey = apiKey,
            model = model,
            parts = buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
            }
        )

        val jsonObjectStr = extractJsonObject(rawText)
            ?: throw GeminiApiException("Failed to parse word details response.")

        val wrapper = runCatching {
            json.decodeFromString<WordDefinitionsWrapper>(jsonObjectStr)
        }.getOrElse { e ->
            throw GeminiApiException("Failed to parse word details response.", e)
        }

        val now = System.currentTimeMillis()
        return wrapper.definitions.mapIndexed { index, item ->
            Word(
                id = "ai_${item.word.ifBlank { word }}_${now}_$index",
                word = item.word.ifBlank { word },
                phonetic = null,
                partOfSpeech = item.partOfSpeech.ifBlank { "word" },
                definition = item.definition,
                example = item.example,
                difficulty = Difficulty.fromString(item.difficulty),
                audioUrl = null,
                source = WordSource.AI
            )
        }
    }

    suspend fun generateQuiz(
        apiKey: String,
        model: String,
        count: Int,
        difficulty: String
    ): List<QuizQuestion> {
        val prompt = """
            You are an English teacher creating a vocabulary quiz. Create a multiple-choice quiz with $count questions for a student at the "$difficulty" level.

            For each question:
            1. Select a word that is interesting and appropriate for this level.
            2. Create a question (e.g., "What is the definition of X?").
            3. Provide 4 distinct options. One must be the correct definition, others should be plausible distractors.
            4. Indicate which option is the correct answer.
            5. Provide the definition of the word.
            6. Provide an example sentence using the word.

            Please provide a JSON response with the following structure:
            {
              "questions": [
                {
                  "word": "the word being tested",
                  "question": "The question text",
                  "options": ["Option 1", "Option 2", "Option 3", "Option 4"],
                  "correctAnswer": "The text of the correct option",
                  "definition": "The definition",
                  "example": "Example sentence"
                }
              ]
            }

            Ensure the JSON is valid.
        """.trimIndent()

        val rawText = generateContent(
            apiKey = apiKey,
            model = model,
            parts = buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
            }
        )

        val jsonObjectStr = extractJsonObject(rawText)
            ?: throw GeminiApiException("Failed to parse quiz response.")

        val wrapper = runCatching {
            json.decodeFromString<QuizQuestionsWrapper>(jsonObjectStr)
        }.getOrElse { e ->
            throw GeminiApiException("Failed to parse quiz response.", e)
        }

        if (wrapper.questions.isEmpty()) {
            throw GeminiApiException("Quiz response contained no questions.")
        }
        return wrapper.questions
    }

    suspend fun analyzeImage(
        apiKey: String,
        model: String,
        base64Jpeg: String,
        targetLanguage: String
    ): ImageAnalysisResult {
        val prompt = """
            Act as an expert English teacher. Analyze the text in this image.

            Please provide a JSON response with the following structure:
            {
              "sentences": [
                {
                  "original": "The original sentence found in the text",
                  "translation": "Translation of the sentence into $targetLanguage",
                  "explanation": "A clear, simple explanation of the grammar and meaning of the sentence."
                }
              ]
            }

            If the text contains multiple sentences, break them down individually.
            If there is no text, return an empty array.
            Ensure the JSON is valid.
        """.trimIndent()

        val rawText = generateContent(
            apiKey = apiKey,
            model = model,
            parts = buildJsonArray {
                add(
                    buildJsonObject {
                        put(
                            "inlineData",
                            buildJsonObject {
                                put("mimeType", "image/jpeg")
                                put("data", base64Jpeg)
                            }
                        )
                    }
                )
                add(buildJsonObject { put("text", prompt) })
            }
        )

        val jsonObjectStr = extractJsonObject(rawText) ?: return ImageAnalysisResult()
        return runCatching {
            json.decodeFromString<ImageAnalysisResult>(jsonObjectStr)
        }.getOrDefault(ImageAnalysisResult())
    }

    private suspend fun generateContent(
        apiKey: String,
        model: String,
        parts: JsonArray,
        disableSafetyBlocks: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw GeminiApiException("Gemini API key is not configured. Please set your API key in Settings.")
        }

        val payload = buildJsonObject {
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("parts", parts)
                        }
                    )
                }
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("responseMimeType", "application/json")
                }
            )
            if (disableSafetyBlocks) {
                put(
                    "safetySettings",
                    buildJsonArray {
                        listOf(
                            "HARM_CATEGORY_SEXUALLY_EXPLICIT",
                            "HARM_CATEGORY_HATE_SPEECH",
                            "HARM_CATEGORY_HARASSMENT",
                            "HARM_CATEGORY_DANGEROUS_CONTENT"
                        ).forEach { category ->
                            add(
                                buildJsonObject {
                                    put("category", category)
                                    put("threshold", "BLOCK_NONE")
                                }
                            )
                        }
                    }
                )
            }
        }

        val cleanBase = baseUrl.trimEnd('/')
        val url = "$cleanBase/v1beta/models/$model:generateContent"
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey.trim())
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val response = try {
            httpClient.newCall(request).execute()
        } catch (e: IOException) {
            throw GeminiApiException("Network error while contacting Gemini: ${e.message}", e)
        }

        response.use { res ->
            val bodyString = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val apiError = runCatching {
                    json.decodeFromString<GeminiErrorEnvelope>(bodyString).error?.message
                }.getOrNull()
                val detail = apiError ?: "HTTP ${res.code}"
                throw GeminiApiException("Gemini API error: $detail")
            }

            val parsed = runCatching {
                json.decodeFromString<GeminiResponse>(bodyString)
            }.getOrElse { e ->
                throw GeminiApiException("Unexpected response format from Gemini.", e)
            }

            val text = parsed.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.mapNotNull { it.text }
                ?.joinToString("\n")
                ?.trim()

            if (text.isNullOrBlank()) {
                throw GeminiApiException("Gemini returned an empty response. Please try again.")
            }
            text
        }
    }

    internal fun extractJsonObject(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start == -1 || end == -1 || end <= start) return null
        return text.substring(start, end + 1)
    }

    @Serializable
    private data class WordDefinitionsWrapper(
        val definitions: List<WordDetailsDto> = emptyList()
    )

    @Serializable
    private data class QuizQuestionsWrapper(
        val questions: List<QuizQuestion> = emptyList()
    )

    @Serializable
    private data class GeminiResponse(
        val candidates: List<Candidate> = emptyList()
    )

    @Serializable
    private data class Candidate(
        val content: Content? = null
    )

    @Serializable
    private data class Content(
        val parts: List<Part> = emptyList()
    )

    @Serializable
    private data class Part(
        val text: String? = null
    )

    @Serializable
    private data class GeminiErrorEnvelope(
        val error: GeminiErrorBody? = null
    )

    @Serializable
    private data class GeminiErrorBody(
        val message: String? = null
    )

    companion object {
        const val DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
