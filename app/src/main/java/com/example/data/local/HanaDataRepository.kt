package com.example.data.local

import kotlinx.coroutines.flow.Flow

class HanaDataRepository(private val dao: HanaDao) {

    val messages: Flow<List<ChatMessageEntity>> = dao.observeMessages()
    val memories: Flow<List<MemoryItemEntity>> = dao.observeMemories()
    val reminders: Flow<List<ReminderEntity>> = dao.observeReminders()

    suspend fun getRecentMessages(limit: Int = 16): List<ChatMessageEntity> {
        return dao.getRecentMessages(limit).reversed()
    }

    suspend fun addMessage(message: ChatMessageEntity): Long = dao.insertMessage(message)

    suspend fun deleteMessage(id: Long) = dao.deleteMessageById(id)

    suspend fun clearHistory() = dao.clearAllMessages()

    suspend fun getApprovedMemories(): List<MemoryItemEntity> = dao.getApprovedMemories()

    suspend fun addMemory(memory: MemoryItemEntity): Long = dao.insertMemory(memory)

    suspend fun updateMemory(memory: MemoryItemEntity) = dao.updateMemory(memory)

    suspend fun deleteMemory(id: Long) = dao.deleteMemoryById(id)

    suspend fun clearMemories() = dao.clearAllMemories()

    suspend fun addReminder(reminder: ReminderEntity): Long = dao.insertReminder(reminder)

    suspend fun updateReminder(reminder: ReminderEntity) = dao.updateReminder(reminder)

    suspend fun deleteReminder(id: Long) = dao.deleteReminderById(id)
}
