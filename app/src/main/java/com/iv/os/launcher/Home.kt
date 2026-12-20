package com.iv.os.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

@Composable
fun HomeScreen(
    vm: LauncherViewModel,
    homeTick: Int,
    onOpenDrawer: () -> Unit,
    onOpenManager: () -> Unit,
    onMenu: (AppInfo) -> Unit,
) {
    val byKey = remember(vm.apps) { vm.apps.associateBy { it.key } }
    val pinned = vm.data.pinned.mapNotNull { byKey[it] }
    val dock = vm.data.dock.mapNotNull { byKey[it] }
    val cols = vm.data.style.columns
    val perPage = cols * 5
    val pages = max(1, ceil(pinned.size / perPage.toFloat()).toInt())
    val pager = rememberPagerState(pageCount = { pages })

    LaunchedEffect(homeTick) {
        if (homeTick > 0) pager.animateScrollToPage(0)
    }

    val openDrawer by rememberUpdatedState(onOpenDrawer)
    val openManager by rememberUpdatedState(onOpenManager)
    var drag by remember { mutableFloatStateOf(0f) }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        if (drag < -120f) openDrawer()
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                ) { _, amount -> drag += amount }
            }
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { openManager() })
            }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            ClockBlock()

            HorizontalPager(
                state = pager,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                val items = pinned.drop(page * perPage).take(perPage)
                Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    for (row in items.chunked(cols)) {
                        Row(Modifier.fillMaxWidth()) {
                            for (app in row) {
                                AppCell(
                                    app = app,
                                    vm = vm,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.launch(app) },
                                    onLongClick = { onMenu(app) },
                                )
                            }
                            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    if (items.isEmpty() && vm.apps.isNotEmpty()) {
                        Spacer(Modifier.height(80.dp))
                        Text(
                            "Здесь пусто.\nДолгое нажатие на пустом месте — менеджер приложений.\nСвайп вверх — все приложения.",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (pages > 1) {
                Box(Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(GlassFill)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        repeat(pages) { i ->
                            Box(
                                Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (i == pager.currentPage) 1f else 0.4f))
                            )
                        }
                    }
                }
            }

            // плашка поиска над доком (как «Szukaj» в референсе)
            Box(Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
                Text(
                    "⌕  Поиск",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(GlassFill)
                        .border(0.8.dp, GlassBorder, CircleShape)
                        .clickable { openDrawer() }
                        .padding(horizontal = 22.dp, vertical = 7.dp),
                )
            }

            if (dock.isNotEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(34.dp))
                        .then(
                            if (vm.data.style.dockGlass)
                                Modifier
                                    .background(Color(0xFF1E1E20).copy(alpha = 0.55f))
                                    .background(GlassFill)
                                    .border(0.8.dp, GlassBorder, RoundedCornerShape(34.dp))
                            else Modifier
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        for (app in dock) {
                            AppCell(
                                app = app,
                                vm = vm,
                                modifier = Modifier.weight(1f),
                                showLabel = false,
                                onClick = { vm.launch(app) },
                                onLongClick = { onMenu(app) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockBlock() {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            delay(10_000)
            value = LocalDateTime.now()
        }
    }
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF1E1E20).copy(alpha = 0.45f))
            .background(GlassFill)
            .border(0.8.dp, GlassBorder, RoundedCornerShape(28.dp))
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            now.format(timeFmt),
            color = Color.White,
            fontSize = 72.sp,
            fontWeight = FontWeight.ExtraLight,
        )
        Text(
            now.format(dateFmt),
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 16.sp,
        )
    }
}
