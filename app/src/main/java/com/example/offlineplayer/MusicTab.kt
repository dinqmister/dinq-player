package com.example.offlineplayer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// ---------- Оболочка: вкладки + мини-плеер + большой плеер ----------

@Composable
fun MainShell(vm: PlayerViewModel, onTriage: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val scheme = MaterialTheme.colorScheme
    val fast = vm.powerSaver

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                Crossfade(targetState = tab, animationSpec = tween(if (fast) 0 else 200), label = "tabs") { t ->
                    when (t) {
                        0 -> MusicTab(vm, onTriage, onOpenProfile = {
                            vm.requestSettings("profile")
                            tab = 2
                        })
                        1 -> PlaylistsTab(vm)
                        else -> SettingsTab(vm)
                    }
                }
            }
            AnimatedVisibility(
                visible = !vm.playerOpen && vm.currentTrack != null,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut()
            ) {
                MiniPlayer(vm)
            }
            NavigationBar(containerColor = scheme.surface.copy(alpha = 0.94f)) {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { AppIcon(Ic.NOTE) },
                    label = { Text("Музыка") }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { AppIcon(Ic.LIST) },
                    label = { Text("Плейлисты") }
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { AppIcon(Ic.GEAR) },
                    label = { Text("Настройки") }
                )
            }
        }

        AnimatedVisibility(
            visible = vm.playerOpen && vm.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            FullPlayer(vm)
        }
    }
}

// ---------- Вкладка «Музыка» ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicTab(vm: PlayerViewModel, onTriage: () -> Unit, onOpenProfile: () -> Unit) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<Track?>(null) }
    var orderEditor by remember { mutableStateOf(false) }

    val discard = { t: Track ->
        vm.exclude(setOf(t.id))
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(
                message = "Отсеян: ${t.title}",
                actionLabel = "Отменить",
                duration = SnackbarDuration.Short
            )
            if (r == SnackbarResult.ActionPerformed) vm.restore(t.id)
        }
        Unit
    }

    // сообщения после нажатия «Обновить»
    val msg = vm.refreshMessage
    LaunchedEffect(msg) {
        if (msg != null) {
            vm.consumeMessage()
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(msg, duration = SnackbarDuration.Short)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (vm.discardedMode == "pager") {
            val pager = rememberPagerState(pageCount = { 2 })
            BackHandler(enabled = pager.currentPage == 1) {
                scope.launch { pager.animateScrollToPage(0) }
            }
            VerticalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                if (page == 0) {
                    LibraryPage(
                        vm = vm,
                        onTriage = onTriage,
                        onOpenProfile = onOpenProfile,
                        onDiscard = discard,
                        onEdit = { editing = it },
                        onOrderEditor = { orderEditor = true },
                        inlineDiscarded = false,
                        showHint = true,
                        onOpenDiscarded = { scope.launch { pager.animateScrollToPage(1) } }
                    )
                } else {
                    DiscardedPage(vm = vm, onBack = { scope.launch { pager.animateScrollToPage(0) } })
                }
            }
        } else {
            LibraryPage(
                vm = vm,
                onTriage = onTriage,
                onOpenProfile = onOpenProfile,
                onDiscard = discard,
                onEdit = { editing = it },
                onOrderEditor = { orderEditor = true },
                inlineDiscarded = vm.discardedMode == "inline",
                showHint = false,
                onOpenDiscarded = {}
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
        if (orderEditor) OrderEditorScreen(vm) { orderEditor = false }
    }

    editing?.let { t -> TrackEditDialog(vm, t) { editing = null } }

    if (!vm.whatsNewSeen) {
        WhatsNewDialog { vm.markWhatsNewSeen() }
    } else if (!vm.tutorialSeen) {
        TutorialDialog { vm.markTutorialSeen() }
    }
}

// ---------- Свайп вправо для отсева: нужно потянуть далеко ----------

@Composable
fun SwipeToDiscard(
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val discardNow by rememberUpdatedState(onDiscard)
    var dx by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var widthPx by remember { mutableIntStateOf(1) }
    val shown by animateFloatAsState(if (dragging) dx else 0f, label = "swipe")
    val armed = dx > widthPx * 0.55f
    val scheme = MaterialTheme.colorScheme

    Box(modifier.fillMaxWidth().onSizeChanged { widthPx = it.width }) {
        if (dragging && dx > 0f) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (armed) scheme.error else scheme.errorContainer.copy(alpha = 0.6f))
                    .padding(start = 20.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    if (armed) "Отпустите — отсеять" else "Тяните дальше",
                    color = if (armed) scheme.onError else scheme.onErrorContainer
                )
            }
        }
        Box(
            Modifier
                .offset { IntOffset(shown.roundToInt(), 0) }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragging = true
                            dx = 0f
                        },
                        onDragEnd = {
                            if (dx > widthPx * 0.55f) discardNow()
                            dragging = false
                        },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, delta ->
                            change.consume()
                            dx = (dx + delta * 0.8f).coerceAtLeast(0f)
                        }
                    )
                }
        ) { content() }
    }
}

