package com.example.offlineplayer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun fmt(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

// ---------- Заставка DinqPlayer (~3 секунды) ----------

@Composable
fun SplashScreen(userName: String, avatar: String, avatarVersion: Int, powerSaver: Boolean, onDone: () -> Unit) {
    val fade = remember { Animatable(if (powerSaver) 1f else 0f) }
    val grow = remember { Animatable(if (powerSaver) 1f else 0.7f) }

    LaunchedEffect(Unit) {
        if (!powerSaver) {
            launch { fade.animateTo(1f, tween(900)) }
            launch { grow.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
            delay(3000)
        } else {
            delay(1000)
        }
        onDone()
    }

    val heights: List<Float> = if (powerSaver) {
        listOf(0.5f, 0.8f, 0.4f, 0.9f, 0.6f)
    } else {
        val inf = rememberInfiniteTransition(label = "bars")
        listOf(420, 560, 380, 620, 470).mapIndexed { i, d ->
            inf.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(d, easing = LinearEasing), RepeatMode.Reverse),
                label = "bar$i"
            ).value
        }
    }

    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                alpha = fade.value
                scaleX = grow.value
                scaleY = grow.value
            }
        ) {
            Avatar(avatar, avatarVersion, Modifier.size(84.dp))
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.height(90.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                heights.forEach { h ->
                    Box(
                        Modifier
                            .width(14.dp)
                            .fillMaxHeight(h)
                            .clip(RoundedCornerShape(7.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "DinqPlayer",
                fontSize = 38.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            if (userName.isNotBlank()) {
                Text(
                    "Привет, $userName!",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
            }
            Text("Простой плеер без лишнего", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------- Приветствие (только при первом запуске) ----------

@Composable
fun WelcomeScreen(onStart: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "DinqPlayer",
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "Простой оффлайн-плеер для вашей музыки. Без интернета и без рекламы. " +
                "Дальше приложение попросит доступ к аудиофайлам, чтобы найти вашу музыку.",
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(32.dp))
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Добро пожаловать", fontSize = 18.sp)
        }
    }
}

@Composable
fun PermissionScreen(denied: Boolean, onRequest: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Нужен доступ к музыке", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))
        Text(
            "Чтобы найти музыку на телефоне (Music, Download и другие папки), нужен доступ к аудиофайлам.",
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRequest) { Text("Разрешить доступ") }
        if (denied) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Доступ не выдан. Если окно больше не появляется — включите разрешение в настройках.",
                textAlign = TextAlign.Center
            )
            TextButton(onClick = onSettings) { Text("Открыть настройки") }
        }
    }
}

@Composable
fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text("Ищу аудиофайлы…")
        }
    }
}

// ---------- Отсеивание ----------

@Composable
fun TriageScreen(
    tracks: List<Track>,
    onApply: (Set<Long>) -> Unit,
    onSkip: () -> Unit,
    title: String = "Отсеять лишнее?",
    description: String? = null,
    skipLabel: String = "Пропустить"
) {
    var selected by remember { mutableStateOf(setOf<Long>()) }
    val groups = remember(tracks) { tracks.groupBy { it.folder }.toSortedMap() }
    var dragX by remember { mutableFloatStateOf(0f) }

    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onDragEnd = { if (dragX > 150f) onSkip() },
                    onHorizontalDrag = { _, delta -> dragX += delta }
                )
            }
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(
                description
                    ?: ("Найдено файлов: ${tracks.size}, папок: ${groups.size}. Отметьте всё ненужное " +
                        "(голосовые, звуки, подкасты) — оно уйдёт в «Отсеянные». Можно отмечать целые папки."),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Свайп вправо → $skipLabel",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        LazyColumn(Modifier.weight(1f)) {
            for ((folder, list) in groups) {
                item(key = "f_$folder") {
                    val ids = list.map { it.id }
                    val cnt = ids.count { it in selected }
                    val state = when (cnt) {
                        0 -> ToggleableState.Off
                        ids.size -> ToggleableState.On
                        else -> ToggleableState.Indeterminate
                    }
                    val toggleFolder = {
                        selected = if (cnt == ids.size) selected - ids.toSet() else selected + ids
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { toggleFolder() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TriStateCheckbox(state = state, onClick = { toggleFolder() })
                        Column(Modifier.weight(1f)) {
                            Text(folder, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Файлов: ${list.size}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                items(list, key = { it.id }) { t ->
                    val toggle = { selected = if (t.id in selected) selected - t.id else selected + t.id }
                    Row(
                        Modifier.fillMaxWidth().clickable { toggle() }.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = t.id in selected, onCheckedChange = { toggle() })
                        Column(Modifier.weight(1f)) {
                            Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${t.artist} • ${fmt(t.durationMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Surface(tonalElevation = 6.dp) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(onClick = onSkip, modifier = Modifier.weight(1f)) { Text(skipLabel) }
                Button(
                    onClick = { onApply(selected) },
                    enabled = selected.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) { Text("Отсеять (${selected.size})") }
            }
        }
    }
}
