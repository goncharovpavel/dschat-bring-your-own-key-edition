package dev.chungjungsoo.gptmobile.data.repository

import dev.chungjungsoo.gptmobile.data.database.entity.ChatRoomV2
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebSearchPreferenceStoreTest {
    private val room = ChatRoomV2(id = 7, title = "Chat", enabledPlatform = listOf("flash"))

    @Test
    fun latestChoiceSurvivesOverlappingWritesAndReopening() = runBlocking {
        withTimeout(5_000) {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                val firstWriteStarted = CompletableDeferred<Unit>()
                val releaseFirstWrite = CompletableDeferred<Unit>()
                val persisted = AtomicBoolean(false)
                val writes = CopyOnWriteArrayList<Boolean>()
                val store = WebSearchPreferenceStore(
                    { _, enabled ->
                        writes.add(enabled)
                        if (writes.size == 1) {
                            firstWriteStarted.complete(Unit)
                            releaseFirstWrite.await()
                        }
                        persisted.set(enabled)
                    },
                    scope
                )

                val first = store.save(room.id, true)
                firstWriteStarted.await()
                val second = store.save(room.id, false)
                val reopened = async { store.load(room.id) { room.copy(webSearchEnabled = persisted.get()) } }
                releaseFirstWrite.complete(Unit)
                first.await()
                second.await()

                assertFalse(reopened.await().webSearchEnabled)
                assertFalse(persisted.get())
                assertEquals(listOf(true, false), writes.toList())
                assertTrue(store.load(room.id) { room.copy(webSearchEnabled = true) }.webSearchEnabled)
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun reopeningWhileReadIsPendingSeesNewChoice() = runBlocking {
        withTimeout(5_000) {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                val readStarted = CompletableDeferred<Unit>()
                val releaseRead = CompletableDeferred<Unit>()
                val persisted = AtomicBoolean(false)
                val store = WebSearchPreferenceStore({ _, enabled -> persisted.set(enabled) }, scope)
                val reopened = async {
                    store.load(room.id) {
                        readStarted.complete(Unit)
                        releaseRead.await()
                        room
                    }
                }
                readStarted.await()
                val write = store.save(room.id, true)
                releaseRead.complete(Unit)

                assertTrue(reopened.await().webSearchEnabled)
                write.await()
                assertTrue(persisted.get())
                assertFalse(store.load(room.id) { room }.webSearchEnabled)
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun closingScreenDoesNotCancelPendingWrite() = runBlocking {
        withTimeout(5_000) {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                val writeStarted = CompletableDeferred<Unit>()
                val releaseWrite = CompletableDeferred<Unit>()
                val persisted = CompletableDeferred<Boolean>()
                val store = WebSearchPreferenceStore(
                    { _, enabled ->
                        writeStarted.complete(Unit)
                        releaseWrite.await()
                        persisted.complete(enabled)
                    },
                    scope
                )
                val screen = launch { store.save(room.id, true).await() }
                writeStarted.await()
                screen.cancelAndJoin()
                releaseWrite.complete(Unit)

                assertTrue(persisted.await())
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun failedWriteStaysPendingUntilAnotherChoiceIsSaved() = runBlocking {
        withTimeout(5_000) {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                val fail = AtomicBoolean(true)
                val store = WebSearchPreferenceStore(
                    { _, _ -> if (fail.get()) error("database unavailable") },
                    scope
                )
                val failedWrite = store.save(room.id, true)
                assertEquals("database unavailable", runCatching { failedWrite.await() }.exceptionOrNull()?.message)
                assertTrue(store.load(room.id) { room }.webSearchEnabled)

                fail.set(false)
                store.save(room.id, false).await()
                assertTrue(store.load(room.id) { room.copy(webSearchEnabled = true) }.webSearchEnabled)
            } finally {
                scope.cancel()
            }
        }
    }
}
