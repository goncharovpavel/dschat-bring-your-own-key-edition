package dev.chungjungsoo.gptmobile.data.repository

import dev.chungjungsoo.gptmobile.data.database.dao.ChatRoomV2Dao
import dev.chungjungsoo.gptmobile.data.database.entity.ChatRoomV2
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Keeps the latest choice available while an asynchronous database write is pending. */
@Singleton
class WebSearchPreferenceStore internal constructor(
    private val write: suspend (Int, Boolean) -> Unit,
    private val scope: CoroutineScope
) {
    @Inject
    constructor(chatRoomDao: ChatRoomV2Dao) : this(
        { chatId, enabled -> chatRoomDao.setWebSearchEnabled(chatId, enabled) },
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    )

    private data class PendingWrite(val enabled: Boolean, val token: Any = Any())

    private val pending = MutableStateFlow<Map<Int, PendingWrite>>(emptyMap())
    private val writeMutex = Mutex()

    suspend fun load(chatId: Int, read: suspend () -> ChatRoomV2): ChatRoomV2 = writeMutex.withLock {
        val room = read()
        room.copy(webSearchEnabled = pending.value[chatId]?.enabled ?: room.webSearchEnabled)
    }

    fun save(chatId: Int, enabled: Boolean): Deferred<Unit> {
        require(chatId > 0)
        pending.update { it + (chatId to PendingWrite(enabled)) }
        return scope.async {
            writeMutex.withLock {
                val toWrite = pending.value[chatId] ?: return@withLock
                write(chatId, toWrite.enabled)
                pending.update { if (it[chatId] == toWrite) it - chatId else it }
            }
        }
    }
}