// ---------- Элементы списка ----------

private fun cardColor(isCurrent: Boolean, scheme: androidx.compose.material3.ColorScheme): Color =
    if (isCurrent) scheme.primaryContainer.copy(alpha = 0.88f) else scheme.surface.copy(alpha = 0.80f)

@Composable
private fun HeartButton(fav: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        AppIcon(
            if (fav) Ic.HEART else Ic.HEART_OUTLINE,
            tint = if (fav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListRow(
    t: Track,
    isCurrent: Boolean,
    fav: Boolean,
    covers: Boolean,
    onClick: () -> Unit,
    onLong: () -> Unit,
    onFav: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), color = cardColor(isCurrent, scheme), modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.combinedClickable(onClick = onClick, onLongClick = onLong).padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackThumb(t, Modifier.size(50.dp), covers, 100, 24.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    t.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = if (isCurrent) scheme.primary else scheme.onSurface
                )
                Text(
                    "${t.artist} • ${fmt(t.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HeartButton(fav, onFav)
        }
    }
}

private fun fmtSize(b: Long): String =
    if (b >= 1024L * 1024L) "%.1f МБ".format(b / 1048576.0) else "%d КБ".format(b / 1024)

private fun fmtDate(sec: Long): String =
    if (sec <= 0) "—" else SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(sec * 1000))

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Text(
            label,
            modifier = Modifier.width(104.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BigRow(
    t: Track,
    isCurrent: Boolean,
    fav: Boolean,
    covers: Boolean,
    onClick: () -> Unit,
    onLong: () -> Unit,
    onFav: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val ext = t.fileName.substringAfterLast('.', "").uppercase().ifEmpty { "—" }
    val kbps = if (t.durationMs > 0 && t.sizeBytes > 0) t.sizeBytes * 8 / t.durationMs else 0L
    Surface(shape = RoundedCornerShape(20.dp), color = cardColor(isCurrent, scheme), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.combinedClickable(onClick = onClick, onLongClick = onLong).padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                TrackThumb(t, Modifier.size(84.dp), covers, 200, 36.dp, 20.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        t.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isCurrent) scheme.primary else scheme.onSurface
                    )
                    Text(
                        t.artist,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (t.album.isNotEmpty()) {
                        Text(
                            t.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HeartButton(fav, onFav)
            }
            Spacer(Modifier.height(8.dp))
            InfoLine("Длительность", fmt(t.durationMs))
            InfoLine("Размер", fmtSize(t.sizeBytes))
            InfoLine("Формат", if (kbps > 0) "$ext • ≈ $kbps кбит/с" else ext)
            if (t.year > 0) InfoLine("Год", t.year.toString())
            InfoLine("Добавлен", fmtDate(t.dateAddedSec))
            InfoLine("Папка", t.folder)
            InfoLine("Файл", t.fileName.ifEmpty { "—" })
        }
    }
}

@Composable
fun GridCell(
    t: Track,
    isCurrent: Boolean,
    fav: Boolean,
    covers: Boolean,
    onClick: () -> Unit,
    onLong: () -> Unit,
    onFav: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .padding(6.dp)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onClick() }, onLongPress = { onLong() })
            }
    ) {
        Box {
            TrackThumb(t, Modifier.fillMaxWidth().aspectRatio(1f), covers, 400, 56.dp, 18.dp)
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.40f))
                    .clickable(onClick = onFav),
                contentAlignment = Alignment.Center
            ) {
                AppIcon(
                    if (fav) Ic.HEART else Ic.HEART_OUTLINE,
                    tint = if (fav) Color(0xFFFF5A7A) else Color.White,
                    iconSize = 18.dp
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            t.title,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
            color = if (isCurrent) scheme.primary else scheme.onSurface,
            fontSize = 14.sp
        )
        Text(
            t.artist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant
        )
    }
}

// ---------- Поиск по любому признаку ----------

/** Каждое слово запроса должно найтись в названии, исполнителе, альбоме, имени файла, формате, папке или году. */
private fun matchesQuery(t: Track, q: String): Boolean {
    val tokens = q.lowercase().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return true
    val ext = t.fileName.substringAfterLast('.', "").lowercase()
    val hay = listOf(t.title, t.artist, t.album, t.fileName, t.folder, ext, if (t.year > 0) t.year.toString() else "")
        .joinToString("\n") { it.lowercase() }
    return tokens.all { tok -> hay.contains(tok.removePrefix(".")) }
}

// ---------- Страница библиотеки ----------

