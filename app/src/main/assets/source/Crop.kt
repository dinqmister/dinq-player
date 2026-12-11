package com.example.offlineplayer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

object CropTools {

    /** Загружает картинку для кадрирования (с поворотом по EXIF и уменьшением больших фото). */
    fun load(ctx: Context, uri: Uri, maxSide: Int = 2048): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null
            val orient = try {
                ctx.contentResolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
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
            bmp
        } catch (e: Exception) {
            null
        }
    }

    fun crop(src: Bitmap, left: Float, top: Float, w: Float, h: Float, outW: Int, outH: Int): Bitmap {
        val l = left.roundToInt().coerceIn(0, src.width - 1)
        val t = top.roundToInt().coerceIn(0, src.height - 1)
        val cw = w.roundToInt().coerceIn(1, src.width - l)
        val ch = h.roundToInt().coerceIn(1, src.height - t)
        val piece = Bitmap.createBitmap(src, l, t, cw, ch)
        return if (piece.width == outW && piece.height == outH) piece
        else Bitmap.createScaledBitmap(piece, outW.coerceAtLeast(1), outH.coerceAtLeast(1), true)
    }

    fun saveJpeg(bmp: Bitmap, file: File): Boolean = try {
        file.parentFile?.mkdirs()
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        true
    } catch (e: Exception) {
        false
    }
}

private fun frameSize(cw: Float, ch: Float, aspect: Float): Size {
    var w = cw * 0.92f
    var h = w / aspect
    if (h > ch * 0.92f) {
        h = ch * 0.92f
        w = h * aspect
    }
    return Size(w, h)
}

/**
 * Окно кадрирования: картинку можно двигать и увеличивать двумя пальцами,
 * рамка с нужным соотношением сторон показывает, что останется.
 */
@Composable
fun CropDialog(
    source: Uri,
    aspect: Float,
    title: String,
    outLong: Int,
    onResult: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var bmp by remember(source) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(source) { mutableStateOf(false) }
    var zoom by remember(source) { mutableFloatStateOf(1f) }
    var off by remember(source) { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(source) {
        val b = withContext(Dispatchers.IO) { CropTools.load(ctx, source) }
        bmp = b
        failed = b == null
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            Column(Modifier.fillMaxSize()) {
                Text(
                    title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp)
                )
                Box(
                    Modifier.weight(1f).fillMaxWidth().onSizeChanged { canvasSize = it },
                    contentAlignment = Alignment.Center
                ) {
                    val b = bmp
                    if (b == null) {
                        if (failed) Text("Не удалось открыть картинку", color = Color.White) else CircularProgressIndicator()
                    } else {
                        val image = remember(b) { b.asImageBitmap() }
                        Canvas(
                            Modifier.fillMaxSize().pointerInput(b, aspect) {
                                detectTransformGestures { centroid, pan, zoomChange, _ ->
                                    val cw = size.width.toFloat()
                                    val ch = size.height.toFloat()
                                    val f = frameSize(cw, ch, aspect)
                                    val base = maxOf(f.width / b.width, f.height / b.height)
                                    val newZoom = (zoom * zoomChange).coerceIn(1f, 8f)
                                    val zf = newZoom / zoom
                                    val c = centroid - Offset(cw / 2f, ch / 2f)
                                    var o = (off - c) * zf + c + pan
                                    val sc = base * newZoom
                                    val maxX = maxOf(0f, (b.width * sc - f.width) / 2f)
                                    val maxY = maxOf(0f, (b.height * sc - f.height) / 2f)
                                    o = Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
                                    zoom = newZoom
                                    off = o
                                }
                            }
                        ) {
                            val cw = size.width
                            val ch = size.height
                            val f = frameSize(cw, ch, aspect)
                            val base = maxOf(f.width / b.width, f.height / b.height)
                            val sc = base * zoom
                            withTransform({
                                translate(cw / 2f + off.x, ch / 2f + off.y)
                                scale(sc, sc, Offset.Zero)
                            }) {
                                drawImage(image, topLeft = Offset(-b.width / 2f, -b.height / 2f))
                            }
                            val left = (cw - f.width) / 2f
                            val top = (ch - f.height) / 2f
                            val dim = Color.Black.copy(alpha = 0.62f)
                            drawRect(dim, Offset.Zero, Size(cw, top))
                            drawRect(dim, Offset(0f, top + f.height), Size(cw, ch - top - f.height))
                            drawRect(dim, Offset(0f, top), Size(left, f.height))
                            drawRect(dim, Offset(left + f.width, top), Size(cw - left - f.width, f.height))
                            drawRect(Color.White, Offset(left, top), f, style = Stroke(width = 2.dp.toPx()))
                            for (i in 1..2) {
                                val gx = left + f.width * i / 3f
                                val gy = top + f.height * i / 3f
                                drawLine(Color.White.copy(alpha = 0.35f), Offset(gx, top), Offset(gx, top + f.height), 1.dp.toPx())
                                drawLine(Color.White.copy(alpha = 0.35f), Offset(left, gy), Offset(left + f.width, gy), 1.dp.toPx())
                            }
                        }
                    }
                }
                Text(
                    "Двигайте картинку и увеличивайте её двумя пальцами. В рамке останется то, что вы выбрали.",
                    color = Color.White.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
                )
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Отмена") }
                    Button(
                        enabled = bmp != null && !busy,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val b = bmp
                            if (b != null && !busy) {
                                busy = true
                                scope.launch {
                                    val out = withContext(Dispatchers.Default) {
                                        val cw = canvasSize.width.toFloat()
                                        val chh = canvasSize.height.toFloat()
                                        val f = frameSize(cw, chh, aspect)
                                        val base = maxOf(f.width / b.width, f.height / b.height)
                                        val sc = base * zoom
                                        val srcW = f.width / sc
                                        val srcH = f.height / sc
                                        val left = b.width / 2f - srcW / 2f - off.x / sc
                                        val top = b.height / 2f - srcH / 2f - off.y / sc
                                        val outW: Int
                                        val outH: Int
                                        if (aspect >= 1f) {
                                            outW = outLong
                                            outH = (outLong / aspect).roundToInt()
                                        } else {
                                            outH = outLong
                                            outW = (outLong * aspect).roundToInt()
                                        }
                                        CropTools.crop(b, left, top, srcW, srcH, outW, outH)
                                    }
                                    busy = false
                                    onResult(out)
                                }
                            }
                        }
                    ) { Text(if (busy) "Сохраняю…" else "Готово") }
                }
            }
        }
    }
}
