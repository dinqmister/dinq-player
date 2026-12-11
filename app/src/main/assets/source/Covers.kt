package com.example.offlineplayer

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

/** Обложки: свои (выбранные в приложении) и встроенные в аудиофайлы. */
object Covers {
    private val cache = LruCache<String, ImageBitmap>(160)
    private val misses = HashSet<String>()

    // Не больше двух загрузок одновременно: прокрутка остаётся плавной
    private val loader = Executors.newFixedThreadPool(2).asCoroutineDispatcher()

    /** Меняется, когда пользователь ставит или убирает свою обложку. */
    var rev by mutableIntStateOf(0)
        private set

    fun peek(track: Track, maxPx: Int): ImageBitmap? = cache.get("${track.id}_$maxPx")

    suspend fun get(context: Context, track: Track, maxPx: Int): ImageBitmap? {
        val key = "${track.id}_$maxPx"
        cache.get(key)?.let { return it }
        synchronized(misses) { if (key in misses) return null }
        val bmp = withContext(loader) { load(context, track, maxPx) }
        if (bmp != null) cache.put(key, bmp) else synchronized(misses) { misses.add(key) }
        return bmp
    }

    private fun customFile(ctx: Context, id: Long) = File(File(ctx.filesDir, "covers"), "$id.img")

    fun hasCustom(ctx: Context, id: Long): Boolean = customFile(ctx, id).exists()

    fun saveCustom(ctx: Context, id: Long, uri: Uri): Boolean = try {
        customFile(ctx, id).parentFile?.mkdirs()
        ctx.contentResolver.openInputStream(uri)?.use { ins ->
            customFile(ctx, id).outputStream().use { out -> ins.copyTo(out) }
        }
        true
    } catch (e: Exception) {
        false
    }

    fun saveCustomBitmap(ctx: Context, id: Long, bmp: android.graphics.Bitmap): Boolean =
        CropTools.saveJpeg(bmp, customFile(ctx, id))

    fun removeCustom(ctx: Context, id: Long) {
        customFile(ctx, id).delete()
    }

    /** Сбрасывает сохранённые картинки трека и просит экран обновиться. */
    fun invalidate(id: Long) {
        val prefix = "${id}_"
        for (k in cache.snapshot().keys) {
            if (k.startsWith(prefix)) cache.remove(k)
        }
        synchronized(misses) { misses.removeAll { it.startsWith(prefix) } }
        rev += 1
    }

    private fun sampleFor(w: Int, h: Int, maxPx: Int): Int {
        var sample = 1
        while (w / sample > maxPx * 2 || h / sample > maxPx * 2) sample *= 2
        return sample
    }

    private fun load(context: Context, track: Track, maxPx: Int): ImageBitmap? {
        val custom = customFile(context, track.id)
        if (custom.exists()) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(custom.absolutePath, bounds)
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight, maxPx) }
                val bmp = BitmapFactory.decodeFile(custom.absolutePath, opts)
                if (bmp != null) return bmp.asImageBitmap()
            } catch (e: Exception) {
            }
        }
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, track.uri)
            val bytes = r.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight, maxPx) }
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
        } catch (e: Exception) {
            return null
        } finally {
            try {
                r.release()
            } catch (e: Exception) {
            }
        }
    }
}

@Composable
fun rememberCover(track: Track?, maxPx: Int, enabled: Boolean): ImageBitmap? {
    val ctx = LocalContext.current.applicationContext
    if (track == null || !enabled) return null
    val state = produceState<ImageBitmap?>(Covers.peek(track, maxPx), track.id, maxPx, Covers.rev) {
        value = Covers.get(ctx, track, maxPx)
    }
    return state.value
}

/** Обложка трека или значок ноты, если обложки в файле нет. */
@Composable
fun TrackThumb(
    track: Track?,
    modifier: Modifier,
    covers: Boolean,
    decodePx: Int,
    iconSize: Dp = 24.dp,
    corner: Dp = 12.dp
) {
    val cover = rememberCover(track, decodePx, covers)
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (cover != null) {
            Image(
                bitmap = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AppIcon(Ic.NOTE, tint = MaterialTheme.colorScheme.primary, iconSize = iconSize)
        }
    }
}
