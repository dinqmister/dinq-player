package com.example.offlineplayer

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

val AvatarNames = listOf("Рыжик", "Серик", "Парень", "Девушка", "Горы", "Космос")

object AvatarStore {
    private fun file(ctx: Context) = File(ctx.filesDir, "avatar.img")

    fun hasCustom(ctx: Context): Boolean = file(ctx).exists()

    fun save(ctx: Context, uri: Uri): Boolean = try {
        ctx.contentResolver.openInputStream(uri)?.use { ins ->
            file(ctx).outputStream().use { out -> ins.copyTo(out) }
        }
        true
    } catch (e: Exception) {
        false
    }

    fun saveBitmap(ctx: Context, bmp: android.graphics.Bitmap): Boolean = CropTools.saveJpeg(bmp, file(ctx))

    fun load(ctx: Context, target: Int): ImageBitmap? {
        val f = file(ctx)
        if (!f.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            var sample = 1
            while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
}

/** Шесть встроенных аватарок, нарисованных кодом. */
@Composable
fun AvatarPreset(index: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 100f
        fun o(x: Float, y: Float) = Offset(x * s, y * s)

        fun tri(a: Offset, b: Offset, c: Offset, color: Color) {
            val p = Path()
            p.moveTo(a.x, a.y)
            p.lineTo(b.x, b.y)
            p.lineTo(c.x, c.y)
            p.close()
            drawPath(p, color)
        }

        fun cat(bg: Color, fur: Color, inner: Color, iris: Color, stripe: Color) {
            val dark = Color(0xFF1B1B1B)
            drawRect(bg)
            tri(o(20f, 44f), o(27f, 10f), o(48f, 30f), fur)
            tri(o(80f, 44f), o(73f, 10f), o(52f, 30f), fur)
            tri(o(26f, 38f), o(29f, 20f), o(41f, 32f), inner)
            tri(o(74f, 38f), o(71f, 20f), o(59f, 32f), inner)
            drawCircle(fur, radius = 33f * s, center = o(50f, 58f))
            drawLine(stripe, o(50f, 28f), o(50f, 38f), strokeWidth = 3f * s, cap = StrokeCap.Round)
            drawLine(stripe, o(41f, 30f), o(43f, 38f), strokeWidth = 3f * s, cap = StrokeCap.Round)
            drawLine(stripe, o(59f, 30f), o(57f, 38f), strokeWidth = 3f * s, cap = StrokeCap.Round)
            for (x in listOf(37f, 63f)) {
                drawCircle(Color.White, radius = 8f * s, center = o(x, 54f))
                drawCircle(iris, radius = 5.2f * s, center = o(x, 54f))
                drawCircle(dark, radius = 2.6f * s, center = o(x, 54f))
            }
            tri(o(46f, 64f), o(54f, 64f), o(50f, 69f), Color(0xFFF48FB1))
            drawLine(dark, o(50f, 69f), o(50f, 73f), strokeWidth = 1.6f * s, cap = StrokeCap.Round)
            drawLine(dark, o(50f, 73f), o(45f, 75f), strokeWidth = 1.6f * s, cap = StrokeCap.Round)
            drawLine(dark, o(50f, 73f), o(55f, 75f), strokeWidth = 1.6f * s, cap = StrokeCap.Round)
            for (dy in listOf(-3f, 3f)) {
                drawLine(Color.White.copy(alpha = 0.85f), o(30f, 68f + dy), o(11f, 66f + dy * 1.8f), strokeWidth = 1.4f * s, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.85f), o(70f, 68f + dy), o(89f, 66f + dy * 1.8f), strokeWidth = 1.4f * s, cap = StrokeCap.Round)
            }
        }

        fun person(bg: Color, skin: Color, hair: Color, shirt: Color, long: Boolean) {
            val dark = Color(0xFF3E2723)
            drawRect(bg)
            if (long) {
                drawRoundRect(
                    color = hair,
                    topLeft = o(23f, 24f),
                    size = Size(54f * s, 66f * s),
                    cornerRadius = CornerRadius(27f * s)
                )
            }
            val body = Path()
            body.moveTo(12f * s, 101f * s)
            body.cubicTo(12f * s, 78f * s, 30f * s, 70f * s, 50f * s, 70f * s)
            body.cubicTo(70f * s, 70f * s, 88f * s, 78f * s, 88f * s, 101f * s)
            body.close()
            drawPath(body, shirt)
            drawRect(skin, topLeft = o(42f, 58f), size = Size(16f * s, 16f * s))
            drawCircle(skin, radius = 22f * s, center = o(50f, 46f))
            drawArc(
                color = hair,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = o(26f, 22f),
                size = Size(48f * s, 44f * s)
            )
            drawCircle(dark, radius = 2.8f * s, center = o(42f, 51f))
            drawCircle(dark, radius = 2.8f * s, center = o(58f, 51f))
            drawCircle(Color(0xFFFF8A80).copy(alpha = 0.45f), radius = 4f * s, center = o(36f, 58f))
            drawCircle(Color(0xFFFF8A80).copy(alpha = 0.45f), radius = 4f * s, center = o(64f, 58f))
            drawArc(
                color = dark,
                startAngle = 25f,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = o(42f, 54f),
                size = Size(16f * s, 10f * s),
                style = Stroke(width = 2f * s, cap = StrokeCap.Round)
            )
        }

        when (index) {
            0 -> cat(Color(0xFFFFE0B2), Color(0xFFFF9800), Color(0xFFFFCDD2), Color(0xFF8BC34A), Color(0xFFE65100))
            1 -> cat(Color(0xFFCFD8DC), Color(0xFF90A4AE), Color(0xFFF8BBD0), Color(0xFF4FC3F7), Color(0xFF546E7A))
            2 -> person(Color(0xFFBBDEFB), Color(0xFFFFCCBC), Color(0xFF4E342E), Color(0xFF1976D2), false)
            3 -> person(Color(0xFFF8BBD0), Color(0xFFFFDDC4), Color(0xFF6D4C41), Color(0xFFEC407A), true)
            4 -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF2B5876), Color(0xFFF2A65A)),
                        startY = 0f,
                        endY = 70f * s
                    ),
                    size = Size(100f * s, 100f * s)
                )
                drawCircle(Color(0xFFFFE3A3), radius = 11f * s, center = o(68f, 38f))
                tri(o(-12f, 100f), o(30f, 38f), o(72f, 100f), Color(0xFF37474F))
                tri(o(28f, 100f), o(74f, 46f), o(120f, 100f), Color(0xFF263238))
                tri(o(22f, 52f), o(30f, 38f), o(38f, 52f), Color.White.copy(alpha = 0.9f))
                drawRect(Color(0xFF1B2A2F), topLeft = o(0f, 86f), size = Size(100f * s, 14f * s))
            }
            else -> {
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF0D1B4C), Color(0xFF3B1E6B))),
                    size = Size(100f * s, 100f * s)
                )
                for (p in listOf(15f to 20f, 80f to 15f, 70f to 80f, 22f to 76f, 50f to 10f, 90f to 55f)) {
                    drawCircle(Color.White, radius = 1.6f * s, center = o(p.first, p.second))
                }
                drawCircle(Color(0xFFFFB74D), radius = 20f * s, center = o(50f, 52f))
                drawCircle(Color(0xFFF57C00).copy(alpha = 0.5f), radius = 9f * s, center = o(56f, 46f))
                drawOval(
                    color = Color(0xFFE1BEE7),
                    topLeft = o(18f, 46f),
                    size = Size(64f * s, 14f * s),
                    style = Stroke(width = 3f * s)
                )
            }
        }
    }
}

/** Аватарка пользователя: встроенная ("preset:N") или своя ("custom"). Форма — круг. */
@Composable
fun Avatar(avatar: String, version: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.clip(CircleShape).background(scheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (avatar == "custom") {
            val ctx = LocalContext.current.applicationContext
            val state = produceState<ImageBitmap?>(null, version) {
                value = withContext(Dispatchers.IO) { AvatarStore.load(ctx, 384) }
            }
            val bmp = state.value
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AppIcon(Ic.USER, tint = scheme.primary)
            }
        } else if (avatar.startsWith("preset:")) {
            AvatarPreset(avatar.removePrefix("preset:").toIntOrNull() ?: 0, Modifier.fillMaxSize())
        } else {
            AppIcon(Ic.USER, tint = scheme.primary)
        }
    }
}
