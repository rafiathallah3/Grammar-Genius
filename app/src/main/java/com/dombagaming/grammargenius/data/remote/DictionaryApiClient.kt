package com.dombagaming.grammargenius.data.remote

import com.dombagaming.grammargenius.data.model.Difficulty
import com.dombagaming.grammargenius.data.model.Word
import com.dombagaming.grammargenius.data.model.WordSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder

class DictionaryApiException(message: String, cause: Throwable? = null) : Exception(message, cause)

class DictionaryApiClient(
    private val httpClient: OkHttpClient,
    private val baseUrl: String = DEFAULT_BASE_URL
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun searchWord(word: String): List<Word> = withContext(Dispatchers.IO) {
        val cleaned = word.trim().lowercase()
        if (cleaned.isEmpty()) return@withContext emptyList()

        val encoded = URLEncoder.encode(cleaned, "UTF-8").replace("+", "%20")
        val url = "${baseUrl.trimEnd('/')}/api/v2/entries/en/$encoded"
        val request = Request.Builder().url(url).get().build()

        val response = try {
            httpClient.newCall(request).execute()
        } catch (e: IOException) {
            throw DictionaryApiException("Network error while searching dictionary.", e)
        }

        response.use { res ->
            if (!res.isSuccessful) {
                if (res.code == 404) {
                    throw DictionaryApiException("Word not found in dictionary")
                }
                throw DictionaryApiException("Failed to fetch word definition (HTTP ${res.code})")
            }

            val body = res.body?.string().orEmpty()
            val entries = runCatching {
                json.decodeFromString<List<DictionaryEntryDto>>(body)
            }.getOrElse { e ->
                throw DictionaryApiException("Failed to parse dictionary response", e)
            }

            if (entries.isEmpty()) {
                throw DictionaryApiException("No results found")
            }

            val results = mutableListOf<Word>()
            var counter = 0
            entries.forEach { entry ->
                val phonetic = entry.phonetic?.takeIf { it.isNotBlank() }
                    ?: entry.phonetics.firstOrNull { !it.text.isNullOrBlank() }?.text
                val rawAudio = entry.phonetics.firstOrNull { !it.audio.isNullOrBlank() }?.audio
                val audioUrl = normalizeAudioUrl(rawAudio)

                val difficulty = when {
                    entry.word.length <= 5 -> Difficulty.BEGINNER
                    entry.word.length > 8 || entry.meanings.size > 2 -> Difficulty.ADVANCED
                    else -> Difficulty.INTERMEDIATE
                }

                entry.meanings.forEach { meaning ->
                    meaning.definitions.forEach { def ->
                        results.add(
                            Word(
                                id = "api_${entry.word}_${counter++}",
                                word = entry.word,
                                phonetic = phonetic,
                                partOfSpeech = meaning.partOfSpeech,
                                definition = def.definition,
                                example = def.example.orEmpty(),
                                difficulty = difficulty,
                                audioUrl = audioUrl,
                                source = WordSource.DICTIONARY
                            )
                        )
                    }
                }
            }
            results
        }
    }

    internal fun normalizeAudioUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return when {
            trimmed.startsWith("https://") || trimmed.startsWith("http://") -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            else -> "https://$trimmed"
        }
    }

    @Serializable
    private data class DictionaryEntryDto(
        val word: String = "",
        val phonetic: String? = null,
        val phonetics: List<PhoneticDto> = emptyList(),
        val meanings: List<MeaningDto> = emptyList()
    )

    @Serializable
    private data class PhoneticDto(
        val text: String? = null,
        val audio: String? = null
    )

    @Serializable
    private data class MeaningDto(
        val partOfSpeech: String = "",
        val definitions: List<DefinitionDto> = emptyList()
    )

    @Serializable
    private data class DefinitionDto(
        val definition: String = "",
        val example: String? = null
    )

    companion object {
        const val DEFAULT_BASE_URL = "https://api.dictionaryapi.dev"
    }
}
