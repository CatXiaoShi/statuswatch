package luolang.status.ui.components

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import luolang.status.data.AppSettings
import luolang.status.data.BlurLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * 个性化底图：铺满背景 + 模糊 + 暗化蒙层。
 *
 * 模糊用「大幅降采样再放大」实现，所有系统版本都可用，内存占用也可控。
 */
@Composable
fun AppBackground(
    settings: AppSettings,
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val path = settings.backgroundPath
    val blur = settings.blurLevel
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path, blur) {
        value = withContext(Dispatchers.IO) {
            val p = path ?: return@withContext null
            runCatching { loadBlurred(p, blur)?.asImageBitmap() }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val img = bitmap
        if (img != null) {
            // Android 12+ 用 RenderEffect 做真正的毛玻璃模糊，低版本退回降采样模糊
            val blurRadius = blur.radius
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > 0f) {
                Modifier.blur(blurRadius.dp)
            } else {
                Modifier
            }
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().then(blurModifier),
            )
            val dim = settings.backgroundDim.coerceIn(0f, 0.9f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (dark) Color.Black.copy(alpha = dim)
                        else Color.White.copy(alpha = dim * 0.85f),
                    ),
            )
            // 毛玻璃高光：顶部偏亮、底部偏暗，配合半透明卡片形成磨砂感
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = if (dark) {
                                listOf(Color.White.copy(alpha = 0.06f), Color.Transparent, Color.Black.copy(alpha = 0.18f))
                            } else {
                                listOf(Color.White.copy(alpha = 0.28f), Color.Transparent, Color.White.copy(alpha = 0.10f))
                            },
                        ),
                    ),
            )
        }
        content()
    }
}

/**
 * 读取并模糊背景图。divisor 越大越模糊（先缩小到 1/divisor，再用双线性放大）。
 */
private fun loadBlurred(path: String, level: BlurLevel): android.graphics.Bitmap? {
    val file = File(path)
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val divisor = when (level) {
        BlurLevel.OFF -> 1
        BlurLevel.LIGHT -> 5
        BlurLevel.MEDIUM -> 12
        BlurLevel.STRONG -> 22
    }
    // 最终输出宽度固定，保证不同屏幕都能铺满
    val targetWidth = 1100
    val smallWidth = max(8, targetWidth / divisor)
    val ratio = smallWidth.toFloat() / bounds.outWidth
    val smallHeight = max(8, (bounds.outHeight * ratio).toInt())

    val opts = BitmapFactory.Options().apply {
        inSampleSize = max(1, bounds.outWidth / smallWidth)
        inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
    }
    val decoded = BitmapFactory.decodeFile(path, opts) ?: return null
    var current = android.graphics.Bitmap.createScaledBitmap(decoded, smallWidth, smallHeight, true)
    if (current != decoded) decoded.recycle()

    // 2 倍逐级放大，比一步放大更柔和
    while (current.width < targetWidth) {
        val nextW = minOf(current.width * 2, targetWidth)
        val nextH = max(1, (current.height.toFloat() * nextW / current.width).toInt())
        val next = android.graphics.Bitmap.createScaledBitmap(current, nextW, nextH, true)
        current.recycle()
        current = next
    }
    return current
}
