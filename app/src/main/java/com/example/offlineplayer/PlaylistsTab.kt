package com.example.offlineplayer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class EditorState(val id: Long?, val name: String, val selected: Set<Long>)

@Composable
fun PlaylistsTab(vm: PlayerViewModel) {
    var openId by remember { mutableStateOf<Long?>(null) }
    var editor by remember { mutableStateOf<EditorState?>(null) }

    val ed = editor
    val opened = vm.playlists.firstOrNull { it.id == openId }
    val scheme = MaterialTheme.colorScheme

    when {
        ed != null -> PlaylistEditor(vm, ed, onClose = { editor = null })
        opened != null -> PlaylistDetail(
            vm = vm,
            playlist = opened,
            onBack = { openId = null },
            onEdit = { editor = EditorState(opened.id, opened.name, opened.trackIds.toSet()) }
        )
        else -> {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Плейлисты",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { editor = EditorState(null, "", emptySet()) }) {
                        AppIcon(Ic.PLUS, iconSize = 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Создать")
                    }
                }
                LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
                    items(vm.playlists, key = { it.id }) { p ->
                        val isFav = p.id == PlayerViewModel.FAV_ID
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = scheme.surface.copy(alpha = 0.80f),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Row(
                                Modifier.clickable { openId = p.id }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(46.dp).clip(CircleShape).background(scheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppIcon(if (isFav) Ic.HEART else Ic.LIST, tint = scheme.primary)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "Треков: ${vm.playlistTracks(p).size}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                                AppIcon(Ic.CHEVRON_RIGHT, tint = scheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetail(vm: PlayerViewModel, playlist: Playlist, onBack: () -> Unit, onEdit: () -> Unit) {
    BackHandler(onBack = onBack)
    val list = vm.playlistTracks(playlist)
    val scheme = MaterialTheme.colorScheme
    val favs = vm.favoriteIds
    val isFavList = playlist.id == PlayerViewModel.FAV_ID
    var confirmDelete by remember { mutableStateOf(false) }
    var reorder by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { AppIcon(Ic.CHEVRON_LEFT, iconSize = 28.dp) }
            Text(
                playlist.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { vm.playQueue(list, 0, playlist.name) },
                enabled = list.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                AppIcon(Ic.PLAY, iconSize = 18.dp)
                Spacer(Modifier.width(6.dp))
                Text("Играть")
            }
            OutlinedButton(
                onClick = { vm.playQueue(list, 0, playlist.name, shuffle = true) },
                enabled = list.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                AppIcon(Ic.SHUFFLE, iconSize = 18.dp)
                Spacer(Modifier.width(6.dp))
                Text("Вперемешку")
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextButton(onClick = onEdit, modifier = Modifier.weight(1f)) { Text("Изменить") }
            TextButton(onClick = { reorder = !reorder }, enabled = list.size > 1, modifier = Modifier.weight(1f)) {
                Text(if (reorder) "Готово" else "Порядок")
            }
            if (!isFavList) {
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.weight(1f)) { Text("Удалить") }
            }
        }

        if (list.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    if (isFavList) "Пока пусто. Нажмите сердечко у трека, чтобы добавить его сюда."
                    else "В плейлисте нет треков",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(list, key = { it.id }) { t ->
                    val isCurrent = t.id == vm.currentId
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isCurrent) scheme.primaryContainer.copy(alpha = 0.88f) else scheme.surface.copy(alpha = 0.80f),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Row(
                            Modifier
                                .clickable { vm.playQueue(list, list.indexOfFirst { it.id == t.id }, playlist.name) }
                                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackThumb(t, Modifier.size(46.dp), !vm.powerSaver, 92, 22.dp, 12.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    t.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
                            if (reorder) {
                                val pos = list.indexOfFirst { it.id == t.id }
                                IconButton(onClick = { vm.movePlaylistTrack(playlist.id, t.id, -1) }, enabled = pos > 0) {
                                    AppIcon(Ic.CHEVRON_UP)
                                }
                                IconButton(onClick = { vm.movePlaylistTrack(playlist.id, t.id, 1) }, enabled = pos < list.lastIndex) {
                                    AppIcon(Ic.CHEVRON_DOWN)
                                }
                            } else {
                                IconButton(onClick = { vm.toggleFavorite(t.id) }) {
                                    AppIcon(
                                        if (t.id in favs) Ic.HEART else Ic.HEART_OUTLINE,
                                        tint = if (t.id in favs) scheme.primary else scheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить плейлист?") },
            text = { Text("«${playlist.name}» будет удалён. Сами треки останутся на телефоне.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deletePlaylist(playlist.id)
                    onBack()
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun PlaylistEditor(vm: PlayerViewModel, state: EditorState, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var name by remember { mutableStateOf(state.name) }
    var selected by remember { mutableStateOf(state.selected) }
    var query by remember { mutableStateOf("") }
    val scheme = MaterialTheme.colorScheme

    val all = vm.active
    val shown = if (query.isBlank()) all else all.filter {
        it.title.contains(query, ignoreCase = true) || it.artist.contains(query, ignoreCase = true)
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            if (state.id == null) "Новый плейлист" else "Изменить плейлист",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(16.dp)
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Название плейлиста") },
            singleLine = true,
            enabled = state.id != PlayerViewModel.FAV_ID,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Поиск по трекам") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        Text(
            "Выбрано: ${selected.size}",
            style = MaterialTheme.typography.labelLarge,
            color = scheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.id }) { t ->
                val toggle = { selected = if (t.id in selected) selected - t.id else selected + t.id }
                Row(
                    Modifier.fillMaxWidth().clickable { toggle() }.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = t.id in selected, onCheckedChange = { toggle() })
                    Column(Modifier.weight(1f)) {
                        Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            t.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Surface(tonalElevation = 6.dp) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f)) { Text("Отмена") }
                Button(
                    onClick = {
                        vm.savePlaylist(state.id, name, selected.toList())
                        onClose()
                    },
                    enabled = selected.isNotEmpty() || state.id == PlayerViewModel.FAV_ID,
                    modifier = Modifier.weight(1f)
                ) { Text("Сохранить") }
            }
        }
    }
}
