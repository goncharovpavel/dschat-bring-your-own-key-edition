package dev.chungjungsoo.gptmobile.data.database

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRunDraft
import dev.chungjungsoo.gptmobile.data.database.entity.ChatRoomV2
import dev.chungjungsoo.gptmobile.data.database.entity.MessageV2
import dev.chungjungsoo.gptmobile.data.database.entity.PersistAgentRetryRequest
import dev.chungjungsoo.gptmobile.data.database.entity.PersistAgentTurnRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WebSearchPreferencePersistenceInstrumentedTest {
    @Test
    fun snapshotsCannotOverwritePreferenceAndRunsKeepTheirOwnChoices() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "web-search-preference-persistence"
        context.deleteDatabase(databaseName)
        suspend fun withDatabase(block: suspend (ChatDatabaseV2) -> Unit) {
            val database = Room.databaseBuilder(context, ChatDatabaseV2::class.java, databaseName).build()
            try {
                block(database)
            } finally {
                database.close()
            }
        }

        try {
            withDatabase { database ->
                val chats = database.chatRoomDao()
                val persistence = database.agentPersistenceDao()
                val newRoom = ChatRoomV2(title = "Flash", enabledPlatform = listOf("flash"), webSearchEnabled = true)
                val first = persistence.persistAgentTurn(
                    PersistAgentTurnRequest(newRoom, userMessage("First"), listOf(run("first", true)), emptyMap())
                )
                val chatId = first.chatRoom.id
                assertTrue(first.chatRoom.webSearchEnabled)
                assertTrue(first.runs.single().webSearchEnabled)

                // A turn started with an older chat snapshot must not undo a newer toggle.
                chats.setWebSearchEnabled(chatId, false)
                val second = persistence.persistAgentTurn(
                    PersistAgentTurnRequest(first.chatRoom, userMessage("Second"), listOf(run("second", true)), emptyMap())
                )
                assertFalse(second.chatRoom.webSearchEnabled)
                assertTrue(second.runs.single().webSearchEnabled)
                assertFalse(chats.getChatRooms().single().webSearchEnabled)

                // The message editor can also save an older snapshot after a toggle.
                chats.setWebSearchEnabled(chatId, true)
                persistence.saveChatSnapshot(second.chatRoom, persistence.getMessages(chatId), emptyMap())
                assertTrue(chats.getChatRooms().single().webSearchEnabled)

                chats.setWebSearchEnabled(chatId, false)
                val retry = persistence.persistAgentRetry(
                    PersistAgentRetryRequest(first.userMessage, first.assistantMessages.single(), run("retry", true))
                )
                assertTrue(retry.run.webSearchEnabled)
                assertFalse(chats.getChatRooms().single().webSearchEnabled)
                chats.addChatRoom(ChatRoomV2(title = "Other", enabledPlatform = listOf("flash")))
                chats.setWebSearchEnabled(chatId, true)
            }

            withDatabase { database ->
                val rooms = database.chatRoomDao().getChatRooms().associateBy { it.title }
                assertTrue(checkNotNull(rooms["Flash"]).webSearchEnabled)
                assertFalse(checkNotNull(rooms["Other"]).webSearchEnabled)
                assertTrue(checkNotNull(database.agentRunDao().getById("first")).webSearchEnabled)
                assertTrue(checkNotNull(database.agentRunDao().getById("second")).webSearchEnabled)
                assertTrue(checkNotNull(database.agentRunDao().getById("retry")).webSearchEnabled)
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
    }

    private fun userMessage(text: String) = MessageV2(content = text, platformType = null)

    private fun run(id: String, search: Boolean) = AgentRunDraft(
        runId = id,
        profileUid = "flash",
        providerSnapshot = "OPENAI",
        modelSnapshot = "deepseek-flash",
        webSearchEnabled = search
    )
}
