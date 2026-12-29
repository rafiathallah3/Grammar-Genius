package com.dombagaming.grammargenius.data.remote

import com.dombagaming.grammargenius.data.model.CreditBalance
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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

open class CloudProxyException(
    message: String,
    val code: String? = null,
    val httpStatus: Int = 0,
    val latestCredits: CreditBalance? = null,
    cause: Throwable? = null
) : Exception(message, cause)

class InsufficientCreditsException(
    val requiredCredits: Int,
    val balance: CreditBalance,
    message: String = "Not enough credits. Watch a short ad for +${balance.rewardPerAd} credits or use your own Gemini key."
) : CloudProxyException(
    message = message,
    code = "INSUFFICIENT_CREDITS",
    httpStatus = 402,
    latestCredits = balance
)

class ProxyAuthExpiredException(message: String = "Session expired") :
    CloudProxyException(message = message, code = "SESSION_EXPIRED", httpStatus = 401)

data class ProxySession(
    val token: String,
    val expiresAtMillis: Long,
    val credits: CreditBalance
)

data class ProxyAiResult<T>(
    val data: T,
    val credits: CreditBalance
)

class CloudProxyClient(
    private val httpClient: OkHttpClient
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun createSession(
        baseUrl: String,
        deviceId: String,
        integrityToken: String?,
        nonce: String?,
        devBypass: Boolean
    ): ProxySession = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("deviceId", deviceId)
            if (!integrityToken.isNullOrBlank()) put("integrityToken", integrityToken)
            if (!nonce.isNullOrBlank()) put("nonce", nonce)
            if (devBypass) put("devBypass", true)
        }
        val body = executeRequest(
            Request.Builder()
                .url("${cleanBase(baseUrl)}/v1/session")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()
        )
        val parsed = decodeOrThrow<SessionResponseDto>(body, "session")
        ProxySession(
            token = parsed.token,
            expiresAtMillis = parsed.expiresAt,
            credits = parsed.credits
        )
    }

    suspend fun fetchCredits(
        baseUrl: String,
        sessionToken: String
    ): CreditBalance = withContext(Dispatchers.IO) {
        val body = executeRequest(
            Request.Builder()
                .url("${cleanBase(baseUrl)}/v1/credits")
                .addHeader("Authorization", "Bearer $sessionToken")
                .get()
                .build()
        )
        decodeOrThrow<CreditsEnvelopeDto>(body, "credits").credits
    }

    suspend fun claimDevReward(
        baseUrl: String,
        sessionToken: String,
        transactionId: String? = null
    ): CreditBalance = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            if (!transactionId.isNullOrBlank()) put("transactionId", transactionId)
        }
        val body = executeRequest(
            Request.Builder()
                .url("${cleanBase(baseUrl)}/v1/ads/dev-claim")
                .addHeader("Authorization", "Bearer $sessionToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()
        )
        decodeOrThrow<CreditsEnvelopeDto>(body, "dev reward").credits
    }

    suspend fun correctGrammar(
        baseUrl: String,
        sessionToken: String,
        sentence: String
    ): ProxyAiResult<GrammarCorrection> = withContext(Dispatchers.IO) {
        val payload = buildJsonObject { put("sentence", sentence) }
        val body = postAi(baseUrl, sessionToken, "/v1/ai/grammar", payload.toString())
        val parsed = decodeOrThrow<AiEnvelopeDto<GrammarCorrection>>(body, "grammar correction")
        ProxyAiResult(parsed.data, parsed.credits)
    }

    suspend fun analyzeSentence(
        baseUrl: String,
        sessionToken: String,
        sentence: String,
        targetLanguage: String
    ): ProxyAiResult<SentenceAnalysis> = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("sentence", sentence)
            put("targetLanguage", targetLanguage)
        }
        val body = postAi(baseUrl, sessionToken, "/v1/ai/sentence", payload.toString())
        val parsed = decodeOrThrow<AiEnvelopeDto<SentenceAnalysis>>(body, "sentence analysis")
        val normalized = parsed.data.copy(difficulty = Difficulty.fromString(parsed.data.difficulty).label)
        ProxyAiResult(normalized, parsed.credits)
    }

    suspend fun generateWordDetails(
        baseUrl: String,
        sessionToken: String,
        word: String
    ): ProxyAiResult<List<Word>> = withContext(Dispatchers.IO) {
        val payload = buildJsonObject { put("word", word) }
        val body = postAi(baseUrl, sessionToken, "/v1/ai/word", payload.toString())
        val parsed = decodeOrThrow<AiEnvelopeDto<WordDefinitionsPayload>>(body, "word details")
        val now = System.currentTimeMillis()
        val words = parsed.data.definitions.mapIndexed { index, item ->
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
        ProxyAiResult(words, parsed.credits)
    }

    suspend fun generateQuiz(
        baseUrl: String,
        sessionToken: String,
        count: Int,
        difficulty: String
    ): ProxyAiResult<List<QuizQuestion>> = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("count", count)
            put("difficulty", difficulty)
        }
        val body = postAi(baseUrl, sessionToken, "/v1/ai/quiz", payload.toString())
        val parsed = decodeOrThrow<AiEnvelopeDto<QuizQuestionsPayload>>(body, "quiz")
        ProxyAiResult(parsed.data.questions, parsed.credits)
    }

    suspend fun analyzeImage(
        baseUrl: String,
        sessionToken: String,
        base64Jpeg: String,
        targetLanguage: String
    ): ProxyAiResult<ImageAnalysisResult> = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("base64Jpeg", base64Jpeg)
            put("targetLanguage", targetLanguage)
        }
        val body = postAi(baseUrl, sessionToken, "/v1/ai/image", payload.toString())
        val parsed = decodeOrThrow<AiEnvelopeDto<ImageAnalysisResult>>(body, "image analysis")
        ProxyAiResult(parsed.data, parsed.credits)
    }

    private fun postAi(baseUrl: String, sessionToken: String, path: String, jsonBody: String): String {
        val request = Request.Builder()
            .url("${cleanBase(baseUrl)}$path")
            .addHeader("Authorization", "Bearer $sessionToken")
            .addHeader("Content-Type", "application/json")
            .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return executeRequest(request)
    }

    private fun executeRequest(request: Request): String {
        val response = try {
            httpClient.newCall(request).execute()
        } catch (e: IOException) {
            throw CloudProxyException(
                message = "Could not reach Grammar Genius Cloud Proxy. Check your internet connection or switch to your own API key in Settings.",
                code = "NETWORK_ERROR",
                cause = e
            )
        }

        response.use { res ->
            val bodyString = res.body?.string().orEmpty()
            if (res.isSuccessful) {
                return bodyString
            }

            val errDto = runCatching {
                json.decodeFromString<ProxyErrorDto>(bodyString)
            }.getOrNull()

            if (res.code == 401) {
                throw ProxyAuthExpiredException(errDto?.error ?: "Cloud session expired.")
            }

            if (res.code == 402) {
                val balance = errDto?.credits ?: CreditBalance(dailyCredits = 0, bonusCredits = 0, totalCredits = 0)
                throw InsufficientCreditsException(
                    requiredCredits = errDto?.required ?: 1,
                    balance = balance,
                    message = errDto?.error ?: "Out of credits. Watch a short ad to earn more."
                )
            }

            throw CloudProxyException(
                message = errDto?.error ?: "Cloud proxy error (HTTP ${res.code}).",
                code = errDto?.code,
                httpStatus = res.code,
                latestCredits = errDto?.credits
            )
        }
    }

    private inline fun <reified T> decodeOrThrow(raw: String, label: String): T {
        return runCatching {
            json.decodeFromString<T>(raw)
        }.getOrElse { e ->
            throw CloudProxyException("Unexpected $label response from cloud proxy.", cause = e)
        }
    }

    private fun cleanBase(url: String): String = url.trim().trimEnd('/')

    @Serializable
    private data class SessionResponseDto(
        val token: String,
        val expiresAt: Long,
        val credits: CreditBalance
    )

    @Serializable
    private data class CreditsEnvelopeDto(
        val credits: CreditBalance
    )

    @Serializable
    private data class AiEnvelopeDto<T>(
        val data: T,
        val credits: CreditBalance
    )

    @Serializable
    private data class WordDefinitionsPayload(
        val definitions: List<WordDetailsDto> = emptyList()
    )

    @Serializable
    private data class QuizQuestionsPayload(
        val questions: List<QuizQuestion> = emptyList()
    )

    @Serializable
    private data class ProxyErrorDto(
        val code: String? = null,
        val error: String? = null,
        val required: Int? = null,
        val refunded: Boolean? = null,
        val credits: CreditBalance? = null
    )

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
