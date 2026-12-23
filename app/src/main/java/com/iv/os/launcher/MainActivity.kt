package com.iv.os.launcher

import android.content.Intent
import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
        )
        setContent {
            IvTheme(accent = Color(vm.data.style.accent)) {
                LauncherRoot(vm)
            }
        }
    }

    /** Нажатие кнопки «Домой» — вернуться на первый экран и закрыть всё лишнее. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) vm.homeTick++
    }
}

@Composable
fun LauncherRoot(vm: LauncherViewModel) {
    var drawer by rememberSaveable { mutableStateOf(false) }
    var manager by rememberSaveable { mutableStateOf(false) }
    var menuKey by rememberSaveable { mutableStateOf<String?>(null) }
    var editKey by rememberSaveable { mutableStateOf<String?>(null) }
    var widgetId by rememberSaveable { mutableStateOf<String?>(null) }

    val blur by animateDpAsState(
        targetValue = if (drawer) vm.data.style.drawerBlurDp.dp else 0.dp,
        label = "wallpaperBlur",
    )

    val homeAlpha by animateFloatAsState(if (drawer) 0f else 1f, label = "homeAlpha")

    LaunchedEffect(vm.homeTick) {
        if (vm.homeTick > 0) {
            drawer = false
            manager = false
            menuKey = null
            editKey = null
            widgetId = null
        }
    }

    // Лаунчер не должен закрываться кнопкой «Назад»
    BackHandler { }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        WallpaperBackground(vm, Modifier.fillMaxSize(), blur)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = vm.data.style.dim)))

        Box(Modifier.fillMaxSize().graphicsLayer { alpha = homeAlpha }) {
            HomeScreen(
                vm = vm,
                homeTick = vm.homeTick,
                onOpenDrawer = { drawer = true },
                onOpenManager = { manager = true },
                onMenu = { menuKey = it.key },
                onWidgetMenu = { widgetId = it.id },
            )
        }

        AnimatedVisibility(
            visible = drawer,
            enter = fadeIn() + slideInVertically { it / 4 },
            exit = fadeOut() + slideOutVertically { it / 4 },
        ) {
            BackHandler { drawer = false }
            DrawerScreen(vm, onClose = { drawer = false }, onMenu = { menuKey = it.key })
        }

        if (manager) {
            ManagerScreen(vm, onClose = { manager = false }, onEdit = { editKey = it.key })
        }

        val editApp = editKey?.let { k -> vm.apps.firstOrNull { it.key == k } }
        if (editApp != null) {
            AppEditor(editApp, vm, onClose = { editKey = null })
        }

        val menuWidget = widgetId?.let { vm.data.widgets[it] }
        if (menuWidget != null) {
            WidgetMenuSheet(w = menuWidget, vm = vm, onDismiss = { widgetId = null })
        }

        val menuApp = menuKey?.let { k -> vm.apps.firstOrNull { it.key == k } }
        if (menuApp != null) {
            AppMenuSheet(
                app = menuApp,
                vm = vm,
                onDismiss = { menuKey = null },
                onEdit = { editKey = menuApp.key },
            )
        }
    }
}