@Composable
private fun SortItem(vm: PlayerViewModel, label: String, mode: String, onDone: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        trailingIcon = { if (vm.sortMode == mode) AppIcon(Ic.CHECK, tint = MaterialTheme.colorScheme.primary) },
        onClick = {
            vm.chooseSort(mode)
            onDone()
        }
    )
}

@Composable
fun DiscardedRow(t: Track, covers: Boolean, onClick: () -> Unit, onRestore: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.surface.copy(alpha = 0.72f),
        modifier = modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Row(
            Modifier.clickable(onClick = onClick).padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackThumb(t, Modifier.size(42.dp), covers, 90, 20.dp, 12.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurfaceVariant)
                Text(
                    t.folder,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onRestore) { Text("Вернуть") }
        }
    }
}

@Composable
private fun InlineDiscardedHeader(count: Int) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp)) {
        Text("Отсеянные ($count)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Эти треки сами не играют. Нажмите на трек и выберите порядок воспроизведения.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryPage(
    vm: PlayerViewModel,
    onTriage: () -> Unit,
    onOpenProfile: () -> Unit,
    onDiscard: (Track) -> Unit,
    onEdit: (Track) -> Unit,
    onOrderEditor: () -> Unit,
    inlineDiscarded: Boolean,
    showHint: Boolean,
    onOpenDiscarded: () -> Unit
) {
    val allActive = vm.active
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val searching = query.isNotBlank()
    val active = remember(allActive, query) {
        if (query.isBlank()) allActive else allActive.filter { matchesQuery(it, query) }
    }
    val discarded = if (!inlineDiscarded) emptyList()
    else if (!searching) vm.discarded
    else vm.discarded.filter { matchesQuery(it, query) }
    val favs = vm.favoriteIds
    val covers = !vm.powerSaver
    val scheme = MaterialTheme.colorScheme
    var viewMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var discardedTrack by remember { mutableStateOf<Track?>(null) }

    val play = { t: Track ->
        val list = if (searching) active else vm.active
        vm.playQueue(list, list.indexOfFirst { it.id == t.id }, if (searching) "Поиск" else "Музыка")
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(CircleShape).clickable(onClick = onOpenProfile)) {
                Avatar(vm.avatar, vm.avatarVersion, Modifier.size(54.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                if (vm.greetingName.isNotBlank()) {
                    Text("Привет, ${vm.greetingName}!", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                }
                Text("Моя музыка", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    if (searching) "Найдено: ${active.size} из ${allActive.size}" else "Треков: ${active.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
            IconButton(onClick = {
                if (searchOpen) {
                    searchOpen = false
                    query = ""
                } else {
                    searchOpen = true
                }
            }) {
                AppIcon(Ic.SEARCH, tint = if (searchOpen) scheme.primary else scheme.onSurface, iconSize = 26.dp)
            }
        }
        if (searchOpen) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Название, исполнитель, формат…") },
                leadingIcon = { AppIcon(Ic.SEARCH, iconSize = 20.dp) },
                trailingIcon = {
                    IconButton(onClick = {
                        if (query.isNotEmpty()) query = "" else searchOpen = false
                    }) { AppIcon(Ic.CLOSE, iconSize = 20.dp) }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).focusRequester(focus)
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                TextButton(onClick = { viewMenu = true }) {
                    AppIcon(
                        when (vm.viewMode) {
                            ViewMode.LIST -> Ic.LIST
                            ViewMode.GRID -> Ic.GRID
                            ViewMode.BIG -> Ic.BIGLIST
                        },
                        iconSize = 20.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Вид")
                }
                DropdownMenu(expanded = viewMenu, onDismissRequest = { viewMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Список") },
                        leadingIcon = { AppIcon(Ic.LIST) },
                        trailingIcon = { if (vm.viewMode == ViewMode.LIST) AppIcon(Ic.CHECK, tint = scheme.primary) },
                        onClick = { vm.chooseView(ViewMode.LIST); viewMenu = false }
                    )
                    DropdownMenuItem(
                        text = { Text("Плитки с обложками") },
                        leadingIcon = { AppIcon(Ic.GRID) },
                        trailingIcon = { if (vm.viewMode == ViewMode.GRID) AppIcon(Ic.CHECK, tint = scheme.primary) },
                        onClick = { vm.chooseView(ViewMode.GRID); viewMenu = false }
                    )
                    DropdownMenuItem(
                        text = { Text("Большие карточки") },
                        leadingIcon = { AppIcon(Ic.BIGLIST) },
                        trailingIcon = { if (vm.viewMode == ViewMode.BIG) AppIcon(Ic.CHECK, tint = scheme.primary) },
                        onClick = { vm.chooseView(ViewMode.BIG); viewMenu = false }
                    )
                }
            }
            Box {
                TextButton(onClick = { sortMenu = true }) {
                    AppIcon(Ic.SEQUENTIAL, iconSize = 20.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Порядок")
                }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    SortItem(vm, "По названию", "title") { sortMenu = false }
                    SortItem(vm, "По исполнителю", "artist") { sortMenu = false }
                    SortItem(vm, "Сначала новые", "new") { sortMenu = false }
                    SortItem(vm, "Сначала длинные", "long") { sortMenu = false }
                    SortItem(vm, "Мой порядок", "custom") { sortMenu = false }
                    DropdownMenuItem(
                        text = { Text("Расставить треки самому") },
                        leadingIcon = { AppIcon(Ic.EDIT) },
                        onClick = {
                            sortMenu = false
                            onOrderEditor()
                        }
                    )
                }
            }
            TextButton(onClick = onTriage) { Text("Отсеять") }
            TextButton(onClick = { vm.refresh() }, enabled = !vm.refreshing) {
                if (vm.refreshing) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Ищу…")
                } else {
                    Text("Обновить")
                }
            }
        }

        if (active.isEmpty() && discarded.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    if (searching) "Ничего не найдено по запросу «$query». Попробуйте другое слово или формат, например mp3."
                    else "Нет треков. Нажмите «Обновить» или верните что-нибудь из «Отсеянных».",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else if (vm.viewMode == ViewMode.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                items(active, key = { it.id }, contentType = { "track" }) { t ->
                    GridCell(
                        t = t,
                        isCurrent = t.id == vm.currentId,
                        fav = t.id in favs,
                        covers = covers,
                        onClick = { play(t) },
                        onLong = { onEdit(t) },
                        onFav = { vm.toggleFavorite(t.id) },
                        modifier = Modifier.animateItemPlacement()
                    )
                }
                if (discarded.isNotEmpty()) {
                    item(key = "dh", span = { GridItemSpan(maxLineSpan) }) { InlineDiscardedHeader(discarded.size) }
                    items(discarded, key = { "d${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { t ->
                        DiscardedRow(t, covers, { discardedTrack = t }, { vm.restore(t.id) })
                    }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 4.dp)) {
                items(active, key = { it.id }, contentType = { "track" }) { t ->
                    val isCur = t.id == vm.currentId
                    val rowMod = Modifier.animateItemPlacement().padding(horizontal = 10.dp, vertical = 3.dp)
                    val content: @Composable () -> Unit = {
                        if (vm.viewMode == ViewMode.BIG) {
                            BigRow(t, isCur, t.id in favs, covers, { play(t) }, { onEdit(t) }, { vm.toggleFavorite(t.id) })
                        } else {
                            ListRow(t, isCur, t.id in favs, covers, { play(t) }, { onEdit(t) }, { vm.toggleFavorite(t.id) })
                        }
                    }
                    if (vm.swipeDiscard) {
                        SwipeToDiscard(onDiscard = { onDiscard(t) }, modifier = rowMod) { content() }
                    } else {
                        Box(rowMod) { content() }
                    }
                }
                if (discarded.isNotEmpty()) {
                    item(key = "dh") { InlineDiscardedHeader(discarded.size) }
                    items(discarded, key = { "d${it.id}" }) { t ->
                        DiscardedRow(
                            t, covers, { discardedTrack = t }, { vm.restore(t.id) },
                            modifier = Modifier.animateItemPlacement()
                        )
                    }
                }
            }
        }

        if (showHint) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpenDiscarded).padding(10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(Ic.CHEVRON_UP, tint = scheme.onSurfaceVariant, iconSize = 18.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    "Отсеянные (${vm.discarded.size}) — свайп вверх",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
            }
        }
    }

    discardedTrack?.let { t -> DiscardedOrderDialog(vm, t) { discardedTrack = null } }
}

// ---------- «Отсеянные»: сами по себе не играют, порядок выбираете вы ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DiscardedPage(vm: PlayerViewModel, onBack: () -> Unit, footer: Boolean = true) {
    val list = vm.discarded
    val scheme = MaterialTheme.colorScheme
    var pending by remember { mutableStateOf<Track?>(null) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp)) {
            Text("Отсеянные (${list.size})", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Эти треки не играют сами по себе. Нажмите на любой трек и выберите порядок воспроизведения. " +
                    "«Вернуть» — трек снова попадёт в основной список.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        }
        if (list.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Здесь пока пусто")
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(list, key = { it.id }, contentType = { "d" }) { t ->
                    DiscardedRow(
                        t, !vm.powerSaver, { pending = t }, { vm.restore(t.id) },
                        modifier = Modifier.animateItemPlacement()
                    )
                }
            }
        }
        if (footer) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onBack).padding(14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(Ic.CHEVRON_DOWN, tint = scheme.onSurfaceVariant, iconSize = 18.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    "К музыке — свайп вниз",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
            }
        }
    }

    pending?.let { t -> DiscardedOrderDialog(vm, t) { pending = null } }
}
