package com.example.offlineplayer

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

data class LrcLine(val timeMs: Long, val text: String)
data class Lyrics(val plain: String, val lines: List<LrcLine>)

/** Ищет субтитры/текст песни: рядом лежащий .lrc и встроенные теги (mp3, m4a, flac, ogg). */
object LyricsLoader {

    suspend fun load(context: Context, track: Track): Lyrics? = withContext(Dispatchers.IO) {
        try {
            loadSync(context, track)
        } catch (e: Exception) {
            null
        }
    }

    private fun loadSync(context: Context, track: Track): Lyrics? {
        var text: String? = null
        val manual = File(context.filesDir, "lyrics_${track.id}.txt")
        if (manual.exists()) text = decodeAuto(manual.readBytes())
        if (text.isNullOrBlank() && track.path.isNotEmpty() && track.path.contains('.')) {
            try {
                val f = File(track.path.substringBeforeLast('.') + ".lrc")
                if (f.exists()) text = f.readText()
            } catch (e: Exception) {
            }
        }
        if (text.isNullOrBlank()) text = readEmbedded(context, track.uri)
        if (text.isNullOrBlank()) return null
        return parse(text)
    }

    /** Текст, который пользователь добавил вручную (файл .lrc или .txt). */
    /** Меняется при каждом изменении своих субтитров, чтобы экран обновился. */
    var rev by mutableIntStateOf(0)
        private set

