package dev.chungjungsoo.gptmobile.data.network

import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Utf8SseLineReaderTest {
    @Test
    fun returnsAnUnterminatedFinalLineAndThenEof() = runBlocking {
        val reader = Utf8SseLineReader(ByteReadChannel("первый\r\nвторой\nтретий\rпоследний"))

        assertEquals("первый", reader.readLine())
        assertEquals("второй", reader.readLine())
        assertEquals("третий", reader.readLine())
        assertEquals("последний", reader.readLine())
        assertNull(reader.readLine())
        assertNull(reader.readLine())
    }

    @Test
    fun enforcesTheLimitInBytes() = runBlocking {
        val reader = Utf8SseLineReader(ByteReadChannel("éé\nabcde\n"), maxLineBytes = 4)

        assertEquals("éé", reader.readLine())
        val failure = runCatching { reader.readLine() }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertEquals("SSE line exceeds the maximum size", failure?.message)
    }

    @Test
    fun handlesCrLfAcrossTheReadBufferBoundary() = runBlocking {
        val first = "a".repeat(8191)
        val reader = Utf8SseLineReader(ByteReadChannel("$first\r\nследующий\n"))

        assertEquals(first, reader.readLine())
        assertEquals("следующий", reader.readLine())
        assertNull(reader.readLine())
    }
}
