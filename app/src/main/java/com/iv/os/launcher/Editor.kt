package com.iv.os.launcher

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Редактор одного приложения: название и иконка меняются сразу,
 * превью наверху обновляется вживую.
 */
@Composable
fun AppEditor(app: AppInfo, vm: LauncherViewModel, onClose: () -> Unit) {
    BackHandler(onBack = onClose)

    val ov = vm.data.override(app.key)
    var name by remember(app.key) { mutableStateOf(ov.label ?: "") }
    var tileText by remember(app.key) { mutableStateOf(ov.tileText ?: "") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setIconFromUri(app.key, uri)
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) { Text("‹ Готово") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = {
                    vm.resetApp(app.key)
                    name = ""
                    tileText = ""
                }) { Text("Сбросить всё") }
            }

            // Превью
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                AppIconView(app, vm, 104.dp)
                Spacer(Modifier.height(10.dp))
                Text(vm.labelOf(app), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Оригинал: ${app.label}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    vm.setLabel(app.key, it)
                },
                label = { Text("Название") },
                placeholder = { Text(app.label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionTitle("Иконка")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text("Из галереи") }
                OutlinedButton(onClick = {
                    vm.resetIcon(app.key)
                    tileText = ""
                }) { Text("Исходная") }
            }

            SectionTitle("Цветная плитка")
            ColorDots(TilePalette, ov.tileColor) { vm.setTileColor(app.key, it) }
            OutlinedTextField(
                value = tileText,
                onValueChange = {
                    tileText = it.take(2)
                    vm.setTileText(app.key, tileText)
                },
                label = { Text("Символ или эмодзи (1–2)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Скрыть из списка приложений", Modifier.weight(1f))
                Switch(checked = ov.hidden, onCheckedChange = { vm.setHidden(app.key, it) })
            }

            OutlinedButton(onClick = { vm.launch(app) }, modifier = Modifier.fillMaxWidth()) {
                Text("Открыть приложение")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
}
