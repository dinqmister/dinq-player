package com.example.offlineplayer

import android.content.ContentUris
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

@Immutable
data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val folder: String,
    val uri: Uri,
    val path: String = "",
    val album: String = "",
    val sizeBytes: Long = 0L,
    val year: Int = 0,
    val dateAddedSec: Long = 0L,
    val fileName: String = ""
)

object Library {

    private val AUDIO_EXT = setOf(
        "mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "oga", "wma", "amr", "mid", "midi", "3gp", "mka", "ape"
    )

    private fun walk(dir: File, depth: Int, out: MutableList<String>) {
        if (depth > 10 || out.size >= 40000) return
        val items = try {
            dir.listFiles()
        } catch (e: Exception) {
            null
        } ?: return
        for (f in items) {
            if (out.size >= 40000) return
            val name = f.name
            if (f.isDirectory) {
                if (name.startsWith(".") || name == "Android") continue
                walk(f, depth + 1, out)
            } else if (name.substringAfterLast('.', "").lowercase() in AUDIO_EXT) {
                out.add(f.absolutePath)
            }
        }
    }

    /**
     * Заново опрашивает память телефона: находит все аудиофайлы и просит систему
     * внести их в базу, чтобы новые файлы сразу попали в список.
     */
    @Suppress("DEPRECATION")
    suspend fun reindex(context: Context) {
        val paths = withContext(Dispatchers.IO) {
            val list = ArrayList<String>()
            walk(Environment.getExternalStorageDirectory(), 0, list)
            list
        }
        if (paths.isEmpty()) return
        withTimeoutOrNull(20_000L) {
            suspendCancellableCoroutine<Unit> { cont ->
                val left = AtomicInteger(paths.size)
                MediaScannerConnection.scanFile(context, paths.toTypedArray(), null) { _, _ ->
                    if (left.decrementAndGet() == 0 && cont.isActive) cont.resume(Unit)
                }
            }
        }
    }

    /** Ищет все аудиофайлы на устройстве через MediaStore (Music, Download и любые другие папки). */
    @Suppress("DEPRECATION")
    fun scan(context: Context): List<Track> {
        val result = ArrayList<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.IS_RINGTONE,
            MediaStore.Audio.Media.IS_NOTIFICATION,
            MediaStore.Audio.Media.IS_ALARM
        )
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val iData = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val iSize = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val iYear = c.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val iAdded = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val iName = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val iRing = c.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_RINGTONE)
            val iNotif = c.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_NOTIFICATION)
            val iAlarm = c.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_ALARM)

            while (c.moveToNext()) {
                if (c.getInt(iRing) != 0 || c.getInt(iNotif) != 0 || c.getInt(iAlarm) != 0) continue
                val duration = c.getLong(iDur)
                if (duration < 10_000) continue // совсем короткие звуки не берём

                val id = c.getLong(iId)
                val artistRaw = c.getString(iArtist)
                val artist = if (artistRaw.isNullOrBlank() || artistRaw == "<unknown>") "Неизвестный исполнитель" else artistRaw
                val albumRaw = c.getString(iAlbum)
                val album = if (albumRaw.isNullOrBlank() || albumRaw == "<unknown>") "" else albumRaw
                val path = c.getString(iData) ?: ""
                val dir = path.substringBeforeLast('/', "")
                val folder = dir.removePrefix("/storage/emulated/0/").ifEmpty { "Другое" }

                result.add(
                    Track(
                        id = id,
                        title = c.getString(iTitle) ?: "Без названия",
                        artist = artist,
                        durationMs = duration,
                        folder = folder,
                        uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                        path = path,
                        album = album,
                        sizeBytes = c.getLong(iSize),
                        year = c.getInt(iYear),
                        dateAddedSec = c.getLong(iAdded),
                        fileName = c.getString(iName) ?: ""
                    )
                )
            }
        }
        return result
    }
}
