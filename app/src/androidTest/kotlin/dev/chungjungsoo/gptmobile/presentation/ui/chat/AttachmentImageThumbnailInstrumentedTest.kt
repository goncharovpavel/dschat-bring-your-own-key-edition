package dev.chungjungsoo.gptmobile.presentation.ui.chat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.media.ExifInterface
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.core.app.ApplicationProvider
import dev.chungjungsoo.gptmobile.presentation.theme.GPTMobileTheme
import dev.chungjungsoo.gptmobile.util.FileUtils
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AttachmentImageThumbnailInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun draftAndMessageShowTheOrientedPreparedImage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = File.createTempFile("thumbnail-", ".jpg", context.cacheDir)
        var prepared: File? = null
        try {
            val bitmap = Bitmap.createBitmap(2400, 1200, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                val paint = Paint()
                listOf(AndroidColor.RED, AndroidColor.GREEN, AndroidColor.BLUE, AndroidColor.YELLOW).forEachIndexed { index, color ->
                    paint.color = color
                    val left = (index % 2) * 1200f
                    val top = (index / 2) * 600f
                    canvas.drawRect(left, top, left + 1200f, top + 600f, paint)
                }
                source.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
            } finally {
                bitmap.recycle()
            }
            ExifInterface(source.absolutePath).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }
            val result = checkNotNull(FileUtils.prepareAttachmentForUpload(context, source.path))
            assertTrue(result.wasResized)
            prepared = File(result.preparedFilePath)
            val preparedPath = prepared.path
            composeRule.setContent {
                GPTMobileTheme {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        FileThumbnail(
                            attachment = ChatAttachmentDraft(source.path, preparedPath, status = ChatAttachmentDraft.Status.Ready),
                            onRemove = {}
                        )
                        MessageFileThumbnailRow(files = listOf(preparedPath))
                    }
                }
            }
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithTag("attachment-image-preview", useUnmergedTree = true).fetchSemanticsNodes().size == 2
            }
            val draft = composeRule.onAllNodesWithTag("attachment-image-preview", useUnmergedTree = true)[0].captureToImage().toPixelMap()
            assertColorNear("draft top left", Color.Blue, draft[draft.width * 3 / 8, draft.height / 4])
            assertColorNear("draft bottom left", Color.Yellow, draft[draft.width * 3 / 8, draft.height * 3 / 4])
            assertColorNear("draft bottom right", Color.Green, draft[draft.width * 5 / 8, draft.height * 3 / 4])
            val message = composeRule.onAllNodesWithTag("attachment-image-preview", useUnmergedTree = true)[1].captureToImage().toPixelMap()
            assertColorNear("message top left", Color.Blue, message[message.width * 3 / 8, message.height / 4])
            assertColorNear("message top right", Color.Red, message[message.width * 5 / 8, message.height / 4])
            assertColorNear("message bottom left", Color.Yellow, message[message.width * 3 / 8, message.height * 3 / 4])
            assertColorNear("message bottom right", Color.Green, message[message.width * 5 / 8, message.height * 3 / 4])
        } finally {
            prepared?.delete()
            source.delete()
        }
    }

    private fun assertColorNear(label: String, expected: Color, actual: Color) {
        val difference = maxOf(abs(expected.red - actual.red), abs(expected.green - actual.green), abs(expected.blue - actual.blue))
        assertTrue("$label: expected $expected, got $actual", difference < 0.15f)
    }
}
