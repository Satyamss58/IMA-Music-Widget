package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.di.Graph
import com.music.spotui.widget.MusicWidgetHub

/**
 * User preferences for IMA's home screen widgets (1×1 Mini, 2×1 Quality & Lyrics, 4×2 Dashboard).
 * Every change immediately saves and redraws placed widgets.
 */
object WidgetPrefs {
    private const val PREF_NAME = "widget_prefs"
    private const val KEY_SHOW_QUALITY = "show_quality"
    private const val KEY_SHOW_LYRICS = "show_lyrics"
    private const val KEY_SWAP_DASHBOARD = "swap_dashboard_sections"
    private const val KEY_SHOW_COVER = "show_cover"
    private const val KEY_FONT = "font_family"
    private const val KEY_FONT_SIZE = "font_size"

    enum class WidgetFont(val id: String, val family: String) {
        DEFAULT("default", "sans-serif"),
        SERIF("serif", "serif"),
        MONOSPACE("monospace", "monospace"),
        CONDENSED("condensed", "sans-serif-condensed");

        companion object {
            fun fromId(id: String?): WidgetFont = entries.firstOrNull { it.id == id } ?: DEFAULT
        }
    }

    enum class WidgetFontSize(val id: String, val scale: Float) {
        SMALL("small", 0.85f),
        NORMAL("normal", 1.0f),
        LARGE("large", 1.15f),
        XLARGE("xlarge", 1.30f);

        companion object {
            fun fromId(id: String?): WidgetFontSize = entries.firstOrNull { it.id == id } ?: NORMAL
        }
    }

    private fun prefs(c: Context) = c.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    private fun readBool(key: String, default: Boolean): Boolean =
        runCatching { prefs(Graph.app).getBoolean(key, default) }.getOrDefault(default)

    private fun readString(key: String): String? =
        runCatching { prefs(Graph.app).getString(key, null) }.getOrNull()

    var showQuality by mutableStateOf(readBool(KEY_SHOW_QUALITY, true))
        private set

    var showLyrics by mutableStateOf(readBool(KEY_SHOW_LYRICS, true))
        private set

    /** When true, places Lyrics on the bottom-left and Up Next on the bottom-right in the 4×2 / 2×2 Dashboard. */
    var swapDashboardSections by mutableStateOf(readBool(KEY_SWAP_DASHBOARD, false))
        private set

    var showCover by mutableStateOf(readBool(KEY_SHOW_COVER, true))
        private set

    var font by mutableStateOf(WidgetFont.fromId(readString(KEY_FONT)))
        private set

    var fontSize by mutableStateOf(WidgetFontSize.fromId(readString(KEY_FONT_SIZE)))
        private set

    fun setShowQuality(context: Context, value: Boolean) {
        showQuality = value
        prefs(context).edit().putBoolean(KEY_SHOW_QUALITY, value).apply()
        MusicWidgetHub.onPrefsChanged(context)
    }

    fun setShowLyrics(context: Context, value: Boolean) {
        showLyrics = value
        prefs(context).edit().putBoolean(KEY_SHOW_LYRICS, value).apply()
        MusicWidgetHub.onPrefsChanged(context)
    }

    fun setSwapDashboardSections(context: Context, value: Boolean) {
        swapDashboardSections = value
        prefs(context).edit().putBoolean(KEY_SWAP_DASHBOARD, value).apply()
        MusicWidgetHub.onPrefsChanged(context)
    }

    fun setShowCover(context: Context, value: Boolean) {
        showCover = value
        prefs(context).edit().putBoolean(KEY_SHOW_COVER, value).apply()
        MusicWidgetHub.onPrefsChanged(context)
    }

    fun setFont(context: Context, value: WidgetFont) {
        font = value
        prefs(context).edit().putString(KEY_FONT, value.id).apply()
        MusicWidgetHub.onPrefsChanged(context)
    }

    fun setFontSize(context: Context, value: WidgetFontSize) {
        fontSize = value
        prefs(context).edit().putString(KEY_FONT_SIZE, value.id).apply()
        MusicWidgetHub.onPrefsChanged(context)
    }
}
