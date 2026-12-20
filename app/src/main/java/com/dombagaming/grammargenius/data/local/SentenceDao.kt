package com.dombagaming.grammargenius.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SentenceDao {
    @Query("SELECT * FROM sentences ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SentenceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(sentence: SentenceEntity)

    @Query("DELETE FROM sentences WHERE id = :id")
    suspend fun deleteById(id: String)
}
