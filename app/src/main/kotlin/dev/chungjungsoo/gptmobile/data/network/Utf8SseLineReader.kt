package dev.chungjungsoo.gptmobile.data.network

import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import java.io.ByteArrayOutputStream

/** Decode only after a complete line has arrived, even when a UTF-8 character spans network reads. */
internal class Utf8SseLineReader(
    private val channel: ByteReadChannel,
    private val maxLineBytes: Int = 16 * 1024 * 1024
) {
    private val buffer = ByteArray(8192)
    private var position = 0
    private var available = 0
    private var skipLineFeed = false
    private var endOfStream = false

    suspend fun readLine(): String? {
        if (endOfStream) return null
        val line = ByteArrayOutputStream()
        while (true) {
            if (position == available) {
                available = channel.readAvailable(buffer, 0, buffer.size)
                position = 0
                if (available == -1) {
                    endOfStream = true
                    return if (line.size() == 0) null else line.toString(Charsets.UTF_8.name())
                }
                if (available == 0) continue
            }

            if (skipLineFeed) {
                if (buffer[position] == '\n'.code.toByte()) position++
                skipLineFeed = false
                if (position == available) continue
            }

            var end = position
            while (end < available && buffer[end] != '\n'.code.toByte() && buffer[end] != '\r'.code.toByte()) end++
            val count = end - position
            check(count <= maxLineBytes - line.size()) { "SSE line exceeds the maximum size" }
            line.write(buffer, position, count)
            position = end
            if (position < available) {
                skipLineFeed = buffer[position] == '\r'.code.toByte()
                position++
                return line.toString(Charsets.UTF_8.name())
            }
        }
    }
}
