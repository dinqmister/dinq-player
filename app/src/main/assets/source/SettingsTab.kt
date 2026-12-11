package com.example.offlineplayer

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsTab(vm: PlayerViewModel) {
    var page by rememberSaveable { mutableStateOf("menu") }
    var showTutorial by remember { mutableStateOf(false) }
    var showNews by remember { mutableStateOf(false) }
    val back = when {
        page == "menu" -> "menu"
        page == "g_look" || page == "g_player" || page == "about" -> "menu"
        page == "themes" || page == "palette" || page == "wallpaper" || page == "profile" -> "g_look"
        page == "music" || page == "notif" || page == "power" -> "g_player"
        page == "discarded" -> "music"
        page == "policy" || page == "version" -> "about"
        page == "policy_os" || page == "policy_terms" || page == "policy_rights" -> "policy"
        page == "policy_os_src" -> "policy_os"
        page.startsWith("src:") -> "policy_os_src"
        else -> "menu"
    }
    BackHandler(enabled = page != "menu") { page = back }
    val goBack = { page = back }
    val ctx = LocalContext.current

    LaunchedEffect(vm.settingsTarget) {
        val t = vm.settingsTarget
        if (t != null) {
            page = t
            vm.consumeSettingsTarget()
        }
    }

    Crossfade(targetState = page, animationSpec = tween(if (vm.powerSaver) 0 else 180), label = "settings") { p ->
        when {
            p == "g_look" -> SubPage("Внешний вид", goBack) { LookGroup(vm) { page = it } }
            p == "g_player" -> SubPage("Плеер", goBack) { PlayerGroup(vm) { page = it } }
            p == "themes" -> SubPage("Темы оформления", goBack) { ThemesContent(vm) }
            p == "palette" -> SubPage("Палитра цветов", goBack) { PaletteContent(vm) }
            p == "wallpaper" -> SubPage("Фон приложения", goBack) { WallpaperContent(vm) }
            p == "profile" -> SubPage("Профиль", goBack) { ProfileContent(vm) }
            p == "music" -> SubPage("Отсеивание и список", goBack) { MusicSettingsContent(vm) { page = it } }
            p == "notif" -> SubPage("Уведомление в фоне", goBack) { NotificationContent(vm) }
            p == "power" -> SubPage("Экономия энергии", goBack) { PowerContent(vm) }
            p == "about" -> SubPage("О приложении", goBack) {
                AboutContent({ page = it }, ctx, { showTutorial = true }, { showNews = true })
            }
            p == "version" -> SubPage("Версия", goBack) { VersionContent() }
            p == "policy" -> SubPage("Политика конфиденциальности", goBack) { PolicyContent({ page = it }, ctx) }
            p == "policy_os" -> SubPage("Open Source", goBack) { OpenSourceContent { page = it } }
            p == "policy_os_src" -> SubPage("Исходный код", goBack) { SourceList { page = "src:$it" } }
            p.startsWith("src:") -> SubPage(p.removePrefix("src:"), goBack) { SourceViewer(p.removePrefix("src:")) }
            p == "policy_terms" -> SubPage("Пользовательские обязательства", goBack) { LegalBlocks(TermsBlocks) }
            p == "policy_rights" -> SubPage("Права разработчика", goBack) { RightsContent(ctx) }
            p == "discarded" -> Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = goBack) { AppIcon(Ic.CHEVRON_LEFT, iconSize = 28.dp) }
                    Text("Назад к настройкам", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(Modifier.weight(1f)) { DiscardedPage(vm, onBack = goBack, footer = false) }
            }
            else -> SettingsMenu(vm) { page = it }
        }
    }

    if (showTutorial) TutorialDialog { showTutorial = false }
    if (showNews) WhatsNewDialog { showNews = false }
}

