@file:OptIn(ExperimentalFoundationApi::class)

package com.iv.os.launcher

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ====== СТИЛЬ iV-OS: всё, что относится к внешнему виду, собрано здесь ======

val IvAccentDefault = Color(0xFF3DDC6B)

/** Цвета плиток/акцента. */
val TilePalette: List<Int> = listOf(
    0xFF3DDC6BL, 0xFF2D7DFFL, 0xFF7C4DFFL, 0xFFFF4D8DL, 0xFFFF7A1AL, 0xFFFFC21AL,
    0xFF18C8C8L, 0xFF8E8E93L, 0xFF1C1C1EL, 0xFFFFFFFFL,
).map { it.toInt() }

@Composable
fun IvTheme(accent: Color, content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = accent,
        onPrimary = Color.Black,
        secondary = accent,
        background = Color(0xFF0E1012),
        surface = Color(0xFF16181B),
        surfaceVariant = Color(0xFF22252A),
        onSurface = Color(0xFFEDEFF1),
        onSurfaceVariant = Color(0xFFA6ABB2),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

/** Заливка «матового стекла» для карточек, дока и плиток. */
val GlassFill: Brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.08f)))
val IconGloss: Brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.01f)))
val GlassBorder: Brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.06f)))

/** Серый + приподнятая яркость: цветные иконки становятся светло-серыми на стекле. */
private val MonoFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.266f, 0.894f, 0.090f, 0f, 36f,
            0.266f, 0.894f, 0.090f, 0f, 36f,
            0.266f, 0.894f, 0.090f, 0f, 36f,
            0f, 0f, 0f, 1f, 0f,
        )
    )
)

/** Обои: своя картинка или тёмно-зелёный градиент по умолчанию. */
@Composable
fun WallpaperBackground(vm: LauncherViewModel, modifier: Modifier = Modifier, blur: Dp = Dp(0f)) {
    val bmp = vm.wallpaper
    Box(
        modifier
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF4A4A4C), 0.55f to Color(0xFF2B2B2D), 1f to Color(0xFF4B4437)
                )
            )
            .then(if (blur.value > 0f) Modifier.blur(blur) else Modifier)
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** Иконка приложения с учётом формы, своей картинки или плитки. */
@Composable
fun AppIconView(app: AppInfo, vm: LauncherViewModel, size: Dp, modifier: Modifier = Modifier) {
    val data = vm.data
    val ov = data.override(app.key)
    val shape = RoundedCornerShape(percent = data.style.shape.percent)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF26282C)),
        contentAlignment = Alignment.Center,
    ) {
        val custom = ov.iconFile?.let { vm.customBitmap(it) }
        if (custom != null) {
            Image(
                bitmap = custom,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else if (ov.tileColor != null || !ov.tileText.isNullOrEmpty()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(ov.tileColor ?: data.style.accent)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ov.tileText.orEmpty(),
                    color = Color.White,
                    fontSize = (size.value * 0.46f).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        } else if (data.style.mono) {
            // монохромное стекло как в референсе
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFF2A2A2C).copy(alpha = 0.94f))
                    .background(IconGloss)
                    .border(1.dp, GlassBorder, shape),
                contentAlignment = Alignment.Center,
            ) {
                val mono = app.mono
                Image(
                    bitmap = mono ?: app.fg,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(size * 0.08f),
                    contentScale = ContentScale.Fit,
                    colorFilter = if (mono != null) ColorFilter.tint(Color.White.copy(alpha = 0.92f), BlendMode.SrcIn) else MonoFilter,
                )
            }
        } else {
            Image(
                bitmap = app.icon,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** Иконка + подпись, нажатие и долгое нажатие. */
@Composable
fun AppCell(
    app: AppInfo,
    vm: LauncherViewModel,
    modifier: Modifier = Modifier,
    showLabel: Boolean = vm.data.style.showLabels,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, label = "press")
    Column(
        modifier
            .combinedClickable(
                interactionSource = src,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIconView(app, vm, vm.data.style.iconSizeDp.dp, Modifier.scale(scale))
        if (showLabel) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = vm.labelOf(app),
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 6f)),
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

@Composable
fun ColorDots(colors: List<Int>, selected: Int?, onPick: (Int) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (c in colors) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(c))
                    .then(if (c == selected) Modifier.border(3.dp, Color.White, CircleShape) else Modifier)
                    .clickable { onPick(c) }
            )
        }
    }
}
