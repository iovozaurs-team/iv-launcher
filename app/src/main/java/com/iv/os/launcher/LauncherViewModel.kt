package com.iv.os.launcher

import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.AdaptiveIconDrawable
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.MediaStore
import android.util.Base64
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val ICON_PX = 192

/** Рисует иконку на весь квадрат (без системной маски) — форму потом задаёт лаунчер. */
fun Drawable.toIconBitmap(px: Int): Bitmap {
    if (this is AdaptiveIconDrawable) {
        val full = (px * 108f / 72f).roundToInt()
        val bmp = Bitmap.createBitmap(full, full, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = this.background
        val fg = this.foreground
        if (bg != null) {
            bg.setBounds(0, 0, full, full)
            bg.draw(c)
        }
        if (fg != null) {
            fg.setBounds(0, 0, full, full)
            fg.draw(c)
        }
        val off = (full - px) / 2
        return Bitmap.createBitmap(bmp, off, off, px, px)
    }
    return this.toBitmap(px, px)
}

/** Только передний слой адаптивной иконки (для обычных иконок — вся иконка). */
fun Drawable.toForegroundBitmap(px: Int): Bitmap {
    if (this is AdaptiveIconDrawable) return layerBitmap(this.foreground, px)
    return this.toBitmap(px, px)
}

/** Системный монохромный слой (Themed icons, Android 13+), если приложение его отдаёт. */
fun Drawable.toMonoBitmap(px: Int): Bitmap? {
    if (this is AdaptiveIconDrawable) {
        val m = this.monochrome ?: return null
        return layerBitmap(m, px)
    }
    return null
}

private fun layerBitmap(layer: Drawable?, px: Int): Bitmap {
    val full = (px * 108f / 72f).roundToInt()
    val bmp = Bitmap.createBitmap(full, full, Bitmap.Config.ARGB_8888)
    if (layer != null) {
        layer.setBounds(0, 0, full, full)
        layer.draw(Canvas(bmp))
    }
    val off = (full - px) / 2
    return Bitmap.createBitmap(bmp, off, off, px, px)
}

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val ctx: Context = app.applicationContext
    private val sp = ctx.getSharedPreferences("iv_launcher", Context.MODE_PRIVATE)

    var apps by mutableStateOf<List<AppInfo>>(emptyList())
        private set
    var data by mutableStateOf(LauncherData.fromJson(sp.getString("data", null)))
        private set
    var wallpaper by mutableStateOf<ImageBitmap?>(null)
        private set
    var homeTick by mutableIntStateOf(0)

    private val bitmapCache = HashMap<String, ImageBitmap>()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refresh()
        }
    }

    init {
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(ctx, receiver, f, ContextCompat.RECEIVER_EXPORTED)
        loadWallpaper()
        refresh()
    }

    override fun onCleared() {
        runCatching { ctx.unregisterReceiver(receiver) }
        super.onCleared()
    }

    // ---------- чтение ----------

    fun labelOf(app: AppInfo): String = data.override(app.key).label ?: app.label

    fun customBitmap(file: String): ImageBitmap? {
        bitmapCache[file]?.let { return it }
        val b = BitmapFactory.decodeFile(File(mediaDir(), file).path)?.asImageBitmap() ?: return null
        bitmapCache[file] = b
        return b
    }

    private fun mediaDir(): File = File(ctx.filesDir, "media").also { it.mkdirs() }

    private fun toast(s: String) {
        Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()
    }

    // ---------- загрузка приложений ----------

    fun refresh() {
        viewModelScope.launch(Dispatchers.Default) {
            val pm = ctx.packageManager
            val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val list = pm.queryIntentActivities(q, PackageManager.ResolveInfoFlags.of(0L))
                .mapNotNull { ri ->
                    val ai = ri.activityInfo ?: return@mapNotNull null
                    if (ai.packageName == ctx.packageName) return@mapNotNull null
                    val cn = ComponentName(ai.packageName, ai.name)
                    val icon = ri.loadIcon(pm)
                    AppInfo(
                        key = cn.flattenToString(),
                        pkg = ai.packageName,
                        label = ri.loadLabel(pm).toString(),
                        icon = icon.toIconBitmap(ICON_PX).asImageBitmap(),
                        fg = icon.toForegroundBitmap(ICON_PX).asImageBitmap(),
                        mono = icon.toMonoBitmap(ICON_PX)?.asImageBitmap(),
                    )
                }
                .sortedBy { it.label.lowercase() }
            withContext(Dispatchers.Main) {
                apps = list
                ensureFirstRun(list)
            }
        }
    }

    private fun ensureFirstRun(list: List<AppInfo>) {
        if (data.firstRunDone || list.isEmpty()) return
        val pm = ctx.packageManager
        val probes = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        )
        val dock = probes
            .mapNotNull { i ->
                pm.resolveActivity(
                    i, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )?.activityInfo?.packageName
            }
            .mapNotNull { p -> list.firstOrNull { it.pkg == p }?.key }
            .distinct()
            .take(4)
        val pinned = list.filter { it.key !in dock }.take(12).map { it.key }
        update { it.copy(dock = dock, pinned = pinned, firstRunDone = true) }
    }

    // ---------- изменения ----------

    private fun update(block: (LauncherData) -> LauncherData) {
        data = block(data)
        sp.edit().putString("data", data.toJson().toString()).apply()
    }

    fun setLabel(key: String, text: String) =
        update { d -> d.withOverride(key) { it.copy(label = text.ifBlank { null }) } }

    fun setHidden(key: String, hidden: Boolean) =
        update { d -> d.withOverride(key) { it.copy(hidden = hidden) } }

    fun setTileColor(key: String, color: Int) =
        update { d -> d.withOverride(key) { it.copy(tileColor = color, iconFile = null) } }

    fun setTileText(key: String, text: String) =
        update { d -> d.withOverride(key) { it.copy(tileText = text.ifEmpty { null }, iconFile = null) } }

    fun resetIcon(key: String) {
        val old = data.override(key).iconFile
        update { d -> d.withOverride(key) { it.copy(iconFile = null, tileColor = null, tileText = null) } }
        old?.let { File(mediaDir(), it).delete(); bitmapCache.remove(it) }
    }

    fun resetApp(key: String) {
        val old = data.override(key).iconFile
        update { d -> d.withOverride(key) { AppOverride() } }
        old?.let { File(mediaDir(), it).delete(); bitmapCache.remove(it) }
    }

    fun togglePin(key: String) = update { d ->
        d.copy(pinned = if (key in d.pinned) d.pinned - key else d.pinned + key)
    }

    fun toggleDock(key: String) {
        val d = data
        if (key in d.dock) {
            update { it.copy(dock = it.dock - key) }
        } else if (d.dock.size >= 5) {
            toast("В доке максимум 5 приложений")
        } else {
            update { it.copy(dock = it.dock + key) }
        }
    }

    fun setStyle(f: (StyleSettings) -> StyleSettings) = update { it.copy(style = f(it.style)) }

    fun launch(app: AppInfo) {
        val cn = ComponentName.unflattenFromString(app.key) ?: return
        val i = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(cn)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        runCatching { ctx.startActivity(i) }
    }

    // ---------- изображения ----------

    private fun decodeScaled(uri: Uri, maxSide: Int): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { dec, info, _ ->
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val s = max(1, max(info.size.width, info.size.height) / maxSide)
            dec.setTargetSampleSize(s)
        }

    private fun decodeSquare(uri: Uri, size: Int): Bitmap {
        val src = decodeScaled(uri, size * 2)
        val side = min(src.width, src.height)
        val sq = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        return Bitmap.createScaledBitmap(sq, size, size, true)
    }

    fun setIconFromUri(key: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = runCatching { decodeSquare(uri, 256) }.getOrNull()
            if (bmp == null) {
                withContext(Dispatchers.Main) { toast("Не удалось открыть картинку") }
                return@launch
            }
            val name = "icon_${System.currentTimeMillis()}.png"
            File(mediaDir(), name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            withContext(Dispatchers.Main) {
                val old = data.override(key).iconFile
                update { d -> d.withOverride(key) { it.copy(iconFile = name, tileColor = null, tileText = null) } }
                old?.let { File(mediaDir(), it).delete(); bitmapCache.remove(it) }
            }
        }
    }

    fun setWallpaperFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = runCatching { decodeScaled(uri, 2200) }.getOrNull()
            if (bmp == null) {
                withContext(Dispatchers.Main) { toast("Не удалось открыть картинку") }
                return@launch
            }
            val name = "wall_${System.currentTimeMillis()}.jpg"
            File(mediaDir(), name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            withContext(Dispatchers.Main) {
                val old = data.style.wallpaperFile
                update { it.copy(style = it.style.copy(wallpaperFile = name)) }
                old?.let { File(mediaDir(), it).delete() }
                wallpaper = bmp.asImageBitmap()
            }
        }
    }

    fun clearWallpaper() {
        val old = data.style.wallpaperFile
        update { it.copy(style = it.style.copy(wallpaperFile = null)) }
        old?.let { File(mediaDir(), it).delete() }
        wallpaper = null
    }

    private fun loadWallpaper() {
        val n = data.style.wallpaperFile
        if (n == null) {
            wallpaper = null
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val b = BitmapFactory.decodeFile(File(mediaDir(), n).path)?.asImageBitmap()
            withContext(Dispatchers.Main) { wallpaper = b }
        }
    }

    // ---------- резервная копия ----------

    fun exportBackup(uri: Uri) {
        val snapshot = data
        viewModelScope.launch(Dispatchers.IO) {
            val files = JSONObject()
            val names = snapshot.overrides.values.mapNotNull { it.iconFile } +
                listOfNotNull(snapshot.style.wallpaperFile)
            for (n in names) {
                val f = File(mediaDir(), n)
                if (f.exists()) files.put(n, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
            }
            val out = JSONObject()
            out.put("version", 1)
            out.put("data", snapshot.toJson())
            out.put("files", files)
            val ok = runCatching {
                ctx.contentResolver.openOutputStream(uri)!!.use { it.write(out.toString().toByteArray()) }
            }.isSuccess
            withContext(Dispatchers.Main) {
                toast(if (ok) "Резервная копия сохранена" else "Не удалось сохранить файл")
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = runCatching {
                val text = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                val o = JSONObject(text)
                val files = o.optJSONObject("files")
                if (files != null) {
                    for (n in files.keys()) {
                        File(mediaDir(), File(n).name)
                            .writeBytes(Base64.decode(files.getString(n), Base64.DEFAULT))
                    }
                }
                LauncherData.fromObject(o.getJSONObject("data"))
            }
            withContext(Dispatchers.Main) {
                val nd = res.getOrNull()
                if (nd == null) {
                    toast("Не удалось прочитать файл")
                } else {
                    bitmapCache.clear()
                    update { nd.copy(firstRunDone = true) }
                    loadWallpaper()
                    toast("Настройки восстановлены")
                }
            }
        }
    }
}
