package com.example.data.repository

import com.example.data.local.ReceivedMessageDao
import com.example.data.local.ReceivedMessageEntity
import kotlinx.coroutines.flow.Flow

class MessageRepository(
    private val dao: ReceivedMessageDao
) {
    val allMessages: Flow<List<ReceivedMessageEntity>> = dao.observeAll()

    suspend fun insertMessage(message: ReceivedMessageEntity): Long = dao.insert(message)

    suspend fun getMessageById(id: Long): ReceivedMessageEntity? = dao.getById(id)

    suspend fun togglePin(id: Long) = dao.togglePin(id)

    suspend fun deleteMessage(id: Long) = dao.deleteById(id)

    suspend fun clearUnpinnedHistory() = dao.clearUnpinned()
}
