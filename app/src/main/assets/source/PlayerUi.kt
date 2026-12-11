package com.example.offlineplayer

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FullPlayer(vm: PlayerViewModel) {
    // «Назад» только сворачивает плеер
    BackHandler { vm.minimizePlayer() }

    val ctx = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val cur = vm.currentTrack

    LaunchedEffect(vm.isPlaying, vm.currentId) {
        vm.tick()
        while (vm.isPlaying) {
            delay(if (vm.powerSaver) 1000L else 500L)
            vm.tick()
        }
    }

    // субтитры подгружаются только когда включены и перезагружаются после правок
    var lyrics by remember(cur?.id, LyricsLoader.rev) { mutableStateOf<Lyrics?>(null) }
    var loaded by remember(cur?.id, LyricsLoader.rev) { mutableStateOf(false) }
    LaunchedEffect(cur?.id, vm.showLyrics, LyricsLoader.rev) {
        if (vm.showLyrics && cur != null && !loaded) {
            lyrics = LyricsLoader.load(ctx, cur)
            loaded = true
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && cur != null) {
            scope.launch { LyricsLoader.saveManual(ctx, cur.id, uri) }
        }
    }

    var editTrack by remember { mutableStateOf(false) }
    var editLyrics by remember { mutableStateOf(false) }
    var orderMenu by remember { mutableStateOf(false) }
    val isFav = cur != null && cur.id in vm.favoriteIds
    val mode = vm.orderMode

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(lerp(scheme.background, scheme.primary, 0.28f), scheme.background)))
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.minimizePlayer() }) { AppIcon(Ic.CHEVRON_DOWN, iconSize = 28.dp) }
            Text(
                vm.queueLabel,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant
            )
            IconButton(onClick = { vm.showLyrics = !vm.showLyrics }) {
                AppIcon(Ic.LYRICS, tint = if (vm.showLyrics) scheme.primary else scheme.onSurfaceVariant)
            }
            IconButton(onClick = { vm.closePlayer() }) { AppIcon(Ic.CLOSE, tint = scheme.onSurfaceVariant) }
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            if (vm.showLyrics) {
                LyricsPanel(
                    loaded = loaded,
                    lyrics = lyrics,
                    positionMs = vm.positionMs,
                    modifier = Modifier.fillMaxSize(),
                    onPick = { pick.launch("*/*") },
                    onEdit = { editLyrics = true }
                )
            } else {
                TrackThumb(
                    cur,
                    Modifier.fillMaxWidth(0.82f).aspectRatio(1f),
                    !vm.powerSaver,
                    720,
                    96.dp,
                    28.dp
                )
            }
        }

        Text(
            cur?.title ?: "",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                cur?.artist ?: "",
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            IconButton(onClick = { editTrack = true }, modifier = Modifier.size(36.dp)) {
                AppIcon(Ic.EDIT, tint = scheme.onSurfaceVariant, iconSize = 18.dp)
            }
        }

        Spacer(Modifier.height(8.dp))
        var seeking by remember { mutableStateOf<Float?>(null) }
        val dur = vm.durationMs.coerceAtLeast(1L).toFloat()
        Slider(
            value = (seeking ?: vm.positionMs.toFloat()).coerceIn(0f, dur),
            onValueChange = { seeking = it },
            onValueChangeFinished = {
                seeking?.let { vm.seekTo(it.toLong()) }
                seeking = null
            },
            valueRange = 0f..dur
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmt(vm.positionMs), style = MaterialTheme.typography.bodySmall)
            Text(fmt(vm.durationMs), style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (cur != null) vm.toggleFavorite(cur.id) }) {
                AppIcon(
                    if (isFav) Ic.HEART else Ic.HEART_OUTLINE,
                    tint = if (isFav) scheme.primary else scheme.onSurfaceVariant,
                    iconSize = 28.dp
                )
            }
            IconButton(onClick = { vm.previous() }) { AppIcon(Ic.PREV, iconSize = 32.dp) }
            Button(
                onClick = { vm.togglePlay() },
                shape = CircleShape,
                modifier = Modifier.size(68.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                AppIcon(if (vm.isPlaying) Ic.PAUSE else Ic.PLAY, iconSize = 32.dp)
            }
            IconButton(onClick = { vm.next() }) { AppIcon(Ic.NEXT, iconSize = 32.dp) }
            Box {
                IconButton(onClick = { orderMenu = true }) {
                    AppIcon(
                        when (mode) {
                            OrderMode.SEQUENTIAL -> Ic.SEQUENTIAL
                            OrderMode.REPEAT_ALL -> Ic.REPEAT_ALL
                            OrderMode.REPEAT_ONE -> Ic.REPEAT_ONE
                            OrderMode.SHUFFLE -> Ic.SHUFFLE
                        },
                        tint = if (mode == OrderMode.SEQUENTIAL) scheme.onSurfaceVariant else scheme.primary,
                        iconSize = 28.dp
                    )
                }
                DropdownMenu(expanded = orderMenu, onDismissRequest = { orderMenu = false }) {
                    OrderItem("По порядку", Ic.SEQUENTIAL, mode == OrderMode.SEQUENTIAL) {
                        vm.chooseOrder(OrderMode.SEQUENTIAL)
                        orderMenu = false
                    }
                    OrderItem("Повтор плейлиста", Ic.REPEAT_ALL, mode == OrderMode.REPEAT_ALL) {
                        vm.chooseOrder(OrderMode.REPEAT_ALL)
                        orderMenu = false
                    }
                    OrderItem("Повтор трека", Ic.REPEAT_ONE, mode == OrderMode.REPEAT_ONE) {
                        vm.chooseOrder(OrderMode.REPEAT_ONE)
                        orderMenu = false
                    }
                    OrderItem("Случайный порядок", Ic.SHUFFLE, mode == OrderMode.SHUFFLE) {
                        vm.chooseOrder(OrderMode.SHUFFLE)
                        orderMenu = false
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (editTrack && cur != null) TrackEditDialog(vm, cur) { editTrack = false }
    if (editLyrics && cur != null) LyricsEditDialog(cur) { editLyrics = false }
}

@Composable
private fun OrderItem(label: String, icon: Ic, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { AppIcon(icon) },
        trailingIcon = { if (selected) AppIcon(Ic.CHECK, tint = MaterialTheme.colorScheme.primary) },
        onClick = onClick
    )
}

@Composable
fun LyricsPanel(
    loaded: Boolean,
    lyrics: Lyrics?,
    positionMs: Long,
    modifier: Modifier = Modifier,
    onPick: () -> Unit = {},
    onEdit: () -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(scheme.surface.copy(alpha = 0.55f))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                !loaded -> CircularProgressIndicator()
                lyrics == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "В этом файле субтитры не найдены.",
                        textAlign = TextAlign.Center,
                        color = scheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onEdit) { Text("Написать самому") }
                    OutlinedButton(onClick = onPick) { Text("Добавить файл .lrc или .txt") }
                }
                lyrics.lines.isNotEmpty() -> {
                    val idx = lyrics.lines.indexOfLast { it.timeMs <= positionMs }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (i in (idx - 2)..(idx + 2)) {
                            val line = lyrics.lines.getOrNull(i)
                            if (line != null) {
                                Text(
                                    line.text,
                                    textAlign = TextAlign.Center,
                                    fontSize = if (i == idx) 20.sp else 15.sp,
                                    fontWeight = if (i == idx) FontWeight.Bold else FontWeight.Normal,
                                    color = if (i == idx) scheme.primary else scheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                else -> Text(
                    lyrics.plain,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    textAlign = TextAlign.Center
                )
            }
        }
        if (loaded && lyrics != null) {
            TextButton(onClick = onEdit) { Text("Изменить субтитры") }
        }
    }
}

/** Свёрнутый плеер: плавающая плашка внизу с кнопкой паузы и крестиком. */
@Composable
fun MiniPlayer(vm: PlayerViewModel) {
    val cur = vm.currentTrack ?: return
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface.copy(alpha = 0.95f),
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable { vm.expandPlayer() }
    ) {
        Row(
            Modifier.padding(start = 8.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackThumb(cur, Modifier.size(44.dp), !vm.powerSaver, 88, 22.dp, 12.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(cur.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                Text(
                    cur.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { vm.togglePlay() }) {
                AppIcon(if (vm.isPlaying) Ic.PAUSE else Ic.PLAY, iconSize = 28.dp)
            }
            IconButton(onClick = { vm.closePlayer() }) { AppIcon(Ic.CLOSE, tint = scheme.onSurfaceVariant) }
        }
    }
}
