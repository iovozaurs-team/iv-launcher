package com.iv.os.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

/** Элемент главного экрана: приложение или виджет. */
sealed interface HomeEntry {
    class AppE(val app: AppInfo) : HomeEntry
    class WidgetE(val w: HomeWidget) : HomeEntry
}

/** Элемент, поставленный в клетки страницы. */
class Placed(val entry: HomeEntry, val col: Int, val row: Int, val w: Int, val h: Int)

private fun findSpot(grid: Array<BooleanArray>, cols: Int, rows: Int, w: Int, h: Int): Pair<Int, Int>? {
    for (r in 0..(rows - h)) {
        for (c in 0..(cols - w)) {
            var free = true
            for (i in r until r + h) {
                for (j in c until c + w) {
                    if (grid[i][j]) free = false
                }
            }
            if (free) return Pair(r, c)
        }
    }
    return null
}

/**
 * Раскладка по клеткам: каждый элемент встаёт в первое свободное место текущей страницы
 * (слева направо, сверху вниз). Виджеты занимают несколько клеток, поэтому приложения
 * обтекают их как в референсе. Не поместилось: новая страница.
 */
fun packEntries(entries: List<HomeEntry>, cols: Int, rows: Int): List<List<Placed>> {
    val pages = mutableListOf<MutableList<Placed>>()
    val grids = mutableListOf<Array<BooleanArray>>()
    fun newPage() {
        pages.add(mutableListOf())
        grids.add(Array(rows) { BooleanArray(cols) })
    }
    newPage()
    for (e in entries) {
        val w: Int
        val h: Int
        when (e) {
            is HomeEntry.AppE -> {
                w = 1
                h = 1
            }
            is HomeEntry.WidgetE -> {
                w = min(e.w.kind.spanW(cols), cols)
                h = min(e.w.kind.spanH, rows)
            }
        }
        val spot: Pair<Int, Int> = findSpot(grids.last(), cols, rows, w, h) ?: run {
            newPage()
            findSpot(grids.last(), cols, rows, w, h) ?: Pair(0, 0)
        }
        val r = spot.first
        val c = spot.second
        val grid = grids.last()
        for (i in r until min(r + h, rows)) {
            for (j in c until min(c + w, cols)) {
                grid[i][j] = true
            }
        }
        pages.last().add(Placed(e, c, r, w, h))
    }
    return pages
}

@Composable
fun HomeScreen(
    vm: LauncherViewModel,
    homeTick: Int,
    onOpenDrawer: () -> Unit,
    onOpenManager: () -> Unit,
    onMenu: (AppInfo) -> Unit,
    onWidgetMenu: (HomeWidget) -> Unit,
) {
    val d = vm.data
    val byKey = remember(vm.apps) { vm.apps.associateBy { it.key } }
    val entries = d.pinned.mapNotNull { k ->
        if (k.startsWith(WIDGET_PREFIX)) {
            d.widgets[k.removePrefix(WIDGET_PREFIX)]?.let { HomeEntry.WidgetE(it) }
        } else {
            byKey[k]?.let { HomeEntry.AppE(it) }
        }
    }
    val dock = d.dock.mapNotNull { byKey[it] }
    val cols = d.style.columns
    val cellH = (d.style.iconSizeDp + (if (d.style.showLabels) 36 else 20)).dp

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
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                val cellW = maxWidth / cols
                val rows = max(1, ((maxHeight - 22.dp) / cellH).toInt())
                val pages = packEntries(entries, cols, rows)
                val pager = rememberPagerState(pageCount = { pages.size })

                LaunchedEffect(homeTick) {
                    if (homeTick > 0) pager.animateScrollToPage(0)
                }

                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { pageIndex ->
                    val page = pages.getOrNull(pageIndex).orEmpty()
                    Box(Modifier.fillMaxSize()) {
                        for (p in page) {
                            val mod = Modifier
                                .offset(cellW * p.col, cellH * p.row)
                                .size(cellW * p.w, cellH * p.h)
                            when (val e = p.entry) {
                                is HomeEntry.AppE -> AppCell(
                                    app = e.app,
                                    vm = vm,
                                    modifier = mod,
                                    onClick = { vm.launch(e.app) },
                                    onLongClick = { onMenu(e.app) },
                                )
                                is HomeEntry.WidgetE -> WidgetView(
                                    w = e.w,
                                    vm = vm,
                                    modifier = mod.padding(horizontal = 6.dp, vertical = 4.dp),
                                    onLongClick = { onWidgetMenu(e.w) },
                                )
                            }
                        }
                        if (entries.isEmpty() && vm.apps.isNotEmpty()) {
                            Text(
                                "Здесь пусто.\nДолгое нажатие на пустом месте: менеджер.\nСвайп вверх: все приложения.",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 80.dp),
                            )
                        }
                    }
                }

                if (pages.size > 1) {
                    Row(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .clip(CircleShape)
                            .background(GlassFill)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        repeat(pages.size) { i ->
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
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "⌕  Поиск",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF2A2A2C).copy(alpha = 0.55f))
                        .background(GlassFill)
                        .border(0.8.dp, GlassBorder, CircleShape)
                        .clickable { openDrawer() }
                        .padding(horizontal = 22.dp, vertical = 7.dp),
                )
            }

            if (dock.isNotEmpty()) {
                val dockShape = RoundedCornerShape(34.dp)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(dockShape)
                        .then(
                            if (d.style.dockGlass) {
                                Modifier
                                    .background(Color(0xFF2A2A2C).copy(alpha = 0.55f))
                                    .background(GlassFill)
                                    .border(1.dp, GlassBorder, dockShape)
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(Modifier.fillMaxWidth()) {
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
