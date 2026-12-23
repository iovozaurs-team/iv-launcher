package com.iv.os.launcher

import androidx.compose.ui.graphics.ImageBitmap
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.min

/** Приложение из системы. key = ComponentName.flattenToString(). */
data class AppInfo(
    val key: String,
    val pkg: String,
    val label: String,
    val icon: ImageBitmap,        // полная иконка без маски
    val fg: ImageBitmap,          // только передний слой (для монохромного стекла)
    val mono: ImageBitmap?,       // системный монохромный слой (Themed icons), если есть
)

/** Пользовательские изменения одного приложения. */
data class AppOverride(
    val label: String? = null,
    val iconFile: String? = null,   // свой PNG из галереи
    val tileColor: Int? = null,     // или цветная плитка
    val tileText: String? = null,   // с символом/эмодзи
    val hidden: Boolean = false,
) {
    val isEmpty: Boolean
        get() = label == null && iconFile == null && tileColor == null && tileText == null && !hidden
}

enum class IconShape(val title: String, val percent: Int) {
    CIRCLE("Круг", 50),
    SQUIRCLE("Сквиркл", 32),
    ROUNDED("iV", 22),
    SQUARE("Квадрат", 8),
}

data class StyleSettings(
    val shape: IconShape = IconShape.ROUNDED,
    val iconSizeDp: Int = 60,
    val columns: Int = 4,
    val showLabels: Boolean = true,
    val dim: Float = 0.08f,
    val drawerBlurDp: Int = 24,
    val accent: Int = 0xFF3DDC6B.toInt(),
    val wallpaperFile: String? = null,
    val dockGlass: Boolean = true,
    val mono: Boolean = true,
)

/** Виджеты главного экрана. */
enum class WidgetKind(val title: String) {
    PHOTO_WIDE("Фото широкое"),
    PHOTO_SQUARE("Фото квадратное"),
    CLOCK("Часы и дата"),
    BATTERY("Батарея");

    val isPhoto: Boolean get() = this == PHOTO_WIDE || this == PHOTO_SQUARE

    /** Ширина в клетках сетки. */
    fun spanW(cols: Int): Int = when (this) {
        PHOTO_WIDE, CLOCK -> cols
        else -> min(2, cols)
    }

    /** Высота в клетках сетки. */
    val spanH: Int get() = 2
}

data class HomeWidget(
    val id: String,
    val kind: WidgetKind,
    val file: String? = null,
    val caption: String? = null,
)

/** В списке pinned виджеты хранятся как "widget:<id>", приложения как ключ компонента. */
const val WIDGET_PREFIX = "widget:"

