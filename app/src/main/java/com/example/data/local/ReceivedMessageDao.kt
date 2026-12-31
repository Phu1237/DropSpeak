package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReceivedMessageDao {

    @Query("SELECT * FROM received_messages ORDER BY isPinned DESC, receivedAtMillis DESC")
    fun observeAll(): Flow<List<ReceivedMessageEntity>>

    @Query("SELECT * FROM received_messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ReceivedMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ReceivedMessageEntity): Long

    @Query("UPDATE received_messages SET isPinned = NOT isPinned WHERE id = :id")
    suspend fun togglePin(id: Long)

    @Query("DELETE FROM received_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM received_messages WHERE isPinned = 0")
    suspend fun clearUnpinned()
}
