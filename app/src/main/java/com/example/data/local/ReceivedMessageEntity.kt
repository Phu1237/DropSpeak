package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.MessageChannel
import com.example.data.model.MessagePriority

@Entity(tableName = "received_messages")
data class ReceivedMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceApp: String,
    val title: String,
    val body: String,
    val channelKey: String = MessageChannel.SHARE.storageKey,
    val priorityKey: String = MessagePriority.NORMAL.storageKey,
    val receivedAtMillis: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val isPinned: Boolean = false
) {
    val channel: MessageChannel
        get() = MessageChannel.fromKey(channelKey)

    val priority: MessagePriority
        get() = MessagePriority.fromKey(priorityKey)
}
