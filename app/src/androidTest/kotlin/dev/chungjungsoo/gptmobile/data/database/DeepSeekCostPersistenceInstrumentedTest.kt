package dev.chungjungsoo.gptmobile.data.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.chungjungsoo.gptmobile.data.billing.DeepSeekCostSummary
import dev.chungjungsoo.gptmobile.data.database.entity.ChatPlatformModelV2
import dev.chungjungsoo.gptmobile.data.database.entity.DeepSeekRequestCost
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeepSeekCostPersistenceInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, ChatDatabaseV2::class.java)

    @Test
    fun migrationAndReopenPreserveSnapshotsAndCountEachAttemptOnce() = runBlocking {
        val context = instrumentation.targetContext
        val databaseName = "deepseek-request-costs"
        context.deleteDatabase(databaseName)
        try {
            helper.createDatabase(databaseName, 11).apply {
                execSQL(
                    "INSERT INTO chats_v2 (chat_id, title, enabled_platform, created_at, updated_at) VALUES (1, 'Existing chat', '', 0, 0)"
                )
                execSQL(
                    """
                    INSERT INTO messages_v2 (
                        message_id, chat_id, thoughts, content, attachments, revisions,
                        active_revision_index, linked_message_id, platform_type, created_at
                    ) VALUES
                        (1, 1, '', 'Question', '[]', '[]', -1, 0, NULL, 0),
                        (2, 1, '', 'Answer', '[]', '[]', -1, 1, 'deepseek', 0)
                    """.trimIndent()
                )
                execSQL(
                    """
                    INSERT INTO agent_runs (
                        run_id, chat_id, user_message_id, assistant_message_id, profile_uid,
                        provider_snapshot, model_snapshot, status, created_at
                    ) VALUES ('legacy-run', 1, 1, 2, 'deepseek', 'DeepSeek', 'deepseek-flash', 'COMPLETED', 0)
                    """.trimIndent()
                )
                close()
            }
            helper.runMigrationsAndValidate(
                databaseName,
                12,
                true,
                ChatDatabaseV2Migrations.MIGRATION_11_12
            ).use { migrated ->
                migrated.query("SELECT title FROM chats_v2 WHERE chat_id = 1").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals("Existing chat", cursor.getString(0))
                }
            }

            suspend fun withDatabase(block: suspend (ChatDatabaseV2) -> Unit) {
                val database = Room.databaseBuilder(context, ChatDatabaseV2::class.java, databaseName)
                    .addMigrations(ChatDatabaseV2Migrations.MIGRATION_12_13, ChatDatabaseV2Migrations.MIGRATION_13_14)
                    .build()
                try {
                    block(database)
                } finally {
                    database.close()
                }
            }

            val first = DeepSeekRequestCost("first", 1, "run-1", "deepseek-flash", 1000, 3, 150, 600)
            val paidRetry = first.copy(attemptId = "retry", runId = "run-2", uncachedInputRate = 300)
            val interrupted = first.copy(attemptId = "interrupted", chatId = 2, runId = "run-3")
            withDatabase { database ->
                val legacyRun = checkNotNull(database.agentRunDao().getById("legacy-run"))
                assertNull(legacyRun.requestEndpoint)
                assertNull(legacyRun.requestedModel)
                assertNull(legacyRun.responseModel)
                assertNull(legacyRun.requestedEffort)
                assertNull(legacyRun.firstContextUserMessageId)
                database.agentRunDao().apply {
                    upsert(legacyRun.copy(runId = "run-1"))
                    recordDeepSeekRequest("run-1", "https://api.deepseek.com/chat/completions", "deepseek-flash", "high")
                    recordDeepSeekResponseModel("run-1", "fixture-returned-model")
                    setFirstContextUserMessageId("run-1", 1)
                }
                database.chatRoomDao().setDeepSeekContextWindow(1, 8_200)
                database.chatRoomDao().setDeepSeekReasoningEffort(1, "off")
                database.chatPlatformModelDao().upsertAll(ChatPlatformModelV2(1, "deepseek", "deepseek-v4-pro"))

                val dao = database.deepSeekRequestCostDao()
                dao.start(first)
                dao.recordUsage(first.attemptId, "{\"prompt_tokens\":1}", 150L)
                dao.recordUsage(first.attemptId, "{\"prompt_tokens\":2}", 300L)
                dao.start(paidRetry)
                dao.recordUsage(paidRetry.attemptId, "{\"prompt_tokens\":1}", 300L)
                dao.start(interrupted)
            }

            withDatabase { database ->
                val chat = database.chatRoomDao().getChatRooms().single()
                assertEquals("off", chat.deepSeekReasoningEffort)
                assertEquals(8_200, chat.deepSeekContextWindowTokens)
                assertEquals("deepseek-v4-pro", database.chatPlatformModelDao().getByChatId(1).single().model)
                val run = checkNotNull(database.agentRunDao().getById("run-1"))
                assertEquals("https://api.deepseek.com/chat/completions", run.requestEndpoint)
                assertEquals("deepseek-flash", run.requestedModel)
                assertEquals("fixture-returned-model", run.responseModel)
                assertEquals("high", run.requestedEffort)
                assertEquals(1, run.firstContextUserMessageId)

                val dao = database.deepSeekRequestCostDao()
                val attempts = dao.observeChat(1).first().associateBy { it.attemptId }
                assertEquals(first.copy(usageJson = "{\"prompt_tokens\":1}", estimatedCostNanoUsd = 150), attempts[first.attemptId])
                assertEquals(paidRetry.copy(usageJson = "{\"prompt_tokens\":1}", estimatedCostNanoUsd = 300), attempts[paidRetry.attemptId])
                assertEquals(interrupted, dao.observeChat(2).first().single())
                assertEquals(DeepSeekCostSummary(450L, 2, 1), dao.observeDeviceTotal().first())
                database.openHelper.writableDatabase.execSQL("DELETE FROM chats_v2 WHERE chat_id = 1")
                assertEquals(DeepSeekCostSummary(450L, 2, 1), dao.observeDeviceTotal().first())
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
    }
}
