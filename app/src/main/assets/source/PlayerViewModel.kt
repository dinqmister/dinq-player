package com.example.offlineplayer

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class Playlist(val id: Long, val name: String, val trackIds: List<Long>)

enum class OrderMode { SEQUENTIAL, REPEAT_ALL, REPEAT_ONE, SHUFFLE }
enum class ViewMode { LIST, GRID, BIG }

class PlayerViewModel(app: Application) : AndroidViewModel(app) {

    companion object {
        /** Служебный id плейлиста «Избранное» */
        const val FAV_ID = 0L
    }

    private val prefs = app.getSharedPreferences("player", Context.MODE_PRIVATE)

    // ---- библиотека ----
    var tracks by mutableStateOf<List<Track>>(emptyList())
        private set
    var scanned by mutableStateOf(false)
        private set
    var excluded by mutableStateOf(loadExcluded())
        private set

    // ---- флаги ----
    var welcomed by mutableStateOf(prefs.getBoolean("welcomed", false))
        private set
    var triaged by mutableStateOf(prefs.getBoolean("triaged", false))
        private set
    var tutorialSeen by mutableStateOf(prefs.getBoolean("tutorial", false))
        private set

    // ---- оформление и профиль ----
    var themeIndex by mutableIntStateOf(prefs.getInt("theme", 0))
        private set
    var customColor by mutableIntStateOf(prefs.getInt("ccolor", 0xFF4FC3F7.toInt()))
        private set
    var customDark by mutableStateOf(prefs.getBoolean("cdark", true))
        private set
    var wallpaper by mutableStateOf(prefs.getString("wallpaper", "preset:0") ?: "preset:0")
        private set
    var wallpaperVersion by mutableIntStateOf(0)
        private set
    var wallpaperDim by mutableFloatStateOf(prefs.getFloat("dim", 0.62f))
        private set
    var username by mutableStateOf(prefs.getString("username", "") ?: "")
        private set
    var avatar by mutableStateOf(prefs.getString("avatar", "preset:0") ?: "preset:0")
        private set
    var avatarVersion by mutableIntStateOf(0)
        private set
    var profileLocked by mutableStateOf(prefs.getBoolean("plock", false))
        private set
    var notificationText by mutableStateOf(prefs.getString("notif", "") ?: "")
        private set
    var powerSaver by mutableStateOf(prefs.getBoolean("power", false))
        private set
    var viewMode by mutableStateOf(
        try {
            ViewMode.valueOf(prefs.getString("view", "LIST") ?: "LIST")
        } catch (e: Exception) {
            ViewMode.LIST
        }
    )
        private set

    // ---- плейлисты ----
    var playlists by mutableStateOf(loadPlaylists())
        private set

    // ---- воспроизведение ----
    var currentId by mutableStateOf<Long?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var queueLabel by mutableStateOf("")
        private set
    var playerOpen by mutableStateOf(false)
        private set
    var playerMinimized by mutableStateOf(false)
        private set
    var showLyrics by mutableStateOf(false)
    var settingsTarget by mutableStateOf<String?>(null)
        private set

    // ---- настройки списка ----
    var swipeDiscard by mutableStateOf(prefs.getBoolean("swipe", true))
        private set
    var discardedMode by mutableStateOf(prefs.getString("dmode", "pager") ?: "pager")
        private set
    var showNewDialog by mutableStateOf(prefs.getBoolean("newdlg", true))
        private set
    var sortMode by mutableStateOf(prefs.getString("sort", "title") ?: "title")
        private set
    var customOrder by mutableStateOf(loadOrder())
        private set
    var titleOv by mutableStateOf(loadMap("titles"))
        private set
    var artistOv by mutableStateOf(loadMap("artists"))
        private set

    // ---- обновление списка ----
    var refreshing by mutableStateOf(false)
        private set
    var refreshMessage by mutableStateOf<String?>(null)
        private set
    var newFound by mutableStateOf<List<Track>>(emptyList())
        private set
    private var known: Set<Long> = loadKnown()
    private var knownInit: Boolean = prefs.getBoolean("known_init", false)