data class LauncherData(
    val overrides: Map<String, AppOverride> = emptyMap(),
    val pinned: List<String> = emptyList(),
    val dock: List<String> = emptyList(),
    val widgets: Map<String, HomeWidget> = emptyMap(),
    val style: StyleSettings = StyleSettings(),
    val firstRunDone: Boolean = false,
    val version: Int = 0,
) {
    fun override(key: String): AppOverride = overrides[key] ?: AppOverride()

    fun withOverride(key: String, f: (AppOverride) -> AppOverride): LauncherData {
        val n = f(override(key))
        val m = overrides.toMutableMap()
        if (n.isEmpty) m.remove(key) else m[key] = n
        return copy(overrides = m)
    }

    fun toJson(): JSONObject {
        val ov = JSONObject()
        for ((k, v) in overrides) {
            val o = JSONObject()
            v.label?.let { o.put("label", it) }
            v.iconFile?.let { o.put("iconFile", it) }
            v.tileColor?.let { o.put("tileColor", it) }
            v.tileText?.let { o.put("tileText", it) }
            o.put("hidden", v.hidden)
            ov.put(k, o)
        }
        val wd = JSONObject()
        for ((id, w) in widgets) {
            val o = JSONObject()
            o.put("kind", w.kind.name)
            w.file?.let { o.put("file", it) }
            w.caption?.let { o.put("caption", it) }
            wd.put(id, o)
        }
        val st = JSONObject()
        st.put("shape", style.shape.name)
        st.put("iconSizeDp", style.iconSizeDp)
        st.put("columns", style.columns)
        st.put("showLabels", style.showLabels)
        st.put("dim", style.dim.toDouble())
        st.put("drawerBlurDp", style.drawerBlurDp)
        st.put("accent", style.accent)
        style.wallpaperFile?.let { st.put("wallpaperFile", it) }
        st.put("dockGlass", style.dockGlass)
        st.put("mono", style.mono)

        val root = JSONObject()
        root.put("firstRunDone", firstRunDone)
        root.put("version", version)
        root.put("pinned", JSONArray(pinned))
        root.put("dock", JSONArray(dock))
        root.put("overrides", ov)
        root.put("widgets", wd)
        root.put("style", st)
        return root
    }

    companion object {
        fun fromJson(s: String?): LauncherData = try {
            if (s.isNullOrBlank()) LauncherData() else fromObject(JSONObject(s))
        } catch (e: Exception) {
            LauncherData()
        }

        fun fromObject(o: JSONObject): LauncherData {
            fun strList(a: JSONArray?): List<String> {
                val r = mutableListOf<String>()
                if (a != null) for (i in 0 until a.length()) r.add(a.getString(i))
                return r
            }

            val ov = mutableMapOf<String, AppOverride>()
            val oo = o.optJSONObject("overrides")
            if (oo != null) {
                for (k in oo.keys()) {
                    val v = oo.getJSONObject(k)
                    ov[k] = AppOverride(
                        label = v.optString("label").takeIf { it.isNotEmpty() },
                        iconFile = v.optString("iconFile").takeIf { it.isNotEmpty() },
                        tileColor = if (v.has("tileColor")) v.getInt("tileColor") else null,
                        tileText = v.optString("tileText").takeIf { it.isNotEmpty() },
                        hidden = v.optBoolean("hidden", false),
                    )
                }
            }

            val wd = mutableMapOf<String, HomeWidget>()
            val wo = o.optJSONObject("widgets")
            if (wo != null) {
                for (id in wo.keys()) {
                    val v = wo.getJSONObject(id)
                    val kind = runCatching { WidgetKind.valueOf(v.optString("kind")) }.getOrNull() ?: continue
                    wd[id] = HomeWidget(
                        id = id,
                        kind = kind,
                        file = v.optString("file").takeIf { it.isNotEmpty() },
                        caption = v.optString("caption").takeIf { it.isNotEmpty() },
                    )
                }
            }

            val d = StyleSettings()
            val st = o.optJSONObject("style")
            val style = if (st == null) d else StyleSettings(
                shape = runCatching { IconShape.valueOf(st.optString("shape")) }.getOrDefault(d.shape),
                iconSizeDp = st.optInt("iconSizeDp", d.iconSizeDp),
                columns = st.optInt("columns", d.columns),
                showLabels = st.optBoolean("showLabels", d.showLabels),
                dim = st.optDouble("dim", d.dim.toDouble()).toFloat(),
                drawerBlurDp = st.optInt("drawerBlurDp", d.drawerBlurDp),
                accent = st.optInt("accent", d.accent),
                wallpaperFile = st.optString("wallpaperFile").takeIf { it.isNotEmpty() },
                dockGlass = st.optBoolean("dockGlass", d.dockGlass),
                mono = st.optBoolean("mono", d.mono),
            )

            return LauncherData(
                overrides = ov,
                pinned = strList(o.optJSONArray("pinned")),
                dock = strList(o.optJSONArray("dock")),
                widgets = wd,
                style = style,
                firstRunDone = o.optBoolean("firstRunDone", false),
                version = o.optInt("version", 0),
            )
        }
    }
}
