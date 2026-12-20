@file:OptIn(ExperimentalMaterial3Api::class)

package com.iv.os.launcher

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
