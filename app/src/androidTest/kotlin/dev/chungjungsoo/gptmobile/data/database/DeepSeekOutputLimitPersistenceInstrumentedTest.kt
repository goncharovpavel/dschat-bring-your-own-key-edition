package dev.chungjungsoo.gptmobile.data.database

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.chungjungsoo.gptmobile.data.agent.terminalAgentMessage
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRunDraft
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRunStatus
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRunTerminalError
import dev.chungjungsoo.gptmobile.data.database.entity.AssistantTimelineItem
import dev.chungjungsoo.gptmobile.data.database.entity.AssistantTimelineItemType
import dev.chungjungsoo.gptmobile.data.database.entity.ChatRoomV2
import dev.chungjungsoo.gptmobile.data.database.entity.DeepSeekRequestCost
import dev.chungjungsoo.gptmobile.data.database.entity.MessageV2
import dev.chungjungsoo.gptmobile.data.database.entity.PersistAgentRetryRequest
import dev.chungjungsoo.gptmobile.data.database.entity.PersistAgentTurnRequest
import dev.chungjungsoo.gptmobile.data.database.entity.effectiveContent
import dev.chungjungsoo.gptmobile.data.database.entity.effectiveRunId
import dev.chungjungsoo.gptmobile.data.database.entity.effectiveThoughts
import dev.chungjungsoo.gptmobile.data.database.entity.effectiveTimeline
import dev.chungjungsoo.gptmobile.data.database.entity.selectRevision
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeepSeekOutputLimitPersistenceInstrumentedTest {
    @Test
    fun outputLimitAndManualRetrySurviveDatabaseReopen() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        for (partial in listOf(false, true)) {
            val name = "deepseek-output-limit-$partial"
            context.deleteDatabase(name)
            try {
                suspend fun withDatabase(block: suspend (ChatDatabaseV2) -> Unit) {
                    val database = Room.databaseBuilder(context, ChatDatabaseV2::class.java, name)
                        .addCallback(ChatDatabaseV2Migrations.AGENT_TOOL_BINDING_CALLBACK)
                        .build()
                    try {
                        block(database)
                    } finally {
                        database.close()
                    }
                }

                val error = AgentRunTerminalError.DEEPSEEK_OUTPUT_LIMIT
                val originalContent = if (partial) "Partial answer" else ""
                val terminalContent = if (partial) {
                    "Partial answer\n\n[Response stopped: $error]"
                } else {
                    "Error: $error"
                }
                val terminalTimeline = listOf(
                    AssistantTimelineItem(AssistantTimelineItemType.THINKING, content = "Reasoning"),
                    AssistantTimelineItem(AssistantTimelineItemType.TEXT, content = terminalContent)
                )
                var chatId = 0
                var userId = 0
                var assistantId = 0

                withDatabase { database ->
                    val turn = database.agentPersistenceDao().persistAgentTurn(
                        PersistAgentTurnRequest(
                            chatRoom = ChatRoomV2(title = "Chat", enabledPlatform = listOf("deepseek")),
                            userMessage = MessageV2(content = "Question", platformType = null),
                            runs = listOf(AgentRunDraft("run-1", "deepseek", "CUSTOM", "deepseek-flash")),
                            chatPlatformModels = mapOf("deepseek" to "deepseek-flash")
                        )
                    )
                    chatId = turn.chatRoom.id
                    userId = turn.userMessage.id
                    assistantId = turn.assistantMessages.single().id
                    assertEquals(1, database.agentRunDao().markRunning("run-1", 100L))
                    val streamed = turn.assistantMessages.single().copy(
                        content = originalContent,
                        thoughts = "Reasoning",
                        timeline = buildList {
                            add(AssistantTimelineItem(AssistantTimelineItemType.THINKING, content = "Reasoning"))
                            if (partial) add(AssistantTimelineItem(AssistantTimelineItemType.TEXT, content = originalContent))
                        }
                    )
                    database.messageDao().editMessages(terminalAgentMessage(streamed, error, completedAt = 101L))
                    assertEquals(1, database.agentRunDao().finishRunning("run-1", AgentRunStatus.FAILED, 101L, error))
                    database.deepSeekRequestCostDao().start(
                        DeepSeekRequestCost("attempt-1", chatId, "run-1", "deepseek-flash", 100L, 3, 150, 600)
                    )
                    database.deepSeekRequestCostDao().recordUsage("attempt-1", "{\"completion_tokens\":200}", 120_000L)
                }

                withDatabase { database ->
                    val messages = database.messageDao().loadMessages(chatId)
                    val user = messages.first { it.id == userId }
                    val restored = messages.first { it.id == assistantId }
                    val run = checkNotNull(database.agentRunDao().getById("run-1"))
                    assertEquals(terminalContent, restored.content)
                    assertEquals("Reasoning", restored.thoughts)
                    assertEquals(terminalTimeline, restored.timeline)
                    assertEquals(AgentRunStatus.FAILED, run.status)
                    assertEquals(error, run.terminalError)
                    assertEquals(1, database.agentRunDao().getByChatId(chatId).size)
                    val cost = database.deepSeekRequestCostDao().observeChat(chatId).first().single()
                    assertEquals("run-1", cost.runId)
                    assertEquals("{\"completion_tokens\":200}", cost.usageJson)
                    assertEquals(120_000L, cost.estimatedCostNanoUsd)

                    val retry = database.agentPersistenceDao().persistAgentRetry(
                        PersistAgentRetryRequest(
                            userMessage = user,
                            assistantMessage = restored,
                            run = AgentRunDraft("run-2", "deepseek", "CUSTOM", "deepseek-flash", createdAt = 102L)
                        )
                    )
                    assertEquals(1, database.agentRunDao().markRunning("run-2", 103L))
                    database.messageDao().editMessages(retry.assistantMessage.copy(content = "Full answer"))
                    assertEquals(1, database.agentRunDao().finishRunning("run-2", AgentRunStatus.COMPLETED, 104L, null))
                }

                withDatabase { database ->
                    val latest = database.messageDao().loadMessages(chatId).first { it.id == assistantId }
                    val historical = latest.selectRevision(0)
                    assertEquals("Full answer", latest.effectiveContent())
                    assertEquals("run-2", latest.effectiveRunId())
                    assertEquals(terminalContent, historical.effectiveContent())
                    assertEquals("Reasoning", historical.effectiveThoughts())
                    assertEquals(terminalTimeline, historical.effectiveTimeline())
                    assertEquals("run-1", historical.effectiveRunId())
                    assertEquals(error, database.agentRunDao().getById("run-1")?.terminalError)
                    assertEquals(2, database.agentRunDao().getByChatId(chatId).size)
                    assertEquals("run-1", database.deepSeekRequestCostDao().observeChat(chatId).first().single().runId)
                }
            } finally {
                context.deleteDatabase(name)
            }
        }
    }
}
