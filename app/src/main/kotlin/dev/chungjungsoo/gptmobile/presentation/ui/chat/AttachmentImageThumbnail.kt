package dev.chungjungsoo.gptmobile.presentation.ui.chat

import android.graphics.ImageDecoder
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import dev.chungjungsoo.gptmobile.R
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_THUMBNAIL_DIMENSION_PX = 256

@Composable
internal fun AttachmentImageThumbnail(
    filePath: String,
    fallbackTint: Color,
    modifier: Modifier = Modifier,
    fallbackModifier: Modifier = Modifier
) {
    key(filePath) {
        val bitmap by produceState<ImageBitmap?>(initialValue = null) {
            value = withContext(Dispatchers.IO) {
                try {
                    val source = ImageDecoder.createSource(File(filePath))
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        val width = info.size.width
                        val height = info.size.height
                        val longestEdge = maxOf(width, height)
                        if (longestEdge > MAX_THUMBNAIL_DIMENSION_PX) {
                            val scale = MAX_THUMBNAIL_DIMENSION_PX.toFloat() / longestEdge
                            decoder.setTargetSize((width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1))
                        }
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }.asImageBitmap()
                } catch (_: IOException) {
                    null
                } catch (_: RuntimeException) {
                    null
                }
            }
        }
        Box(modifier) {
            val image = bitmap
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = File(filePath).name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().testTag("attachment-image-preview")
                )
            } else {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_image),
                    contentDescription = File(filePath).name,
                    modifier = fallbackModifier,
                    tint = fallbackTint
                )
            }
        }
    }
}
