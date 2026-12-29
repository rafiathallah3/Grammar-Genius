package com.dombagaming.grammargenius.data.model

import kotlinx.serialization.Serializable

enum class Difficulty(val label: String) {
    BEGINNER("beginner"),
    INTERMEDIATE("intermediate"),
    ADVANCED("advanced");

    companion object {
        fun fromString(value: String?): Difficulty = when (value?.trim()?.lowercase()) {
            "beginner" -> BEGINNER
            "advanced" -> ADVANCED
            else -> INTERMEDIATE
        }
    }
}

enum class WordSource {
    SAMPLE,
    DICTIONARY,
    AI
}

data class Word(
    val id: String,
    val word: String,
    val phonetic: String? = null,
    val partOfSpeech: String,
    val definition: String,
    val example: String = "",
    val difficulty: Difficulty = Difficulty.INTERMEDIATE,
    val audioUrl: String? = null,
    val source: WordSource = WordSource.SAMPLE
)

data class Sentence(
    val id: String,
    val sentence: String,
    val translation: String? = null,
    val difficulty: Difficulty = Difficulty.INTERMEDIATE,
    val category: String = "General",
    val explanation: String? = null,
    val isUserSaved: Boolean = false
)

@Serializable
data class CorrectionItem(
    val original: String = "",
    val corrected: String = "",
    val explanation: String = ""
)

@Serializable
data class GrammarCorrection(
    val correctedSentence: String = "",
    val corrections: List<CorrectionItem> = emptyList()
)

@Serializable
data class SentenceAnalysis(
    val meaning: String = "",
    val difficulty: String = "intermediate",
    val category: String = "General",
    val translation: String? = null
) {
    val parsedDifficulty: Difficulty get() = Difficulty.fromString(difficulty)
}

@Serializable
data class WordDetailsDto(
    val word: String = "",
    val definition: String = "",
    val example: String = "",
    val partOfSpeech: String = "",
    val difficulty: String = "intermediate"
)

@Serializable
data class QuizQuestion(
    val word: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctAnswer: String = "",
    val definition: String = "",
    val example: String = ""
)

@Serializable
data class SentenceBreakdown(
    val original: String = "",
    val translation: String = "",
    val explanation: String = ""
)

@Serializable
data class ImageAnalysisResult(
    val sentences: List<SentenceBreakdown> = emptyList()
)

enum class QuizDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard"),
    EXPERT("Expert"),
    NATIVE("Native")
}

enum class AiAccessMode(val label: String) {
    CLOUD_PROXY("Free Cloud (Ad-Supported)"),
    BYOK("Own Gemini API Key");

    companion object {
        fun fromName(name: String?): AiAccessMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: CLOUD_PROXY
    }
}

@Serializable
data class CreditBalance(
    val dailyCredits: Int = 5,
    val bonusCredits: Int = 0,
    val totalCredits: Int = 5,
    val dailyLimit: Int = 5,
    val adsWatchedToday: Int = 0,
    val maxAdsPerDay: Int = 10,
    val rewardPerAd: Int = 10,
    val nextResetUtc: String = ""
) {
    val canWatchMoreAdsToday: Boolean get() = adsWatchedToday < maxAdsPerDay
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
    }
}

data class AppSettings(
    val aiAccessMode: AiAccessMode = AiAccessMode.CLOUD_PROXY,
    val apiKey: String = "",
    val proxyBaseUrlOverride: String = "",
    val translationLanguage: String = "Indonesian",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
) {
    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-3-flash-preview"
        val AVAILABLE_MODELS = listOf(
            "gemini-3-flash-preview",
            "gemini-2.5-flash",
            "gemini-2.0-flash"
        )
        val SUPPORTED_LANGUAGES = listOf(
            "Indonesian",
            "English",
            "Japanese",
            "Korean",
            "Mandarin",
            "Burmese",
            "Tetum"
        )
    }
}