    suspend fun saveManual(context: Context, trackId: Long, uri: Uri): Boolean {
        val ok = withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(uri)?.use { ins ->
                    File(context.filesDir, "lyrics_$trackId.txt").outputStream().use { out -> ins.copyTo(out) }
                }
                true
            } catch (e: Exception) {
                false
            }
        }
        if (ok) rev += 1
        return ok
    }

    /** Субтитры, написанные пользователем прямо в приложении. */
    suspend fun saveText(context: Context, trackId: Long, text: String): Boolean {
        val ok = withContext(Dispatchers.IO) {
            try {
                File(context.filesDir, "lyrics_$trackId.txt").writeText(text)
                true
            } catch (e: Exception) {
                false
            }
        }
        if (ok) rev += 1
        return ok
    }

    suspend fun deleteManual(context: Context, trackId: Long) {
        withContext(Dispatchers.IO) { File(context.filesDir, "lyrics_$trackId.txt").delete() }
        rev += 1
    }

    suspend fun readManual(context: Context, trackId: Long): String? = withContext(Dispatchers.IO) {
        val f = File(context.filesDir, "lyrics_$trackId.txt")
        if (f.exists()) decodeAuto(f.readBytes()) else null
    }

    /** Текст для окна редактирования: строки со временем возвращаются в формате [мм:сс.xx]. */
    fun toEditable(l: Lyrics): String =
        if (l.lines.isEmpty()) l.plain
        else l.lines.joinToString("\n") {
            "[%02d:%02d.%02d]%s".format(it.timeMs / 60000, (it.timeMs / 1000) % 60, (it.timeMs % 1000) / 10, it.text)
        }

    private fun decodeAuto(b: ByteArray): String {
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(b)).toString().removePrefix("\uFEFF")
        } catch (e: Exception) {
            try { String(b, Charset.forName("windows-1251")) } catch (e2: Exception) { String(b, Charsets.ISO_8859_1) }
        }
    }

    private fun readEmbedded(context: Context, uri: Uri): String? {
        val header = ByteArray(10)
        var kind = ""
        context.contentResolver.openInputStream(uri)?.use { ins ->
            val n = readFully(ins, header)
            if (n < 10) return null
            val tag = String(header, 0, 3, Charsets.ISO_8859_1)
            if (tag == "ID3") return readId3(ins, header)
            if (String(header, 4, 4, Charsets.ISO_8859_1) == "ftyp") {
                kind = "mp4"
            } else {
                val magic = String(header, 0, 4, Charsets.ISO_8859_1)
                if (magic == "fLaC" || magic == "OggS") kind = "vorbis"
            }
        }
        return when (kind) {
            "mp4" -> readMp4(context, uri)
            "vorbis" -> readVorbis(context, uri)
            else -> null
        }
    }

    // ---------- mp3 (ID3v2: USLT) ----------

    private fun readId3(ins: InputStream, header: ByteArray): String? {
        val ver = header[3].toInt() and 0xFF
        val flags = header[5].toInt() and 0xFF
        var remaining = syncsafe(header, 6)
        if (ver in 3..4 && (flags and 0x40) != 0) {
            val ext = ByteArray(4)
            if (readFully(ins, ext) < 4) return null
            val skip = if (ver == 4) syncsafe(ext, 0) - 4 else be32(ext, 0)
            if (skip < 0 || skip > remaining) return null
            skipFully(ins, skip.toLong())
            remaining -= 4 + skip
        }
        val idLen = if (ver == 2) 3 else 4
        val hdrLen = if (ver == 2) 6 else 10
        while (remaining >= hdrLen) {
            val h = ByteArray(hdrLen)
            if (readFully(ins, h) < hdrLen) return null
            remaining -= hdrLen
            if (h[0].toInt() == 0) return null
            val id = String(h, 0, idLen, Charsets.ISO_8859_1)
            val size = when (ver) {
                2 -> ((h[3].toInt() and 0xFF) shl 16) or ((h[4].toInt() and 0xFF) shl 8) or (h[5].toInt() and 0xFF)
                4 -> syncsafe(h, 4)
                else -> be32(h, 4)
            }
            if (size < 0 || size > remaining) return null
            if ((id == "USLT" || id == "ULT") && size < 4_000_000) {
                val data = ByteArray(size)
                if (readFully(ins, data) < size) return null
                val t = decodeUslt(data)
                if (!t.isNullOrBlank()) return t
            } else {
                skipFully(ins, size.toLong())
            }
            remaining -= size
        }
        return null
    }

    private fun decodeUslt(data: ByteArray): String? {
        if (data.size < 5) return null
        val enc = data[0].toInt() and 0xFF
        var i = 4
        if (enc == 1 || enc == 2) {
            while (i + 1 < data.size && !(data[i].toInt() == 0 && data[i + 1].toInt() == 0)) i += 2
            i += 2
        } else {
            while (i < data.size && data[i].toInt() != 0) i++
            i += 1
        }
        if (i >= data.size) return null
        return decodeText(data.copyOfRange(i, data.size), enc)
    }

    private fun decodeText(body: ByteArray, enc: Int): String {
        return when (enc) {
            1 -> String(body, Charsets.UTF_16)
            2 -> String(body, Charsets.UTF_16BE)
            3 -> String(body, Charsets.UTF_8)
            else -> {
                val high = body.any { (it.toInt() and 0xFF) >= 0x80 }
                val cs: Charset = if (high) {
                    try { Charset.forName("windows-1251") } catch (e: Exception) { Charsets.ISO_8859_1 }
                } else Charsets.ISO_8859_1
                String(body, cs)
            }
        }
    }

    // ---------- m4a / mp4 (атом ©lyr) ----------

    private fun readMp4(context: Context, uri: Uri): String? {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            FileInputStream(pfd.fileDescriptor).use { fis ->
                val ch = fis.channel
                val size = ch.size()
                val chunk = 4L * 1024 * 1024
                val regions = if (size <= chunk * 2) listOf(0L to size) else listOf(0L to chunk, (size - chunk) to size)
                for ((from, to) in regions) {
                    val len = (to - from).toInt()
                    val buf = ByteBuffer.allocate(len)
                    ch.position(from)
                    while (buf.hasRemaining()) {
                        if (ch.read(buf) < 0) break
                    }
                    val found = findLyr(buf.array(), buf.position())
                    if (!found.isNullOrBlank()) return found
                }
            }
        }
        return null
    }

    private fun findLyr(arr: ByteArray, n: Int): String? {
        val a9 = 0xA9.toByte()
        var i = 4
        while (i < n - 24) {
            if (arr[i] == a9 && arr[i + 1] == 'l'.code.toByte() && arr[i + 2] == 'y'.code.toByte() && arr[i + 3] == 'r'.code.toByte()) {
                val j = i + 4
                val dataSize = be32(arr, j)
                val type = String(arr, j + 4, 4, Charsets.ISO_8859_1)
                if (type == "data" && dataSize > 16 && j + dataSize <= n) {
                    return String(arr, j + 16, dataSize - 16, Charsets.UTF_8)
                }
            }
            i++
        }
        return null
    }

    // ---------- flac / ogg (Vorbis comment: LYRICS=) ----------

    private fun readVorbis(context: Context, uri: Uri): String? {
        val buf = ByteArray(1024 * 1024)
        var n = 0
        context.contentResolver.openInputStream(uri)?.use { ins ->
            n = readFully(ins, buf)
        }
        if (n <= 0) return null
        val lower = String(buf, 0, n, Charsets.ISO_8859_1).lowercase()
        for (key in listOf("unsyncedlyrics=", "lyrics=")) {
            val idx = lower.indexOf(key)
            if (idx >= 4) {
                val len = (buf[idx - 4].toInt() and 0xFF) or
                    ((buf[idx - 3].toInt() and 0xFF) shl 8) or
                    ((buf[idx - 2].toInt() and 0xFF) shl 16) or
                    ((buf[idx - 1].toInt() and 0xFF) shl 24)
                if (len > key.length && idx - 4 + 4 + len <= n) {
                    val t = String(buf, idx + key.length, len - key.length, Charsets.UTF_8)
                    if (t.isNotBlank()) return t
                }
            }
        }
        return null
    }

    // ---------- разбор текста ----------

    fun parse(raw: String): Lyrics {
        val re = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
        val lines = ArrayList<LrcLine>()
        for (line in raw.lines()) {
            val stamps = re.findAll(line).toList()
            if (stamps.isEmpty()) continue
            val txt = line.substring(stamps.last().range.last + 1).trim()
            for (m in stamps) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ms = if (frac.isEmpty()) 0L else frac.padEnd(3, '0').take(3).toLong()
                lines.add(LrcLine((min * 60 + sec) * 1000 + ms, txt))
            }
        }
        lines.sortBy { it.timeMs }
        return if (lines.size >= 2) {
            Lyrics(lines.joinToString("\n") { it.text }, lines)
        } else {
            Lyrics(raw.trim(), emptyList())
        }
    }

    // ---------- утилиты ----------

    private fun syncsafe(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0x7F) shl 21) or ((b[o + 1].toInt() and 0x7F) shl 14) or
            ((b[o + 2].toInt() and 0x7F) shl 7) or (b[o + 3].toInt() and 0x7F)

    private fun be32(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0xFF) shl 24) or ((b[o + 1].toInt() and 0xFF) shl 16) or
            ((b[o + 2].toInt() and 0xFF) shl 8) or (b[o + 3].toInt() and 0xFF)

    private fun readFully(ins: InputStream, buf: ByteArray): Int {
        var total = 0
        while (total < buf.size) {
            val r = ins.read(buf, total, buf.size - total)
            if (r < 0) break
            total += r
        }
        return total
    }

    private fun skipFully(ins: InputStream, count: Long) {
        var left = count
        while (left > 0) {
            val s = ins.skip(left)
            if (s <= 0) {
                if (ins.read() < 0) return
                left -= 1
            } else {
                left -= s
            }
        }
    }
}
