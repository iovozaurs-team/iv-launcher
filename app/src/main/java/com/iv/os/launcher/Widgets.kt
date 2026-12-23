@file:OptIn(ExperimentalFoundationApi::class)

package com.iv.os.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val WidgetShape = RoundedCornerShape(28.dp)

/** Виджет главного экрана: стеклянная карточка. Долгое нажатие открывает меню виджета. */
@Composable
fun WidgetView(w: HomeWidget, vm: LauncherViewModel, modifier: Modifier = Modifier, onLongClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Column(
        modifier.combinedClickable(
            interactionSource = src,
            indication = null,
            onClick = {},
            onLongClick = onLongClick,
        )
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(WidgetShape)
                .background(Color(0xFF2A2A2C).copy(alpha = 0.55f))
                .background(GlassFill)
                .border(1.dp, GlassBorder, WidgetShape),
            contentAlignment = Alignment.Center,
        ) {
            when (w.kind) {
                WidgetKind.PHOTO_WIDE, WidgetKind.PHOTO_SQUARE -> PhotoContent(w, vm)
                WidgetKind.CLOCK -> ClockContent()
                WidgetKind.BATTERY -> BatteryContent()
            }
        }
        val caption = w.caption
        if (!caption.isNullOrBlank()) {
            Text(
                text = caption,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 3.dp),
            )
        }
    }
}

@Composable
private fun PhotoContent(w: HomeWidget, vm: LauncherViewModel) {
    val bmp = w.file?.let { vm.customBitmap(it) }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    } else {
        Text(
            "+ Фото\nдолгое нажатие",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ClockContent() {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            delay(10_000)
            value = LocalDateTime.now()
        }
    }
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            now.format(timeFmt),
            color = Color.White,
            fontSize = 64.sp,
            fontWeight = FontWeight.ExtraLight,
        )
        Text(
            now.format(dateFmt),
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 15.sp,
        )
    }
}

private fun batteryPercent(i: Intent): Int {
    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    return if (level < 0 || scale <= 0) 0 else (level * 100f / scale).roundToInt()
}

@Composable
private fun BatteryContent() {
    val ctx = LocalContext.current
    var level by remember { mutableIntStateOf(0) }

    DisposableEffect(ctx) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent != null) level = batteryPercent(intent)
            }
        }
        val sticky = ContextCompat.registerReceiver(
            ctx, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        if (sticky != null) level = batteryPercent(sticky)
        onDispose { ctx.unregisterReceiver(receiver) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        Canvas(
            Modifier
                .size(40.dp)
                .align(Alignment.TopStart)
        ) {
            val sw = 5.dp.toPx()
            val inset = sw / 2f
            val arcSize = Size(size.width - sw, size.height - sw)
            drawArc(
                color = Color.White.copy(alpha = 0.2f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = sw),
            )
            drawArc(
                color = Color.White,
                startAngle = -90f,
                sweepAngle = 360f * level / 100f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = sw, cap = StrokeCap.Round),
            )
        }
        Text(
            "$level%",
            color = Color.White,
            fontSize = 36.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}
