package dev.chungjungsoo.gptmobile.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import dev.chungjungsoo.gptmobile.data.database.entity.ChatRoomV2

@Dao
interface ChatRoomV2Dao {

    @Query("SELECT * FROM chats_v2 ORDER BY updated_at DESC")
    suspend fun getChatRooms(): List<ChatRoomV2>

    @Query("SELECT deepseek_context_window_tokens FROM chats_v2 WHERE chat_id = :chatId")
    suspend fun getDeepSeekContextWindow(chatId: Int): Int?

    @Query("UPDATE chats_v2 SET deepseek_context_window_tokens = :tokens WHERE chat_id = :chatId")
    suspend fun setDeepSeekContextWindow(chatId: Int, tokens: Int?)

    @Query("UPDATE chats_v2 SET deepseek_reasoning_effort = :effort WHERE chat_id = :chatId")
    suspend fun setDeepSeekReasoningEffort(chatId: Int, effort: String)

    @Query("UPDATE chats_v2 SET web_search_enabled = :enabled WHERE chat_id = :chatId")
    suspend fun setWebSearchEnabled(chatId: Int, enabled: Boolean)

    @Query("UPDATE chats_v2 SET title = :title WHERE chat_id = :chatId")
    suspend fun updateTitle(chatId: Int, title: String)

    @Query("SELECT * FROM chats_v2 WHERE title LIKE '%' || :query || '%' ORDER BY updated_at DESC")
    suspend fun searchChatRoomsByTitle(query: String): List<ChatRoomV2>

    @Insert
    suspend fun addChatRoom(chatRoom: ChatRoomV2): Long

    @Update
    suspend fun editChatRoom(chatRoom: ChatRoomV2)

    @Delete
    suspend fun deleteChatRooms(vararg chatRooms: ChatRoomV2)
}
