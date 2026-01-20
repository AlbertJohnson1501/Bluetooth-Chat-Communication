package com.sky.publichelpline.BluetoothChat

import android.content.Context
import kotlinx.coroutines.flow.Flow

class ChatRepository(context: Context) {

    private val dao = ChatDatabase.get(context).messageDao()

    val messages: Flow<List<MessageEntity>> = dao.getMessages()

    suspend fun addMessage(sender: String, text: String) {
        dao.insert(
            MessageEntity(sender = sender, text = text)
        )
    }
}
