package com.dombagaming.grammargenius.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SentenceEntity::class],
    version = 1,
    exportSchema = false
)
abstract class GrammarDatabase : RoomDatabase() {
    abstract fun sentenceDao(): SentenceDao

    companion object {
        fun create(context: Context): GrammarDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                GrammarDatabase::class.java,
                "grammar_genius.db"
            ).build()
    }
}
