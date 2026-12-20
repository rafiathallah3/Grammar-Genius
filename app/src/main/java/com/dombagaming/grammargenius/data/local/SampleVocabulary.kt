package com.dombagaming.grammargenius.data.local

import com.dombagaming.grammargenius.data.model.Difficulty
import com.dombagaming.grammargenius.data.model.Word
import com.dombagaming.grammargenius.data.model.WordSource

object SampleVocabulary {
    val sampleWords: List<Word> = listOf(
        Word(
            id = "1",
            word = "beautiful",
            phonetic = "/ˈbjuːtɪfəl/",
            partOfSpeech = "adjective",
            definition = "pleasing to the senses or mind aesthetically",
            example = "She has a beautiful smile.",
            difficulty = Difficulty.BEGINNER,
            source = WordSource.SAMPLE
        ),
        Word(
            id = "2",
            word = "accomplish",
            phonetic = "/əˈkʌmplɪʃ/",
            partOfSpeech = "verb",
            definition = "to achieve or complete successfully",
            example = "We need to accomplish our goals by the end of the month.",
            difficulty = Difficulty.INTERMEDIATE,
            source = WordSource.SAMPLE
        ),
        Word(
            id = "3",
            word = "serendipity",
            phonetic = "/ˌserənˈdɪpɪti/",
            partOfSpeech = "noun",
            definition = "the occurrence and development of events by chance in a happy or beneficial way",
            example = "Finding that book was pure serendipity.",
            difficulty = Difficulty.ADVANCED,
            source = WordSource.SAMPLE
        ),
        Word(
            id = "4",
            word = "diligent",
            phonetic = "/ˈdɪlɪdʒənt/",
            partOfSpeech = "adjective",
            definition = "having or showing care and conscientiousness in one's work or duties",
            example = "She is a diligent student who always completes her homework.",
            difficulty = Difficulty.INTERMEDIATE,
            source = WordSource.SAMPLE
        ),
        Word(
            id = "5",
            word = "ubiquitous",
            phonetic = "/juːˈbɪkwɪtəs/",
            partOfSpeech = "adjective",
            definition = "present, appearing, or found everywhere",
            example = "Smartphones have become ubiquitous in modern society.",
            difficulty = Difficulty.ADVANCED,
            source = WordSource.SAMPLE
        ),
        Word(
            id = "6",
            word = "grateful",
            phonetic = "/ˈɡreɪtfəl/",
            partOfSpeech = "adjective",
            definition = "feeling or showing an appreciation for something done or received",
            example = "I am grateful for your help.",
            difficulty = Difficulty.BEGINNER,
            source = WordSource.SAMPLE
        ),
        Word(
            id = "7",
            word = "perseverance",
            phonetic = "/ˌpɜːsɪˈvɪərəns/",
            partOfSpeech = "noun",
            definition = "persistence in doing something despite difficulty or delay in achieving success",
            example = "His perseverance paid off when he finally passed the exam.",
            difficulty = Difficulty.INTERMEDIATE,
            source = WordSource.SAMPLE
        ),
        Word(
            id = "8",
            word = "eloquent",
            phonetic = "/ˈeləkwənt/",
            partOfSpeech = "adjective",
            definition = "fluent or persuasive in speaking or writing",
            example = "She gave an eloquent speech at the conference.",
            difficulty = Difficulty.ADVANCED,
            source = WordSource.SAMPLE
        )
    )
}
