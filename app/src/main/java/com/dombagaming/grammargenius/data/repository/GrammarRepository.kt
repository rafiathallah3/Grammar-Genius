package com.dombagaming.grammargenius.data.repository

import com.dombagaming.grammargenius.data.local.SentenceDao
import com.dombagaming.grammargenius.data.local.SentenceEntity
import com.dombagaming.grammargenius.data.local.SettingsDataStore
import com.dombagaming.grammargenius.data.model.AppSettings
import com.dombagaming.grammargenius.data.model.GrammarCorrection
import com.dombagaming.grammargenius.data.model.ImageAnalysisResult
import com.dombagaming.grammargenius.data.model.QuizQuestion
import com.dombagaming.grammargenius.data.model.Sentence
import com.dombagaming.grammargenius.data.model.SentenceAnalysis
import com.dombagaming.grammargenius.data.model.ThemeMode
import com.dombagaming.grammargenius.data.model.Word
import com.dombagaming.grammargenius.data.remote.DictionaryApiClient
import com.dombagaming.grammargenius.data.remote.GeminiApiClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GrammarRepository(
    private val settingsDataStore: SettingsDataStore,
    private val sentenceDao: SentenceDao,
    private val geminiApiClient: GeminiApiClient,
    private val dictionaryApiClient: DictionaryApiClient
) {
    val settingsFlow: Flow<AppSettings> = settingsDataStore.settingsFlow

    val savedSentencesFlow: Flow<List<Sentence>> =
        sentenceDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    suspend fun saveSentence(sentence: Sentence) {
        sentenceDao.insert(SentenceEntity.fromDomain(sentence))
    }

    suspend fun deleteSentence(id: String) {
        sentenceDao.deleteById(id)
    }

    suspend fun saveApiKey(apiKey: String) = settingsDataStore.saveApiKey(apiKey)

    suspend fun deleteApiKey() = settingsDataStore.deleteApiKey()

    suspend fun saveTranslationLanguage(language: String) =
        settingsDataStore.saveTranslationLanguage(language)

    suspend fun saveGeminiModel(model: String) = settingsDataStore.saveGeminiModel(model)

    suspend fun saveThemeMode(mode: ThemeMode) = settingsDataStore.saveThemeMode(mode)

    suspend fun correctGrammar(sentence: String): GrammarCorrection {
        val settings = settingsDataStore.currentSettings()
        return geminiApiClient.correctGrammar(
            apiKey = settings.apiKey,
            model = settings.geminiModel,
            sentence = sentence
        )
    }

    suspend fun analyzeSentence(sentence: String): SentenceAnalysis {
        val settings = settingsDataStore.currentSettings()
        return geminiApiClient.analyzeSentence(
            apiKey = settings.apiKey,
            model = settings.geminiModel,
            sentence = sentence,
            targetLanguage = settings.translationLanguage
        )
    }

    suspend fun searchDictionary(word: String): List<Word> =
        dictionaryApiClient.searchWord(word)

    suspend fun generateWordDetails(word: String): List<Word> {
        val settings = settingsDataStore.currentSettings()
        return geminiApiClient.generateWordDetails(
            apiKey = settings.apiKey,
            model = settings.geminiModel,
            word = word
        )
    }

    suspend fun generateQuiz(count: Int, difficulty: String): List<QuizQuestion> {
        val settings = settingsDataStore.currentSettings()
        return geminiApiClient.generateQuiz(
            apiKey = settings.apiKey,
            model = settings.geminiModel,
            count = count,
            difficulty = difficulty
        )
    }

    suspend fun analyzeImage(base64Jpeg: String): ImageAnalysisResult {
        val settings = settingsDataStore.currentSettings()
        return geminiApiClient.analyzeImage(
            apiKey = settings.apiKey,
            model = settings.geminiModel,
            base64Jpeg = base64Jpeg,
            targetLanguage = settings.translationLanguage
        )
    }
}
