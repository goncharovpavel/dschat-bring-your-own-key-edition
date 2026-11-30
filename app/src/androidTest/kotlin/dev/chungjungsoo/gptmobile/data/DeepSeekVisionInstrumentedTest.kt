package dev.chungjungsoo.gptmobile.data

import android.content.Context
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.chungjungsoo.gptmobile.data.agent.provider.ProviderAttachmentEncoder
import dev.chungjungsoo.gptmobile.data.context.ConversationTurn
import dev.chungjungsoo.gptmobile.data.database.entity.MessageV2
import dev.chungjungsoo.gptmobile.data.dto.openai.common.ImageContent
import dev.chungjungsoo.gptmobile.data.model.ChatAttachment
import dev.chungjungsoo.gptmobile.presentation.ui.chat.copyFileToAppDirectory
import dev.chungjungsoo.gptmobile.util.FileUtils
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeepSeekVisionInstrumentedTest {
    @Test
    fun pickedJpegCanBePreparedAtOriginalAndResizedDimensions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceDirectory = checkNotNull(context.getExternalFilesDir(null))
        for ((width, expectedWidth) in listOf(800 to 800, 2400 to 2048)) {
            val source = File.createTempFile("picked-image-", ".jpg", sourceDirectory)
            var copied: File? = null
            var prepared: File? = null
            try {
                val bitmap = Bitmap.createBitmap(width, 600, Bitmap.Config.ARGB_8888)
                try {
                    source.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
                } finally {
                    bitmap.recycle()
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", source)
                val path = checkNotNull(copyFileToAppDirectory(context, uri))
                copied = File(path)
                val result = checkNotNull(FileUtils.prepareAttachmentForUpload(context, path))
                prepared = File(result.preparedFilePath)

                assertEquals("image/jpeg", result.mimeType)
                assertEquals(expectedWidth != width, result.wasResized)
                assertEquals(expectedWidth to (600 * expectedWidth / width), FileUtils.getImageDimensionsForDisplay(context, prepared.path))
            } finally {
                if (prepared != copied) prepared?.delete()
                copied?.delete()
                source.delete()
            }
        }
    }

    @Test
    fun imageOnlyFlashAndTextOnlyProUseSameHistory() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val file = File.createTempFile("vision-test", ".png", context.cacheDir)
        try {
            val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            val attachment = ChatAttachment(file.path, file.path, file.name, "image/png", file.length())
            val history = listOf(
                ConversationTurn(MessageV2(chatId = 1, platformType = null, content = "", attachments = listOf(attachment)), MessageV2(chatId = 1, platformType = null, content = "A picture"), false),
                ConversationTurn(MessageV2(chatId = 1, platformType = null, content = "What color?"), null, true)
            )
            val encoder = ProviderAttachmentEncoder(context)
            val flash = encoder.openAIChatMessages(history, null, includeImages = true, deepSeekVision = true)
            assertEquals(3, flash.size)
            assertTrue((flash.first().content!!.single() as ImageContent).imageUrl.url.startsWith("data:image/png;base64,"))
            val oldAttachment = attachment.copy(preparedFilePath = File(context.cacheDir, "missing-old-prepared.png").path)
            val oldHistory = listOf(history.first().copy(userMessage = history.first().userMessage.copy(attachments = listOf(oldAttachment))))
            val restored = encoder.openAIChatMessages(oldHistory, null, includeImages = true, deepSeekVision = true)
            assertEquals(flash.first().content, restored.first().content)
            val pro = encoder.openAIChatMessages(history, null, includeImages = false, deepSeekVision = true)
            assertEquals(2, pro.size)
            assertEquals("A picture", (pro.first().content!!.single() as dev.chungjungsoo.gptmobile.data.dto.openai.common.TextContent).text)
        } finally {
            file.delete()
        }
    }

    @Test
    fun corruptImageFailsInsteadOfBeingOmitted() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val file = File.createTempFile("vision-invalid", ".png", context.cacheDir)
        try {
            file.writeText("not an image")
            val attachment = ChatAttachment(file.path, file.path, file.name, "image/png", file.length())
            val turn = ConversationTurn(MessageV2(chatId = 1, platformType = null, content = "Describe", attachments = listOf(attachment)), null, true)
            val result = runCatching { ProviderAttachmentEncoder(context).openAIChatMessages(listOf(turn), null, true, true) }
            assertTrue(result.isFailure)
        } finally {
            file.delete()
        }
    }
}
