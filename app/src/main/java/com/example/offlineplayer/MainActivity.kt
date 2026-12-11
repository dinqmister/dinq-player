package com.example.offlineplayer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private val vm: PlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val theme = resolveTheme(vm.themeIndex, vm.customColor, vm.customDark, vm.powerSaver)
            val saver = vm.powerSaver

            // Экстремальная экономия: пониженная яркость экрана приложения
            LaunchedEffect(saver) {
                val lp = window.attributes
                lp.screenBrightness = if (saver) 0.25f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
            }

            PlayerTheme(theme) {
                Box(Modifier.fillMaxSize()) {
                    AppBackground(vm)
                    Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
                        App(vm)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (vm.powerSaver && !isChangingConfigurations) vm.stopBackground()
    }
}

@Composable
fun App(vm: PlayerViewModel) {
    val ctx = LocalContext.current
    val audioPerm = if (Build.VERSION.SDK_INT >= 33)
        Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val perms = if (Build.VERSION.SDK_INT >= 33)
        arrayOf(audioPerm, Manifest.permission.POST_NOTIFICATIONS) else arrayOf(audioPerm)

    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, audioPerm) == PackageManager.PERMISSION_GRANTED)
    }
    var asked by remember { mutableStateOf(false) }
    var showTriage by remember { mutableStateOf(false) }
    var splashDone by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        asked = true
        granted = res[audioPerm] == true
    }

    // Поиск файлов начинается сразу, пока идёт заставка
    LaunchedEffect(granted) { if (granted) vm.scan() }

    when {
        !splashDone -> SplashScreen(
            userName = vm.greetingName,
            avatar = vm.avatar,
            avatarVersion = vm.avatarVersion,
            powerSaver = vm.powerSaver,
            onDone = { splashDone = true }
        )
        !vm.welcomed -> WelcomeScreen(onStart = {
            vm.setWelcomed()
            if (!granted) launcher.launch(perms)
        })
        !granted -> PermissionScreen(
            denied = asked,
            onRequest = { launcher.launch(perms) },
            onSettings = {
                ctx.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                )
            }
        )
        !vm.scanned -> LoadingScreen()
        (!vm.triaged && vm.tracks.isNotEmpty()) || showTriage -> TriageScreen(
            tracks = vm.active,
            onApply = { ids ->
                vm.exclude(ids)
                vm.markTriaged()
                showTriage = false
            },
            onSkip = {
                vm.markTriaged()
                showTriage = false
            }
        )
        vm.newFound.isNotEmpty() -> TriageScreen(
            tracks = vm.newFound,
            title = "Найдены новые аудиофайлы",
            description = "Найдено новых файлов: ${vm.newFound.size}. Отметьте то, что нужно отсеять, остальные останутся в плеере.",
            skipLabel = "Оставить все",
            onApply = { ids -> vm.acceptNew(ids) },
            onSkip = { vm.acceptNew(emptySet()) }
        )
        else -> MainShell(vm, onTriage = { showTriage = true })
    }
}