@Composable
private fun SubPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { AppIcon(Ic.CHEVRON_LEFT, iconSize = 28.dp) }
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            content()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MenuCard(icon: Ic, title: String, subtitle: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = scheme.surface.copy(alpha = 0.80f),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Row(
            Modifier.clickable(onClick = onClick).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(scheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                AppIcon(icon, tint = scheme.primary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            AppIcon(Ic.CHEVRON_RIGHT, tint = scheme.onSurfaceVariant)
        }
    }
}

private fun themeNameOf(vm: PlayerViewModel): String =
    if (vm.themeIndex < 0) "своя палитра" else AppThemes[vm.themeIndex.coerceIn(0, AppThemes.lastIndex)].name.lowercase()

private fun wallNameOf(vm: PlayerViewModel): String = when {
    vm.wallpaper == "none" -> "без фона"
    vm.wallpaper == "custom" -> "своё изображение"
    else -> PresetNames.getOrElse(vm.wallpaper.removePrefix("preset:").toIntOrNull() ?: 0) { "пейзаж" }.lowercase()
}

private fun discardedModeNameOf(vm: PlayerViewModel): String = when (vm.discardedMode) {
    "inline" -> "в общем списке"
    "hidden" -> "скрыты"
    else -> "по свайпу вверх"
}

@Composable
private fun LogoMark(size: Dp) {
    val hs = listOf(0.45f, 0.8f, 0.6f, 1f, 0.7f)
    Row(
        Modifier.height(size),
        horizontalArrangement = Arrangement.spacedBy(size * 0.09f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (h in hs) {
            Box(
                Modifier
                    .width(size * 0.13f)
                    .fillMaxHeight(h)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun SettingsMenu(vm: PlayerViewModel, open: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
        Row(
            Modifier.padding(start = 4.dp, top = 14.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LogoMark(42.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Настройки", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "DinqPlayer $APP_VERSION",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        MenuCard(
            Ic.PALETTE,
            "Внешний вид",
            "Темы, палитра цветов, фон и профиль.\nСейчас: ${themeNameOf(vm)}, фон — ${wallNameOf(vm)}."
        ) { open("g_look") }
        MenuCard(
            Ic.NOTE,
            "Плеер",
            "Отсеивание и список, уведомление в фоне, экономия энергии.\n" +
                "Свайп отсева: ${if (vm.swipeDiscard) "включён" else "выключен"}, отсеянные: ${discardedModeNameOf(vm)}."
        ) { open("g_player") }
        MenuCard(
            Ic.LYRICS,
            "О приложении",
            "Обучение, что нового, политика конфиденциальности и версия."
        ) { open("about") }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun GroupIntro(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 12.dp)
    )
}

@Composable
private fun LookGroup(vm: PlayerViewModel, open: (String) -> Unit) {
    GroupIntro("Здесь собрано всё, что меняет облик приложения, и ваш профиль.")
    MenuCard(
        Ic.PALETTE,
        "Темы оформления",
        "20 готовых тем: тёмные для вечера и светлые для дня. Сейчас: ${themeNameOf(vm)}."
    ) { open("themes") }
    MenuCard(
        Ic.COLOR,
        "Палитра цветов",
        "Свой цвет из 16 миллионов оттенков. Фон подстроится сам, а текст останется читаемым."
    ) { open("palette") }
    MenuCard(
        Ic.IMAGE,
        "Фон приложения",
        "Пейзаж или своё фото с кадрированием, регулировка затемнения. Сейчас: ${wallNameOf(vm)}."
    ) { open("wallpaper") }
    MenuCard(
        Ic.USER,
        "Профиль",
        if (vm.profileLocked) "Профиль заблокирован: изменить его нельзя, приветствия отключены."
        else "Имя, аватарка и приветствие при запуске. Профиль можно заблокировать замком."
    ) { open("profile") }
}

@Composable
private fun PlayerGroup(vm: PlayerViewModel, open: (String) -> Unit) {
    GroupIntro("Как плеер работает со списком треков и как ведёт себя в фоне.")
    MenuCard(
        Ic.NOTE,
        "Отсеивание и список",
        "Свайп для отсева, где показывать «Отсеянные», окно новых файлов при обновлении. " +
            "Сейчас: свайп ${if (vm.swipeDiscard) "включён" else "выключен"}, отсеянные ${discardedModeNameOf(vm)}."
    ) { open("music") }
    MenuCard(
        Ic.BELL,
        "Уведомление в фоне",
        if (vm.notificationText.isBlank()) "Под названием трека показывается исполнитель. Здесь можно задать свой текст."
        else "Ваш текст: ${vm.notificationText}"
    ) { open("notif") }
    MenuCard(
        Ic.BATTERY,
        "Экономия энергии",
        if (vm.powerSaver) "Включена: приложение тёмное, музыка в фоне останавливается."
        else "Тёмный режим и остановка музыки в фоне, чтобы дольше держать заряд. Сейчас выключена."
    ) { open("power") }
}

@Composable
private fun SwitchRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RadioRow(title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MusicSettingsContent(vm: PlayerViewModel, open: (String) -> Unit) {
    GroupIntro("Отсеянные треки сами не играют: они лежат отдельно, пока вы не вернёте их или не выберете порядок воспроизведения.")
    SectionTitle("Отсеивание")
    SwitchRow(
        "Отсеивание свайпом",
        "Потяните трек вправо до конца и отпустите, и он уйдёт в «Отсеянные». Короткий случайный свайп ничего не сделает, " +
            "а сразу после отсева внизу будет кнопка «Отменить». Если выключить, отсеять трек можно долгим нажатием на него " +
            "или кнопкой «Отсеять».",
        vm.swipeDiscard
    ) { vm.updateSwipeDiscard(it) }

    Spacer(Modifier.height(20.dp))
    SectionTitle("Где показывать «Отсеянные»")
    RadioRow(
        "Свайп вверх",
        "Отсеянные лежат на отдельном экране под списком музыки. Чтобы открыть, потяните список вверх.",
        vm.discardedMode == "pager"
    ) { vm.chooseDiscardedMode("pager") }
    RadioRow(
        "В общем списке",
        "Отсеянные показываются внизу списка музыки под подписью «Отсеянные». Удобно, если не любите свайпы.",
        vm.discardedMode == "inline"
    ) { vm.chooseDiscardedMode("inline") }
    RadioRow(
        "Скрыть",
        "Отсеянные нигде не показываются, а в списке остаётся только то, что вы оставили. Открыть их можно кнопкой ниже.",
        vm.discardedMode == "hidden"
    ) { vm.chooseDiscardedMode("hidden") }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(onClick = { open("discarded") }) { Text("Открыть отсеянные (${vm.discarded.size})") }

    Spacer(Modifier.height(24.dp))
    SectionTitle("Обновление списка")
    SwitchRow(
        "Окно новых файлов",
        "После кнопки «Обновить» приложение покажет окно с найденными новыми аудиофайлами, где можно сразу отсеять лишнее. " +
            "Если выключить, новые треки просто добавятся в список, а внизу появится сообщение.",
        vm.showNewDialog
    ) { vm.updateShowNewDialog(it) }
}

// ---------- Темы ----------

@Composable
private fun ThemesContent(vm: PlayerViewModel) {
    val rows = remember { AppThemes.chunked(4) }
    Text(
        "Выберите одну из 20 готовых тем. Тёмные темы приятны вечером и экономят заряд на OLED-экранах, светлые удобнее днём. "
        + "Тема применяется ко всему приложению сразу. Свой цвет можно подобрать в разделе «Палитра цветов».",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(12.dp))
    rows.forEachIndexed { rowIdx, row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEachIndexed { i, th ->
                val index = rowIdx * 4 + i
                ThemeSwatch(th, vm.themeIndex == index, Modifier.weight(1f)) { vm.setTheme(index) }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun ThemeSwatch(theme: AppTheme, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.padding(4.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(theme.background)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) theme.primary else Color.Gray,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(theme.primary),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    AppIcon(
                        Ic.CHECK,
                        tint = if (theme.primary.luminance() > 0.5f) Color.Black else Color.White,
                        iconSize = 18.dp
                    )
                }
            }
        }
        Text(
            theme.name,
            fontSize = 11.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

// ---------- Палитра ----------

@Composable
private fun PaletteContent(vm: PlayerViewModel) {
    val c = vm.customColor
    val r = (c shr 16) and 0xFF
    val g = (c shr 8) and 0xFF
    val b = c and 0xFF

    Text(
        "Подберите любой цвет ползунками красного, зелёного и синего (от 0 до 255, всего 16 миллионов оттенков). "
        + "Фон и поверхности подкрасятся в тон выбранному цвету, а слишком тёмный или слишком светлый цвет автоматически "
        + "подправится, чтобы текст читался. Переключатель «Тёмная основа» меняет тёмный и светлый вид.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(12.dp))
    Box(
        Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(22.dp)).background(Color(c)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "#%02X%02X%02X".format(r, g, b),
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = if (Color(c).luminance() > 0.5f) Color.Black else Color.White
        )
    }
    Spacer(Modifier.height(12.dp))
    ChannelSlider("R", r, Color(0xFFFF5252)) { vm.updateCustomColor(it, g, b) }
    ChannelSlider("G", g, Color(0xFF3DDC84)) { vm.updateCustomColor(r, it, b) }
    ChannelSlider("B", b, Color(0xFF5C8DFF)) { vm.updateCustomColor(r, g, it) }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Тёмная основа", modifier = Modifier.weight(1f))
        Switch(checked = vm.customDark, onCheckedChange = { vm.updateCustomDark(it) })
    }
}

@Composable
private fun ChannelSlider(label: String, value: Int, tint: Color, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.width(24.dp), fontWeight = FontWeight.Bold)
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint)
        )
        Text("$value", modifier = Modifier.width(38.dp), textAlign = TextAlign.End)
    }
}

// ---------- Фон ----------

@Composable
private fun WallTile(selected: Boolean, label: String, modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(RoundedCornerShape(16.dp))
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) scheme.primary else scheme.outline,
                    shape = RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) { content() }
        Text(label, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun WallpaperContent(vm: PlayerViewModel) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var cropUri by remember { mutableStateOf<Uri?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) cropUri = uri
    }
    val dm = ctx.resources.displayMetrics
    val screenAspect = dm.widthPixels.toFloat() / dm.heightPixels.toFloat()
    cropUri?.let { u ->
        CropDialog(
            source = u,
            aspect = screenAspect,
            title = "Кадрирование фона",
            outLong = 1600,
            onResult = {
                vm.setWallpaperBitmap(it)
                cropUri = null
            },
            onDismiss = { cropUri = null }
        )
    }
    val hasCustom = remember(vm.wallpaperVersion) { WallpaperStore.hasCustom(ctx) }

    Text(
        "Выберите один из трёх пейзажей или своё изображение (PNG, JPG, WEBP). Своё фото можно кадрировать под экран. "
        + "В режиме экономии энергии фон отключается.",
        style = MaterialTheme.typography.bodySmall,
        color = scheme.onSurfaceVariant
    )
    Spacer(Modifier.height(12.dp))

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        WallTile(vm.wallpaper == "none", "Без фона", Modifier.weight(1f), { vm.chooseWallpaper("none") }) {
            Box(Modifier.fillMaxSize().background(scheme.background))
        }
        for (i in 0 until 2) {
            WallTile(vm.wallpaper == "preset:$i", PresetNames[i], Modifier.weight(1f), { vm.chooseWallpaper("preset:$i") }) {
                PresetWallpaper(i)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        WallTile(vm.wallpaper == "preset:2", PresetNames[2], Modifier.weight(1f), { vm.chooseWallpaper("preset:2") }) {
            PresetWallpaper(2)
        }
        WallTile(
            vm.wallpaper == "custom",
            "Своё фото",
            Modifier.weight(1f),
            { launcher.launch("image/*") }
        ) {
            val bmp = if (hasCustom) rememberCustomWallpaper(vm.wallpaperVersion) else null
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize().background(scheme.surfaceVariant), contentAlignment = Alignment.Center) {
                    AppIcon(Ic.PLUS, tint = scheme.primary, iconSize = 32.dp)
                }
            }
        }
        Spacer(Modifier.weight(1f))
    }

    if (hasCustom) {
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { launcher.launch("image/*") }) { Text("Выбрать другое изображение") }
    }

    if (vm.wallpaper != "none") {
        Spacer(Modifier.height(20.dp))
        Text("Затемнение фона", fontWeight = FontWeight.Bold)
        Slider(
            value = vm.wallpaperDim,
            onValueChange = { vm.updateDim(it) },
            valueRange = 0.2f..0.9f
        )
        Text(
            "Затемнение накладывается поверх картинки. Чем оно сильнее, тем лучше читается текст на ярком фоне.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant
        )
    }
}

// ---------- Профиль, уведомление, энергосбережение ----------

@Composable
private fun AvatarTile(
    selected: Boolean,
    label: String,
    modifier: Modifier,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .padding(4.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(80.dp)
                .border(if (selected) 3.dp else 1.dp, if (selected) scheme.primary else scheme.outline, CircleShape)
                .padding(5.dp)
                .clip(CircleShape)
        ) { content() }
        Text(label, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun ProfileContent(vm: PlayerViewModel) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val locked = vm.profileLocked
    var name by remember { mutableStateOf(vm.username) }
    var cropUri by remember { mutableStateOf<Uri?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) cropUri = uri
    }
    val hasCustom = remember(vm.avatarVersion) { AvatarStore.hasCustom(ctx) }

    GroupIntro(
        "Имя и аватарка показываются над списком музыки, а имя ещё и на заставке при запуске. " +
            "Замком можно заблокировать профиль: его нельзя будет изменить, а приложение перестанет здороваться по имени."
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (locked) scheme.primaryContainer else scheme.surface.copy(alpha = 0.8f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.clickable { vm.updateProfileLock(!locked) }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(if (locked) Ic.LOCK else Ic.UNLOCK, tint = scheme.primary, iconSize = 30.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(if (locked) "Профиль заблокирован" else "Профиль разблокирован", fontWeight = FontWeight.Bold)
                Text(
                    if (locked) "Имя и аватарку изменить нельзя, приложение не здоровается. Нажмите, чтобы разблокировать."
                    else "Нажмите, чтобы заблокировать: изменить профиль будет нельзя, приветствия отключатся.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
        }
    }

    Spacer(Modifier.height(18.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Avatar(vm.avatar, vm.avatarVersion, Modifier.size(104.dp))
    }
    Spacer(Modifier.height(12.dp))
    SectionTitle("Аватарка")
    for (row in 0 until 2) {
        Row(Modifier.fillMaxWidth()) {
            for (col in 0 until 3) {
                val i = row * 3 + col
                AvatarTile(vm.avatar == "preset:$i", AvatarNames[i], Modifier.weight(1f), !locked, { vm.chooseAvatar("preset:$i") }) {
                    Avatar("preset:$i", 0, Modifier.fillMaxSize())
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        AvatarTile(vm.avatar == "custom", "Своя", Modifier.weight(1f), !locked, { launcher.launch("image/*") }) {
            if (hasCustom) {
                Avatar("custom", vm.avatarVersion, Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize().background(scheme.surfaceVariant), contentAlignment = Alignment.Center) {
                    AppIcon(Ic.PLUS, tint = scheme.primary, iconSize = 28.dp)
                }
            }
        }
        Spacer(Modifier.weight(2f))
    }

    Spacer(Modifier.height(20.dp))
    SectionTitle("Имя")
    Text(
        "Можно писать на русском или английском, до 24 символов.",
        style = MaterialTheme.typography.bodySmall,
        color = scheme.onSurfaceVariant
    )
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = name,
        onValueChange = { if (it.length <= 24) name = it },
        label = { Text("Имя") },
        singleLine = true,
        enabled = !locked,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(10.dp))
    Button(enabled = !locked, onClick = { vm.updateUsername(name.trim()) }) { Text("Сохранить") }
    if (vm.username.isNotBlank() && !locked) {
        Text(
            "Сейчас: Привет, ${vm.username}!",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }

    cropUri?.let { u ->
        CropDialog(
            source = u,
            aspect = 1f,
            title = "Кадрирование аватарки",
            outLong = 512,
            onResult = {
                vm.setAvatarBitmap(it)
                cropUri = null
            },
            onDismiss = { cropUri = null }
        )
    }
}

@Composable
private fun NotificationContent(vm: PlayerViewModel) {
    var text by remember { mutableStateOf(vm.notificationText) }
    Text(
        "Когда музыка играет в фоне, в уведомлении показывается название трека, а под ним ваш текст. " +
            "Если оставить поле пустым, там будет имя исполнителя. Нажатие на уведомление возвращает в приложение.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text("Ваш текст") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(10.dp))
    Button(onClick = { vm.updateNotificationText(text.trim()) }) { Text("Сохранить") }
    if (vm.notificationText.isNotEmpty()) {
        Text(
            "Сейчас в уведомлении: ${vm.notificationText}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun PowerContent(vm: PlayerViewModel) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Экстремальное энергосбережение", fontWeight = FontWeight.Bold)
            Text(
                if (vm.powerSaver) "Включено" else "Выключено",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        }
        Switch(checked = vm.powerSaver, onCheckedChange = { vm.enablePowerSaver(it) })
    }
    Spacer(Modifier.height(16.dp))
    Text("Что меняется при включении:", fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(6.dp))
    for (line in listOf(
        "Музыка в фоне отключается: при сворачивании приложения или блокировке экрана воспроизведение останавливается.",
        "Приложение становится чёрным с приглушёнными цветами, это экономит заряд на OLED-экранах.",
        "Отключаются фоновое изображение и обложки треков.",
        "Заставка и переходы сокращаются, анимаций почти нет.",
        "Яркость экрана внутри приложения снижается до минимума.",
        "Полоса времени в плеере обновляется реже."
    )) {
        Text(
            "• $line",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 2.dp)
        )
    }
}

// ---------- О приложении, политика, версия ----------

@Composable
private fun AboutContent(open: (String) -> Unit, ctx: Context, onTutorial: () -> Unit, onNews: () -> Unit) {
    GroupIntro("Справка о приложении: как им пользоваться, что изменилось и на каких условиях оно работает.")
    MenuCard(Ic.NOTE, "Обучение", "Подробные подсказки по всем возможностям плеера. Можно открыть в любой момент.", onTutorial)
    MenuCard(Ic.CHECK, "Что нового", "Список изменений в версии $APP_VERSION.", onNews)
    MenuCard(Ic.LYRICS, "Политика конфиденциальности", "Какие данные не собираются, открытый код, права разработчика.") { open("policy") }
    MenuCard(Ic.GRID, "Версия", "$APP_VERSION. История изменений всех версий.") { open("version") }
}

@Composable
private fun VersionContent() {
    val scheme = MaterialTheme.colorScheme
    Text("Версия: $APP_VERSION", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(16.dp))
    Text("Нововведения по версиям", style = MaterialTheme.typography.titleMedium)
    for ((i, r) in Changelog.withIndex()) {
        Spacer(Modifier.height(16.dp))
        Text(
            if (i == 0) "${r.version} (текущая)" else r.version,
            fontWeight = FontWeight.Bold,
            color = scheme.primary
        )
        for (item in r.items) {
            Text(
                "• $item",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun PolicyContent(open: (String) -> Unit, ctx: Context) {
    MenuCard(Ic.LYRICS, "Open Source", "Открытый код и лицензия") { open("policy_os") }
    MenuCard(Ic.CHECK, "Пользовательские обязательства", "Данные, доступы, правила") { open("policy_terms") }
    MenuCard(Ic.USER, "Права разработчика", "Автор проекта: Dinquam Lool") { open("policy_rights") }
    Spacer(Modifier.height(28.dp))
    Text(
        COPYRIGHT_LINE,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun LegalBlocks(blocks: List<Block>) {
    for (b in blocks) {
        Text(b.heading, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(b.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun RightsContent(ctx: Context) {
    LegalBlocks(RightsBlocks)
    Spacer(Modifier.height(24.dp))
    Text(
        COPYRIGHT_LINE,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun OpenSourceContent(open: (String) -> Unit) {
    LegalBlocks(OpenSourceBlocks)
    Button(onClick = { open("policy_os_src") }) { Text("Посмотреть исходный код") }
}

@Composable
private fun SourceList(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val names = remember {
        try {
            (ctx.assets.list("source") ?: emptyArray()).sorted()
        } catch (e: Exception) {
            emptyList<String>()
        }
    }
    if (names.isEmpty()) {
        Text("Файлы исходного кода не найдены в этой сборке.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    for (n in names) {
        MenuCard(Ic.LYRICS, n, "Нажмите, чтобы открыть") { onOpen(n) }
    }
}

@Composable
private fun SourceViewer(name: String) {
    val ctx = LocalContext.current
    val text = remember(name) {
        try {
            ctx.assets.open("source/$name").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            "Не удалось открыть файл."
        }
    }
    Column(Modifier.horizontalScroll(rememberScrollState())) {
        Text(text, fontFamily = FontFamily.Monospace, fontSize = 11.sp, softWrap = false)
    }
}
