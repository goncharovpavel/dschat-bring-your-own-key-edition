package dev.chungjungsoo.gptmobile.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.ExifInterface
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JpegOrientationInstrumentedTest {
    @Test
    fun resizedJpegUsesExifOrientationForPreparedAndSentPixels() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceDirectory = checkNotNull(context.getExternalFilesDir(null))
        val jpeg = asymmetricJpeg()
        val cases = listOf(
            OrientationCase(null, listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW)),
            OrientationCase(null, listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW), corruptExif = true),
            OrientationCase(ExifInterface.ORIENTATION_NORMAL, listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW)),
            OrientationCase(ExifInterface.ORIENTATION_FLIP_HORIZONTAL, listOf(Color.GREEN, Color.RED, Color.YELLOW, Color.BLUE)),
            OrientationCase(ExifInterface.ORIENTATION_ROTATE_180, listOf(Color.YELLOW, Color.BLUE, Color.GREEN, Color.RED)),
            OrientationCase(ExifInterface.ORIENTATION_FLIP_VERTICAL, listOf(Color.BLUE, Color.YELLOW, Color.RED, Color.GREEN)),
            OrientationCase(ExifInterface.ORIENTATION_TRANSPOSE, listOf(Color.RED, Color.BLUE, Color.GREEN, Color.YELLOW), true, extension = ".gif"),
            OrientationCase(ExifInterface.ORIENTATION_ROTATE_90, listOf(Color.BLUE, Color.RED, Color.YELLOW, Color.GREEN), true),
            OrientationCase(ExifInterface.ORIENTATION_TRANSVERSE, listOf(Color.YELLOW, Color.GREEN, Color.BLUE, Color.RED), true),
            OrientationCase(ExifInterface.ORIENTATION_ROTATE_270, listOf(Color.GREEN, Color.YELLOW, Color.RED, Color.BLUE), true)
        )

        for (case in cases) {
            val source = File.createTempFile("orientation-", case.extension, sourceDirectory)
            var copied: File? = null
            var prepared: File? = null
            try {
                source.writeBytes(if (case.corruptExif) withCorruptExif(jpeg) else jpeg)
                case.orientation?.let { orientation ->
                    ExifInterface(source.absolutePath).apply {
                        setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
                        saveAttributes()
                    }
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", source)
                val copiedPath = checkNotNull(copyFileToAppDirectory(context, uri))
                copied = File(copiedPath)
                // Exercise both the app's copied-file path and content resolver streams.
                val input = if (case.orientation == ExifInterface.ORIENTATION_FLIP_HORIZONTAL) uri.toString() else copiedPath
                val result = checkNotNull(FileUtils.prepareAttachmentForUpload(context, input))
                prepared = File(result.preparedFilePath)

                assertTrue("EXIF ${case.orientation} must be resized", result.wasResized)
                assertEquals("image/jpeg", result.mimeType)
                val decoded = checkNotNull(BitmapFactory.decodeFile(prepared.path))
                try {
                    assertEquals(if (case.swapsDimensions) 1024 else 2048, decoded.width)
                    assertEquals(if (case.swapsDimensions) 2048 else 1024, decoded.height)
                    val corners = listOf(
                        decoded.getPixel(decoded.width / 4, decoded.height / 4),
                        decoded.getPixel(decoded.width * 3 / 4, decoded.height / 4),
                        decoded.getPixel(decoded.width / 4, decoded.height * 3 / 4),
                        decoded.getPixel(decoded.width * 3 / 4, decoded.height * 3 / 4)
                    )
                    corners.zip(case.corners).forEachIndexed { index, (actual, expected) ->
                        assertColorNear("EXIF ${case.orientation}, corner $index", expected, actual)
                    }
                } finally {
                    decoded.recycle()
                }
                val outputOrientation = ExifInterface(prepared.absolutePath)
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)
                assertTrue(outputOrientation == ExifInterface.ORIENTATION_UNDEFINED || outputOrientation == ExifInterface.ORIENTATION_NORMAL)

                if (case.orientation == ExifInterface.ORIENTATION_ROTATE_90) {
                    val attachment = ChatAttachment(copiedPath, prepared.path, source.name, result.mimeType, prepared.length())
                    val turn = ConversationTurn(MessageV2(chatId = 1, platformType = null, content = "", attachments = listOf(attachment)), null, true)
                    val message = ProviderAttachmentEncoder(context).openAIChatMessages(listOf(turn), null, deepSeekVision = true).single()
                    val imageUrl = (message.content!!.single() as ImageContent).imageUrl.url
                    assertTrue(imageUrl.startsWith("data:image/jpeg;base64,"))
                    assertArrayEquals(prepared.readBytes(), Base64.getDecoder().decode(imageUrl.substringAfter(',')))
                }
            } finally {
                prepared?.delete()
                copied?.delete()
                source.delete()
            }
        }
    }

    private fun asymmetricJpeg(): ByteArray {
        val bitmap = Bitmap.createBitmap(2400, 1200, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(bitmap)
            val paint = Paint()
            listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW).forEachIndexed { index, color ->
                paint.color = color
                val left = (index % 2) * 1200f
                val top = (index / 2) * 600f
                canvas.drawRect(left, top, left + 1200f, top + 600f, paint)
            }
            ByteArrayOutputStream().use { output ->
                assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output))
                output.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun assertColorNear(label: String, expected: Int, actual: Int) {
        val difference = maxOf(
            abs(Color.red(expected) - Color.red(actual)),
            abs(Color.green(expected) - Color.green(actual)),
            abs(Color.blue(expected) - Color.blue(actual))
        )
        assertTrue("$label: expected $expected, got $actual", difference <= 35)
    }

    private fun withCorruptExif(jpeg: ByteArray): ByteArray {
        // A JPEG decoder can still read the pixels after this invalid TIFF IFD offset.
        val app1 = byteArrayOf(
            0xff.toByte(), 0xe1.toByte(), 0, 16,
            'E'.code.toByte(), 'x'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), 0, 0,
            'I'.code.toByte(), 'I'.code.toByte(), 42, 0, 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0x7f
        )
        return jpeg.copyOfRange(0, 2) + app1 + jpeg.copyOfRange(2, jpeg.size)
    }

    private data class OrientationCase(
        val orientation: Int?,
        val corners: List<Int>,
        val swapsDimensions: Boolean = false,
        val extension: String = ".jpg",
        val corruptExif: Boolean = false
    )
}
