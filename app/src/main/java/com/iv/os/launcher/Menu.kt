@file:OptIn(ExperimentalMaterial3Api::class)

package com.iv.os.launcher

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Меню по долгому нажатию на иконку. */
@Composable
fun AppMenuSheet(app: AppInfo, vm: LauncherViewModel, onDismiss: () -> Unit, onEdit: () -> Unit) {
    val ctx = LocalContext.current
    val d = vm.data
    val ov = d.override(app.key)

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF1A1C20)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconView(app, vm, 48.dp)
            Text(
                vm.labelOf(app),
                modifier = Modifier.padding(start = 14.dp),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
        MenuItem("Изменить имя и иконку") {
            onDismiss()
            onEdit()
        }
        MenuItem(if (app.key in d.pinned) "Убрать с главного экрана" else "На главный экран") {
            vm.togglePin(app.key)
            onDismiss()
        }
        MenuItem(if (app.key in d.dock) "Убрать из дока" else "В док") {
            vm.toggleDock(app.key)
            onDismiss()
        }
        MenuItem(if (ov.hidden) "Показать в списке" else "Скрыть из списка") {
            vm.setHidden(app.key, !ov.hidden)
            onDismiss()
        }
        MenuItem("О приложении") {
            onDismiss()
            runCatching {
                ctx.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}"))
                )
            }
        }
        MenuItem("Удалить") {
            onDismiss()
            runCatching {
                ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")))
            }
        }
        Spacer(Modifier.height(12.dp).navigationBarsPadding())
    }
}

@Composable
private fun MenuItem(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = Color.White,
        fontSize = 16.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    )
}

/** Меню виджета по долгому нажатию. */
@Composable
fun WidgetMenuSheet(w: HomeWidget, vm: LauncherViewModel, onDismiss: () -> Unit) {
    var captionDialog by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(w.caption ?: "") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setWidgetPhoto(w.id, uri)
        onDismiss()
    }
    val entry = WIDGET_PREFIX + w.id

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF1A1C20)) {
        Text(
            w.kind.title,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
        if (w.kind.isPhoto) {
            MenuItem("Сменить фото") {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
        MenuItem("Подпись под виджетом") { captionDialog = true }
        MenuItem("Сдвинуть назад") {
            vm.moveEntry(entry, -1)
            onDismiss()
        }
        MenuItem("Сдвинуть вперёд") {
            vm.moveEntry(entry, 1)
            onDismiss()
        }
        MenuItem("Удалить виджет") {
            vm.removeWidget(w.id)
            onDismiss()
        }
        Spacer(Modifier.height(12.dp).navigationBarsPadding())
    }

    if (captionDialog) {
        AlertDialog(
            onDismissRequest = { captionDialog = false },
            title = { Text("Подпись") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setWidgetCaption(w.id, text)
                    captionDialog = false
                    onDismiss()
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { captionDialog = false }) { Text("Отмена") }
            },
        )
    }
}
