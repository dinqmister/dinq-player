package com.example.offlineplayer

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import kotlinx.coroutines.launch

// ---------- Что нового ----------

@Composable
fun WhatsNewDialog(onDismiss: () -> Unit) {
    val rel = Changelog.first()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Что нового в ${rel.version}") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                for (item in rel.items) {
                    Text("• $item", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Все прошлые версии: Настройки, О приложении, Версия.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Отлично") } }
    )
}

// ---------- Обучение ----------

@Composable
private fun TutorialSection(title: String, body: String) {
    Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(3.dp))
    Text(body, style = MaterialTheme.typography.bodySmall)
    Spacer(Modifier.height(12.dp))
}

@Composable
fun TutorialDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Как пользоваться DinqPlayer") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                TutorialSection(
                    "Список музыки",
                    "Нажмите на трек — он включится, и откроется плеер. Сердечко справа добавляет трек в «Избранное». " +
                        "Кнопка «Вид» переключает список, плитки с обложками и большие карточки с подробностями. " +
                        "Кнопка «Порядок» сортирует список и позволяет расставить треки по-своему. " +
                        "Нажмите на свою аватарку над списком — откроются настройки профиля."
                )
                TutorialSection(
                    "Обновление списка",
                    "Кнопка «Обновить» заново опрашивает память телефона. Если нашлись новые аудиофайлы, откроется окно, " +
                        "где можно сразу отсеять лишнее. Это окно можно отключить в настройках."
                )
                TutorialSection(
                    "Изменение трека",
                    "Удерживайте палец на треке (или нажмите карандаш в плеере): можно поставить свою обложку, " +
                        "изменить название и исполнителя, написать свои субтитры или отсеять трек."
                )
                TutorialSection(
                    "Отсеивание",
                    "Чтобы убрать трек из плеера, потяните его вправо до конца и отпустите. Короткий случайный свайп ничего не сделает, " +
                        "а кнопка «Отменить» вернёт трек. Свайп можно выключить в настройках."
                )
                TutorialSection(
                    "Отсеянные",
                    "Эти треки сами не играют. По умолчанию список открывается свайпом вверх. В настройках его можно показать " +
                        "в общем списке с подписью или спрятать. Нажмите на трек и выберите порядок: по порядку, по кругу, " +
                        "вперемешку, только этот или повтор. «Вернуть» возвращает трек в основной список."
                )
                TutorialSection(
                    "Плеер",
                    "Ползунок времени перематывает трек, в том числе на паузе. Стрелка вниз сворачивает плеер в полоску внизу: " +
                        "пока вы сами его не развернёте, он не будет всплывать на новых треках. Кнопка справа внизу открывает меню порядка: " +
                        "по порядку, повтор плейлиста, повтор трека, случайный порядок. Значок с текстом показывает субтитры. " +
                        "Крестик закрывает трек: музыка остановится. Нажатие на уведомление возвращает в приложение."
                )
                TutorialSection(
                    "Плейлисты",
                    "Нажмите «Создать», введите название и отметьте треки. «Избранное» есть по умолчанию. " +
                        "Плейлист можно играть по порядку или вперемешку, изменять, удалять и менять в нём порядок треков."
                )
                TutorialSection(
                    "Настройки",
                    "Оформление (темы, палитра, фон), профиль, настройки музыки и отсеивания, уведомление и энергосбережение, " +
                        "раздел «О приложении» с политикой, версией и этим обучением."
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Понятно") } }
    )
}

// ---------- Редактирование трека ----------

