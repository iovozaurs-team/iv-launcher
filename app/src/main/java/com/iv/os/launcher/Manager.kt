package com.iv.os.launcher

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** iV Manager: приложения, стиль, резервная копия. */
@Composable
fun ManagerScreen(vm: LauncherViewModel, onClose: () -> Unit, onEdit: (AppInfo) -> Unit) {
    BackHandler(onBack = onClose)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val titles = listOf("Приложения", "Стиль", "Резерв")

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onClose) { Text("‹ Домой") }
                Spacer(Modifier.weight(1f))
                Image(
                    painter = painterResource(R.drawable.iv_logo),
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("iV Manager", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.width(24.dp))
            }
            TabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                titles.forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
                }
            }
            when (tab) {
                0 -> AppsTab(vm, onEdit)
                1 -> StyleTab(vm)
                else -> BackupTab(vm)
            }
        }
    }
}

// ---------------- Приложения ----------------

@Composable
private fun AppsTab(vm: LauncherViewModel, onEdit: (AppInfo) -> Unit) {
    var q by remember { mutableStateOf("") }
    val list = vm.apps.filter {
        q.isBlank() || vm.labelOf(it).contains(q, ignoreCase = true) || it.label.contains(q, ignoreCase = true)
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = q,
            onValueChange = { q = it },
            placeholder = { Text("Поиск приложений") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        )
        Text(
            "Нажмите на приложение, чтобы изменить имя и иконку",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = WindowInsets.navigationBars.asPaddingValues(),
        ) {
            items(list, key = { it.key }) { app ->
                val d = vm.data
                val ov = d.override(app.key)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onEdit(app) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIconView(app, vm, 46.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(vm.labelOf(app), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (ov.label != null) app.label else app.pkg,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    MiniToggle("Дом", app.key in d.pinned) { vm.togglePin(app.key) }
                    MiniToggle("Док", app.key in d.dock) { vm.toggleDock(app.key) }
                    MiniToggle("Скрыт", ov.hidden) { vm.setHidden(app.key, !ov.hidden) }
                }
            }
        }
    }
}

@Composable
private fun MiniToggle(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .padding(start = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (on) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (on) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------- Стиль ----------------

@Composable
private fun StyleTab(vm: LauncherViewModel) {
    val s = vm.data.style
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setWallpaperFromUri(uri)
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Живое превью
        Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp))) {
            WallpaperBackground(vm, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = s.dim)))
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (app in vm.apps.take(4)) {
                    AppCell(
                        app = app,
                        vm = vm,
                        showLabel = s.showLabels,
                        onClick = {},
                        onLongClick = {},
                    )
                }
            }
        }

        SectionTitle("Форма иконок")
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (shape in IconShape.entries) {
                FilterChip(
                    selected = s.shape == shape,
                    onClick = { vm.setStyle { it.copy(shape = shape) } },
                    label = { Text(shape.title) },
                )
            }
        }

        SliderRow("Размер иконок", "${s.iconSizeDp} dp", s.iconSizeDp.toFloat(), 44f..80f, 0) { v ->
            vm.setStyle { it.copy(iconSizeDp = v.roundToInt()) }
        }
        SliderRow("Колонок", "${s.columns}", s.columns.toFloat(), 3f..6f, 2) { v ->
            vm.setStyle { it.copy(columns = v.roundToInt()) }
        }
        SliderRow("Затемнение обоев", "${(s.dim * 100).roundToInt()}%", s.dim, 0f..0.7f, 0) { v ->
            vm.setStyle { it.copy(dim = v) }
        }
        SliderRow("Размытие при открытии списка", "${s.drawerBlurDp} dp", s.drawerBlurDp.toFloat(), 0f..40f, 0) { v ->
            vm.setStyle { it.copy(drawerBlurDp = v.roundToInt()) }
        }

        SwitchRow("Монохромные стеклянные иконки", s.mono) { v -> vm.setStyle { it.copy(mono = v) } }
        SwitchRow("Подписи под иконками", s.showLabels) { v -> vm.setStyle { it.copy(showLabels = v) } }
        SwitchRow("Стеклянная панель дока", s.dockGlass) { v -> vm.setStyle { it.copy(dockGlass = v) } }

        SectionTitle("Акцентный цвет")
        ColorDots(TilePalette, s.accent) { c -> vm.setStyle { it.copy(accent = c) } }

        SectionTitle("Обои")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {
                pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text("Выбрать обои") }
            OutlinedButton(onClick = { vm.clearWallpaper() }) { Text("По умолчанию") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label)
            Text(valueText, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// ---------------- Резерв ----------------

@Composable
private fun BackupTab(vm: LauncherViewModel) {
    val export = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) vm.exportBackup(uri) }
    val import = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) vm.importBackup(uri) }

    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Копия включает имена, свои иконки, расположение, стиль и обои.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = { export.launch("iv-launcher-backup.json") }, modifier = Modifier.fillMaxWidth()) {
            Text("Сохранить копию в файл")
        }
        OutlinedButton(
            onClick = { import.launch(arrayOf("application/json", "*/*")) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Восстановить из файла") }
    }
}
