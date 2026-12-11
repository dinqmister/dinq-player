package com.example.offlineplayer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

val PresetNames = listOf("Горы", "Озеро", "Море")

object WallpaperStore {
    private fun file(ctx: Context) = File(ctx.filesDir, "wallpaper.img")

    fun hasCustom(ctx: Context): Boolean = file(ctx).exists()

    fun saveBitmap(ctx: Context, bmp: Bitmap): Boolean = CropTools.saveJpeg(bmp, file(ctx))

    fun save(ctx: Context, uri: Uri): Boolean = try {
        ctx.contentResolver.openInputStream(uri)?.use { ins ->
            file(ctx).outputStream().use { out -> ins.copyTo(out) }
        }
        true
    } catch (e: Exception) {
        false
    }

    fun load(ctx: Context, target: Int): ImageBitmap? {
        val f = file(ctx)
        if (!f.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bmp = BitmapFactory.decodeFile(f.absolutePath, opts) ?: return null
            val orient = try {
                ExifInterface(f.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } catch (e: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
            val deg = when (orient) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (deg != 0f) {
                val m = Matrix()
                m.postRotate(deg)
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            }
            bmp.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
}

@Composable
fun rememberCustomWallpaper(version: Int): ImageBitmap? {
    val ctx = LocalContext.current
    val app = ctx.applicationContext
    val dm = ctx.resources.displayMetrics
    val target = maxOf(dm.widthPixels, dm.heightPixels)
    val state = produceState<ImageBitmap?>(null, version) {
        value = withContext(Dispatchers.IO) { WallpaperStore.load(app, target) }
    }
    return state.value
}

private fun DrawScope.ridge(color: Color, baseY: Float, amp: Float, freq: Float, phase: Float, sharp: Boolean) {
    val path = Path()
    val steps = 60
    path.moveTo(0f, size.height)
    for (i in 0..steps) {
        val x = size.width * i / steps
        val t = i * freq + phase
        val y = if (sharp) baseY + amp * abs(sin(t)) else baseY + amp * sin(t)
        path.lineTo(x, y)
    }
    path.lineTo(size.width, size.height)
    path.close()
    drawPath(path, color)
}

/** Три встроенных пейзажа, нарисованных кодом. */
@Composable
fun PresetWallpaper(index: Int, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        when (index) {
            1 -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF0E3B43), Color(0xFF2E7D6B), Color(0xFFBFE3C0)),
                        startY = 0f,
                        endY = h * 0.6f
                    ),
                    size = Size(w, h * 0.6f)
                )
                ridge(Color(0xFF2A6F62), h * 0.42f, h * 0.07f, 0.5f, 0.5f, true)
                ridge(Color(0xFF1B5148), h * 0.5f, h * 0.06f, 0.7f, 2f, true)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF2C7A7B), Color(0xFF0B2B33)),
                        startY = h * 0.6f,
                        endY = h
                    ),
                    topLeft = Offset(0f, h * 0.6f),
                    size = Size(w, h * 0.4f)
                )
                for (i in 0 until 12) {
                    val cx = w * (i + 0.5f) / 12f
                    val th = h * (0.07f + 0.035f * ((i * 7) % 5) / 4f)
                    val base = h * 0.64f
                    val tree = Path()
                    tree.moveTo(cx - w * 0.045f, base)
                    tree.lineTo(cx, base - th)
                    tree.lineTo(cx + w * 0.045f, base)
                    tree.close()
                    drawPath(tree, Color(0xFF0A2A22))
                }
                ridge(Color(0xFF071C17), h * 0.9f, h * 0.03f, 0.4f, 1f, false)
            }
            2 -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF0F2027), Color(0xFF2C5364), Color(0xFFF2A65A)),
                        startY = 0f,
                        endY = h * 0.55f
                    ),
                    size = Size(w, h * 0.55f)
                )
                drawCircle(Color(0xFFFFD27F), radius = w * 0.13f, center = Offset(w * 0.5f, h * 0.55f))
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF2B6070), Color(0xFF08202B)),
                        startY = h * 0.55f,
                        endY = h
                    ),
                    topLeft = Offset(0f, h * 0.55f),
                    size = Size(w, h * 0.45f)
                )
                drawRect(
                    color = Color(0xFFFFD27F).copy(alpha = 0.25f),
                    topLeft = Offset(w * 0.45f, h * 0.55f),
                    size = Size(w * 0.1f, h * 0.3f)
                )
                for (i in 0 until 14) {
                    val y = h * 0.57f + i * h * 0.03f
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(w * 0.08f, y),
                        end = Offset(w * 0.92f, y),
                        strokeWidth = h * 0.004f
                    )
                }
            }
            else -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF1B1F4B), Color(0xFF7B3F8C), Color(0xFFE8795A), Color(0xFFFFC27A)),
                        startY = 0f,
                        endY = h * 0.7f
                    ),
                    size = Size(w, h * 0.7f)
                )
                drawCircle(Color(0xFFFFE3A3), radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.5f))
                ridge(Color(0xFF4A2C5E), h * 0.55f, h * 0.08f, 0.55f, 1f, true)
                ridge(Color(0xFF2D1B45), h * 0.68f, h * 0.07f, 0.45f, 3f, true)
                ridge(Color(0xFF170F2B), h * 0.82f, h * 0.04f, 0.35f, 0.5f, false)
                drawRect(Color(0xFF170F2B), topLeft = Offset(0f, h * 0.9f), size = Size(w, h * 0.1f))
            }
        }
    }
}

/** Фон всего приложения: обои + затемнение, чтобы текст читался. */
@Composable
fun AppBackground(vm: PlayerViewModel) {
    val bg = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize().background(bg)) {
        if (!vm.powerSaver) {
            val w = vm.wallpaper
            if (w.startsWith("preset:")) {
                PresetWallpaper(w.removePrefix("preset:").toIntOrNull() ?: 0)
            } else if (w == "custom") {
                val bmp = rememberCustomWallpaper(vm.wallpaperVersion)
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (w != "none") {
                Box(Modifier.fillMaxSize().background(bg.copy(alpha = vm.wallpaperDim)))
            }
        }
    }
}