@Composable
fun TrackEditDialog(vm: PlayerViewModel, track: Track, onDismiss: () -> Unit) {
    val ctx = LocalContext.current.applicationContext
    val raw = vm.rawTrack(track.id) ?: track
    var title by remember(track.id) { mutableStateOf(track.title) }
    var artist by remember(track.id) { mutableStateOf(track.artist) }
    var lyricsDialog by remember { mutableStateOf(false) }
    val hasCustom = remember(Covers.rev, track.id) { Covers.hasCustom(ctx, track.id) }
    var cropUri by remember { mutableStateOf<Uri?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) cropUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Изменить трек") },
        text = {
            Column(Modifier.heightIn(max = 470.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrackThumb(track, Modifier.size(92.dp), true, 200, 40.dp, 18.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        OutlinedButton(onClick = { pick.launch("image/*") }) { Text("Своя обложка") }
                        if (hasCustom) {
                            TextButton(onClick = { vm.removeCustomCover(track.id) }) { Text("Убрать свою") }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Исполнитель") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = {
                    title = raw.title
                    artist = raw.artist
                }) { Text("Вернуть исходные") }
                OutlinedButton(onClick = { lyricsDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Мои субтитры")
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = {
                    vm.exclude(setOf(track.id))
                    onDismiss()
                }) { Text("Отсеять трек", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.renameTrack(track.id, title, artist)
                onDismiss()
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )

    if (lyricsDialog) LyricsEditDialog(track) { lyricsDialog = false }

    cropUri?.let { u ->
        CropDialog(
            source = u,
            aspect = 1f,
            title = "Кадрирование обложки",
            outLong = 1024,
            onResult = {
                vm.setCoverBitmap(track.id, it)
                cropUri = null
            },
            onDismiss = { cropUri = null }
        )
    }
}

@Composable
fun LyricsEditDialog(track: Track, onDismiss: () -> Unit) {
    val ctx = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var text by remember(track.id) { mutableStateOf("") }
    var ready by remember(track.id) { mutableStateOf(false) }
    var hasManual by remember(track.id) { mutableStateOf(false) }

    LaunchedEffect(track.id) {
        val manual = LyricsLoader.readManual(ctx, track.id)
        hasManual = manual != null
        text = manual ?: LyricsLoader.load(ctx, track)?.let { LyricsLoader.toEditable(it) } ?: ""
        ready = true
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Мои субтитры") },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "Пишите обычным текстом или строками со временем, например [01:23.45] Слова. " +
                        "Тогда строки будут подсвечиваться в такт музыке.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    enabled = ready,
                    label = { Text("Текст песни") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 190.dp, max = 320.dp)
                )
                if (hasManual) {
                    TextButton(onClick = {
                        scope.launch {
                            LyricsLoader.deleteManual(ctx, track.id)
                            onDismiss()
                        }
                    }) { Text("Удалить мои субтитры", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = ready,
                onClick = {
                    scope.launch {
                        if (text.isBlank()) LyricsLoader.deleteManual(ctx, track.id)
                        else LyricsLoader.saveText(ctx, track.id, text)
                        onDismiss()
                    }
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

// ---------- Свой порядок треков ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OrderEditorScreen(vm: PlayerViewModel, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    LaunchedEffect(Unit) { vm.startCustomOrder() }
    val scheme = MaterialTheme.colorScheme
    val list = vm.active

    Column(Modifier.fillMaxSize().background(scheme.background)) {
        Column(Modifier.padding(16.dp)) {
            Text("Мой порядок треков", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Двигайте треки стрелками или кнопкой «В начало». Сортировка «Мой порядок» включилась автоматически.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        }
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(list, key = { _, t -> t.id }) { i, t ->
                Row(
                    Modifier.animateItemPlacement().fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${i + 1}", modifier = Modifier.width(34.dp), color = scheme.onSurfaceVariant, fontSize = 13.sp)
                    Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                        Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            t.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = { vm.moveTrackToTop(t.id) }, enabled = i > 0) { Text("В начало", fontSize = 12.sp) }
                    IconButton(onClick = { vm.moveTrack(t.id, -1) }, enabled = i > 0) { AppIcon(Ic.CHEVRON_UP) }
                    IconButton(onClick = { vm.moveTrack(t.id, 1) }, enabled = i < list.lastIndex) { AppIcon(Ic.CHEVRON_DOWN) }
                }
            }
        }
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth().padding(12.dp)) { Text("Готово") }
    }
}

// ---------- Выбор порядка для отсеянных ----------

@Composable
private fun OrderOption(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(text, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
    }
}

@Composable
fun DiscardedOrderDialog(vm: PlayerViewModel, track: Track, onDismiss: () -> Unit) {
    val start = { shuffle: Boolean, repeat: Int, single: Boolean ->
        val list = vm.discarded
        if (single) {
            vm.playQueue(listOf(track), 0, "Отсеянные", false, repeat)
        } else {
            vm.playQueue(list, list.indexOfFirst { it.id == track.id }.coerceAtLeast(0), "Отсеянные", shuffle, repeat)
        }
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Как играть?") },
        text = {
            Column {
                Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OrderOption("По порядку, до конца") { start(false, Player.REPEAT_MODE_OFF, false) }
                OrderOption("По порядку, по кругу") { start(false, Player.REPEAT_MODE_ALL, false) }
                OrderOption("Вперемешку") { start(true, Player.REPEAT_MODE_ALL, false) }
                OrderOption("Только этот трек") { start(false, Player.REPEAT_MODE_OFF, true) }
                OrderOption("Повторять этот трек") { start(false, Player.REPEAT_MODE_ONE, true) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
