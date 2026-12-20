package com.dombagaming.grammargenius.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.dombagaming.grammargenius.data.model.Difficulty
import com.dombagaming.grammargenius.data.model.Sentence

@Entity(tableName = "sentences")
data class SentenceEntity(
    @PrimaryKey val id: String,
    val sentence: String,
    val translation: String?,
    val difficulty: String,
    val category: String,
    val explanation: String?,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): Sentence = Sentence(
        id = id,
        sentence = sentence,
        translation = translation,
        difficulty = Difficulty.fromString(difficulty),
        category = category,
        explanation = explanation,
        isUserSaved = true
    )

    companion object {
        fun fromDomain(sentence: Sentence): SentenceEntity = SentenceEntity(
            id = sentence.id,
            sentence = sentence.sentence,
            translation = sentence.translation,
            difficulty = sentence.difficulty.label,
            category = sentence.category,
            explanation = sentence.explanation
        )
    }
}