    var whatsNewSeen by mutableStateOf(prefs.getString("seen_version", "") == APP_VERSION)
        private set

    /** Все треки с учётом своих названий. Списки ниже кэшируются и не пересчитываются зря. */
    val allTracks: List<Track> by derivedStateOf {
        if (titleOv.isEmpty() && artistOv.isEmpty()) tracks
        else tracks.map { t ->
            val ti = titleOv[t.id]
            val ar = artistOv[t.id]
            if (ti == null && ar == null) t else t.copy(title = ti ?: t.title, artist = ar ?: t.artist)
        }
    }
    val trackById: Map<Long, Track> by derivedStateOf { allTracks.associateBy { it.id } }
    val active: List<Track> by derivedStateOf { sortTracks(allTracks.filter { it.id !in excluded }) }
    val discarded: List<Track> by derivedStateOf { allTracks.filter { it.id in excluded } }
    val currentTrack: Track? by derivedStateOf { currentId?.let { trackById[it] } }
    val favoriteIds: Set<Long> by derivedStateOf {
        playlists.firstOrNull { it.id == FAV_ID }?.trackIds?.toSet() ?: emptySet()
    }
    val orderMode: OrderMode
        get() = when {
            shuffle -> OrderMode.SHUFFLE
            repeatMode == Player.REPEAT_MODE_ONE -> OrderMode.REPEAT_ONE
            repeatMode == Player.REPEAT_MODE_ALL -> OrderMode.REPEAT_ALL
            else -> OrderMode.SEQUENTIAL
        }

    private var controller: MediaController? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            this@PlayerViewModel.isPlaying = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            currentId = mediaItem?.mediaId?.toLongOrNull()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            this@PlayerViewModel.repeatMode = repeatMode
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            this@PlayerViewModel.shuffle = shuffleModeEnabled
        }
    }

    init {
        val ctx = getApplication<Application>()
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener({
            val c = future.get()
            controller = c
            c.addListener(listener)
            sync()
        }, ContextCompat.getMainExecutor(ctx))
    }

    private fun sync() {
        val c = controller ?: return
        isPlaying = c.isPlaying
        currentId = c.currentMediaItem?.mediaId?.toLongOrNull()
        repeatMode = c.repeatMode
        shuffle = c.shuffleModeEnabled
    }

    // ---------- хранилище ----------

    private fun loadExcluded(): Set<Long> =
        (prefs.getStringSet("excluded", emptySet()) ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet()

    private fun loadOrder(): List<Long> =
        (prefs.getString("order", "") ?: "").split(",").mapNotNull { it.toLongOrNull() }

    private fun loadKnown(): Set<Long> =
        (prefs.getStringSet("known", emptySet()) ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet()

    private fun loadMap(key: String): Map<Long, String> = try {
        val o = JSONObject(prefs.getString(key, "{}") ?: "{}")
        val m = HashMap<Long, String>()
        for (k in o.keys()) m[k.toLong()] = o.getString(k)
        m
    } catch (e: Exception) {
        emptyMap()
    }

    private fun saveMap(key: String, map: Map<Long, String>) {
        val o = JSONObject()
        for ((k, v) in map) o.put(k.toString(), v)
        prefs.edit().putString(key, o.toString()).apply()
    }

    private fun saveExcluded() {
        prefs.edit().putStringSet("excluded", excluded.map { it.toString() }.toSet()).apply()
    }

    private fun loadPlaylists(): List<Playlist> {
        val list: List<Playlist> = try {
            val arr = JSONArray(prefs.getString("playlists", "[]") ?: "[]")
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val ids = o.getJSONArray("t")
                Playlist(o.getLong("id"), o.getString("n"), (0 until ids.length()).map { ids.getLong(it) })
            }
        } catch (e: Exception) {
            emptyList()
        }
        return if (list.any { it.id == FAV_ID }) list
        else listOf(Playlist(FAV_ID, "Избранное", emptyList())) + list
    }

    private fun savePlaylists() {
        val arr = JSONArray()
        playlists.forEach { p ->
            val ids = JSONArray()
            p.trackIds.forEach { ids.put(it) }
            arr.put(JSONObject().put("id", p.id).put("n", p.name).put("t", ids))
        }
        prefs.edit().putString("playlists", arr.toString()).apply()
    }

    // ---------- флаги ----------

    fun setWelcomed() {
        welcomed = true
        prefs.edit().putBoolean("welcomed", true).apply()
    }

    fun markTriaged() {
        triaged = true
        prefs.edit().putBoolean("triaged", true).apply()
    }

    fun markTutorialSeen() {
        tutorialSeen = true
        prefs.edit().putBoolean("tutorial", true).apply()
    }

    fun resetTutorial() {
        tutorialSeen = false
        prefs.edit().putBoolean("tutorial", false).apply()
    }

    // ---------- оформление ----------

    fun setTheme(index: Int) {
        themeIndex = index
        prefs.edit().putInt("theme", index).apply()
    }

    fun updateCustomColor(r: Int, g: Int, b: Int) {
        customColor = AndroidColor.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
        themeIndex = -1
        prefs.edit().putInt("ccolor", customColor).putInt("theme", -1).apply()
    }

    fun updateCustomDark(dark: Boolean) {
        customDark = dark
        themeIndex = -1
        prefs.edit().putBoolean("cdark", dark).putInt("theme", -1).apply()
    }

    fun chooseWallpaper(value: String) {
        wallpaper = value
        prefs.edit().putString("wallpaper", value).apply()
    }

    fun importWallpaper(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { WallpaperStore.save(getApplication(), uri) }
            if (ok) {
                wallpaperVersion += 1
                chooseWallpaper("custom")
            }
        }
    }

    fun updateDim(value: Float) {
        wallpaperDim = value
        prefs.edit().putFloat("dim", value).apply()
    }

    fun updateUsername(name: String) {
        username = name
        prefs.edit().putString("username", name).apply()
    }

    fun chooseAvatar(value: String) {
        avatar = value
        prefs.edit().putString("avatar", value).apply()
    }

    fun importAvatar(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { AvatarStore.save(getApplication(), uri) }
            if (ok) {
                avatarVersion += 1
                chooseAvatar("custom")
            }
        }
    }

    fun updateProfileLock(on: Boolean) {
        profileLocked = on
        prefs.edit().putBoolean("plock", on).apply()
    }

    /** Имя для приветствия. Пусто, если профиль заблокирован. */
    val greetingName: String get() = if (profileLocked) "" else username

    fun setAvatarBitmap(bmp: Bitmap) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { AvatarStore.saveBitmap(getApplication(), bmp) }
            if (ok) {
                avatarVersion += 1
                chooseAvatar("custom")
            }
        }
    }

    fun setWallpaperBitmap(bmp: Bitmap) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { WallpaperStore.saveBitmap(getApplication(), bmp) }
            if (ok) {
                wallpaperVersion += 1
                chooseWallpaper("custom")
            }
        }
    }

    fun setCoverBitmap(id: Long, bmp: Bitmap) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { Covers.saveCustomBitmap(getApplication(), id, bmp) }
            if (ok) Covers.invalidate(id)
        }
    }

    fun chooseView(mode: ViewMode) {
        viewMode = mode
        prefs.edit().putString("view", mode.name).apply()
    }

    fun updateNotificationText(text: String) {
        notificationText = text
        prefs.edit().putString("notif", text).apply()
        refreshQueueMetadata()
    }

    fun enablePowerSaver(on: Boolean) {
        powerSaver = on
        prefs.edit().putBoolean("power", on).apply()
    }

    /** В режиме экономии при сворачивании приложения музыка останавливается. */
    fun stopBackground() {
        controller?.let {
            it.pause()
            it.stop()
        }
    }

    /** Обновляет название и текст в уведомлении у треков, которые уже стоят в очереди. */
    private fun refreshQueueMetadata() {
        val c = controller ?: return
        val map = trackById
        for (i in 0 until c.mediaItemCount) {
            val t = map[c.getMediaItemAt(i).mediaId.toLongOrNull()] ?: continue
            c.replaceMediaItem(i, t.toMediaItem())
        }
    }

    // ---------- библиотека ----------

    /** Первичная загрузка списка (тихо, без окон). */
    fun scan() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { Library.scan(getApplication()) }
            tracks = list
            scanned = true
            if (!knownInit) rememberKnown(list.map { it.id })
        }
    }

    private fun rememberKnown(ids: Collection<Long>) {
        known = known + ids
        knownInit = true
        prefs.edit()
            .putStringSet("known", known.map { it.toString() }.toSet())
            .putBoolean("known_init", true)
            .apply()
    }

    /** Кнопка «Обновить»: заново опрашивает все аудиофайлы и ищет новые. */
    fun refresh() {
        if (refreshing) return
        refreshing = true
        viewModelScope.launch {
            try {
                Library.reindex(getApplication())
                val list = withContext(Dispatchers.IO) { Library.scan(getApplication()) }
                tracks = list
                val fresh = list.filter { it.id !in known && it.id !in excluded }
                if (fresh.isEmpty()) {
                    refreshMessage = "Новых файлов не найдено. Всего треков: ${list.size}"
                } else if (showNewDialog) {
                    newFound = fresh
                } else {
                    rememberKnown(fresh.map { it.id })
                    refreshMessage = "Найдено новых файлов: ${fresh.size}"
                }
            } finally {
                refreshing = false
            }
        }
    }

    /** Закрытие окна новых файлов: отмеченные уходят в «Отсеянные», остальные остаются. */
    fun acceptNew(excludeIds: Set<Long>) {
        val fresh = newFound
        if (excludeIds.isNotEmpty()) exclude(excludeIds)
        rememberKnown(fresh.map { it.id })
        newFound = emptyList()
        refreshMessage = if (excludeIds.isEmpty()) "Добавлено новых треков: ${fresh.size}"
        else "Добавлено: ${fresh.size - excludeIds.size}, отсеяно: ${excludeIds.size}"
    }

    fun consumeMessage() {
        refreshMessage = null
    }

    fun markWhatsNewSeen() {
        whatsNewSeen = true
        prefs.edit().putString("seen_version", APP_VERSION).apply()
    }

    // ---------- настройки списка ----------

    fun updateSwipeDiscard(on: Boolean) {
        swipeDiscard = on
        prefs.edit().putBoolean("swipe", on).apply()
    }

    fun chooseDiscardedMode(mode: String) {
        discardedMode = mode
        prefs.edit().putString("dmode", mode).apply()
    }

    fun updateShowNewDialog(on: Boolean) {
        showNewDialog = on
        prefs.edit().putBoolean("newdlg", on).apply()
    }

    private fun sortTracks(list: List<Track>): List<Track> = when (sortMode) {
        "artist" -> list.sortedWith(compareBy<Track>({ it.artist.lowercase() }, { it.title.lowercase() }))
        "new" -> list.sortedByDescending { it.dateAddedSec }
        "long" -> list.sortedByDescending { it.durationMs }
        "custom" -> {
            val idx = customOrder.withIndex().associate { it.value to it.index }
            list.sortedWith(compareBy<Track>({ idx[it.id] ?: Int.MAX_VALUE }, { it.title.lowercase() }))
        }
        else -> list.sortedBy { it.title.lowercase() }
    }

    private fun saveOrder() {
        prefs.edit().putString("sort", sortMode).putString("order", customOrder.joinToString(",")).apply()
    }

    fun chooseSort(mode: String) {
        if (mode == "custom" && customOrder.isEmpty()) customOrder = active.map { it.id }
        sortMode = mode
        saveOrder()
    }

    /** Открытие редактора порядка: текущий порядок становится «моим». */
    fun startCustomOrder() {
        if (sortMode != "custom" || customOrder.isEmpty()) {
            customOrder = active.map { it.id }
            sortMode = "custom"
            saveOrder()
        }
    }

    private fun applyOrder(ids: List<Long>) {
        customOrder = ids + customOrder.filter { it !in ids }
        sortMode = "custom"
        saveOrder()
    }

    fun moveTrack(id: Long, delta: Int) {
        val ids = active.map { it.id }.toMutableList()
        val i = ids.indexOf(id)
        val j = i + delta
        if (i < 0 || j < 0 || j >= ids.size) return
        ids.removeAt(i)
        ids.add(j, id)
        applyOrder(ids)
    }

    fun moveTrackToTop(id: Long) {
        val ids = active.map { it.id }.toMutableList()
        if (ids.remove(id)) {
            ids.add(0, id)
            applyOrder(ids)
        }
    }

    // ---------- редактирование трека ----------

    fun rawTrack(id: Long): Track? = tracks.firstOrNull { it.id == id }

    fun renameTrack(id: Long, title: String, artist: String) {
        val raw = rawTrack(id) ?: return
        val t = title.trim()
        val a = artist.trim()
        titleOv = if (t.isEmpty() || t == raw.title) titleOv - id else titleOv + (id to t)
        artistOv = if (a.isEmpty() || a == raw.artist) artistOv - id else artistOv + (id to a)
        saveMap("titles", titleOv)
        saveMap("artists", artistOv)
        refreshQueueMetadata()
    }

    fun setCustomCover(id: Long, uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { Covers.saveCustom(getApplication(), id, uri) }
            if (ok) Covers.invalidate(id)
        }
    }

    fun removeCustomCover(id: Long) {
        Covers.removeCustom(getApplication(), id)
        Covers.invalidate(id)
    }

    fun exclude(ids: Set<Long>) {
        excluded = excluded + ids
        saveExcluded()
        controller?.let { c ->
            for (i in c.mediaItemCount - 1 downTo 0) {
                val id = c.getMediaItemAt(i).mediaId.toLongOrNull()
                if (id != null && id in ids) c.removeMediaItem(i)
            }
        }
        sync()
    }

    fun restore(id: Long) {
        excluded = excluded - id
        saveExcluded()
    }

    // ---------- плейлисты и избранное ----------

    fun savePlaylist(id: Long?, name: String, ids: List<Long>) {
        val clean = if (id == FAV_ID) "Избранное" else name.trim().ifEmpty { "Плейлист ${playlists.size + 1}" }
        playlists = if (id == null) {
            playlists + Playlist(System.currentTimeMillis(), clean, ids)
        } else {
            playlists.map { if (it.id == id) it.copy(name = clean, trackIds = ids) else it }
        }
        savePlaylists()
    }

    fun deletePlaylist(id: Long) {
        if (id == FAV_ID) return
        playlists = playlists.filter { it.id != id }
        savePlaylists()
    }

    fun toggleFavorite(trackId: Long) {
        val fav = playlists.firstOrNull { it.id == FAV_ID } ?: Playlist(FAV_ID, "Избранное", emptyList())
        val ids = if (trackId in fav.trackIds) fav.trackIds - trackId else fav.trackIds + trackId
        playlists = if (playlists.any { it.id == FAV_ID }) {
            playlists.map { if (it.id == FAV_ID) it.copy(trackIds = ids) else it }
        } else {
            listOf(fav.copy(trackIds = ids)) + playlists
        }
        savePlaylists()
    }

    /** Треки плейлиста. Отсеянные в плейлистах не играют. */
    fun playlistTracks(p: Playlist): List<Track> =
        p.trackIds.mapNotNull { trackById[it] }.filter { it.id !in excluded }

    /** Сдвигает трек в плейлисте вверх или вниз относительно соседнего видимого трека. */
    fun movePlaylistTrack(playlistId: Long, trackId: Long, delta: Int) {
        val p = playlists.firstOrNull { it.id == playlistId } ?: return
        val visible = playlistTracks(p).map { it.id }
        val vi = visible.indexOf(trackId)
        val vj = vi + delta
        if (vi < 0 || vj < 0 || vj >= visible.size) return
        val other = visible[vj]
        val ids = p.trackIds.toMutableList()
        val a = ids.indexOf(trackId)
        val b = ids.indexOf(other)
        if (a < 0 || b < 0) return
        ids[a] = other
        ids[b] = trackId
        playlists = playlists.map { if (it.id == playlistId) it.copy(trackIds = ids) else it }
        savePlaylists()
    }

    // ---------- воспроизведение ----------

    private fun Track.toMediaItem(): MediaItem =
        MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(notificationText.ifBlank { artist })
                    .build()
            )
            .build()

    fun playQueue(list: List<Track>, index: Int, label: String, shuffle: Boolean? = null, repeat: Int? = null) {
        val c = controller ?: return
        if (list.isEmpty()) return
        if (shuffle != null) c.shuffleModeEnabled = shuffle
        if (repeat != null) c.repeatMode = repeat
        c.setMediaItems(list.map { it.toMediaItem() }, index.coerceIn(0, list.lastIndex), 0L)
        c.prepare()
        c.play()
        queueLabel = label
        // Если плеер свернули — он остаётся свёрнутым, пока его сами не развернут
        if (!playerMinimized) playerOpen = true
    }

    /** Крестик: трек закрывается, ничего не играет, уведомление пропадает. */
    fun closePlayer() {
        controller?.let {
            it.stop()
            it.clearMediaItems()
        }
        currentId = null
        isPlaying = false
        positionMs = 0L
        durationMs = 0L
        queueLabel = ""
        showLyrics = false
        playerOpen = false
        playerMinimized = false
    }

    fun requestSettings(page: String) {
        settingsTarget = page
    }

    fun consumeSettingsTarget() {
        settingsTarget = null
    }

    fun minimizePlayer() {
        playerOpen = false
        playerMinimized = true
    }

    fun expandPlayer() {
        playerOpen = true
        playerMinimized = false
    }

    fun togglePlay() {
        val c = controller ?: return
        when {
            c.isPlaying -> c.pause()
            c.mediaItemCount == 0 -> playQueue(active, 0, "Музыка")
            else -> {
                if (c.playbackState == Player.STATE_IDLE) c.prepare()
                c.play()
            }
        }
    }

    fun next() { controller?.seekToNext() }
    fun previous() { controller?.seekToPrevious() }
    /** Перемотка работает и на паузе, и когда музыка остановлена. */
    fun seekTo(ms: Long) {
        val c = controller ?: return
        if (c.playbackState == Player.STATE_IDLE && c.mediaItemCount > 0) c.prepare()
        c.seekTo(ms)
        positionMs = ms
    }

    fun chooseOrder(mode: OrderMode) {
        val c = controller ?: return
        when (mode) {
            OrderMode.SEQUENTIAL -> {
                c.shuffleModeEnabled = false
                c.repeatMode = Player.REPEAT_MODE_OFF
            }
            OrderMode.REPEAT_ALL -> {
                c.shuffleModeEnabled = false
                c.repeatMode = Player.REPEAT_MODE_ALL
            }
            OrderMode.REPEAT_ONE -> {
                c.shuffleModeEnabled = false
                c.repeatMode = Player.REPEAT_MODE_ONE
            }
            OrderMode.SHUFFLE -> {
                c.shuffleModeEnabled = true
                c.repeatMode = Player.REPEAT_MODE_ALL
            }
        }
    }

    fun tick() {
        val c = controller ?: return
        positionMs = c.currentPosition.coerceAtLeast(0L)
        durationMs = if (c.duration > 0) c.duration else (currentTrack?.durationMs ?: 0L)
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controller?.release()
        controller = null
        super.onCleared()
    }
}
