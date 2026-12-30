package com.music.spotui.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import app.myspoti.engine.R
import com.music.spotui.data.preferences.WidgetPrefs

/**
 * Home screen widget (4×2, resizable down to 2×2):
 * - Top section: album art, song name, artist/album, music quality badge, and playback controls.
 * - Bottom-left section: Up Next queue (up to 5 tappable songs on 4×2).
 * - Bottom-right section: synced lyrics (up to 7 lines filling the card cleanly).
 * Users can swap the bottom sections, toggle quality/lyrics/artwork, and customize font & size
 * in Settings → Home screen widgets.
 */
class DashboardWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        MusicWidgetHub.onWidgetUpdated(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        MusicWidgetHub.onWidgetUpdated(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        MusicWidgetHub.onWidgetRemoved(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (!MusicWidgetHub.handleAction(context, intent)) {
            super.onReceive(context, intent)
        }
    }

    companion object {
        private const val DARK_ICON_TINT = 0xFF0E0E11.toInt()
        private const val REQ_PREV = 301
        private const val REQ_PLAY = 302
        private const val REQ_NEXT = 303
        private const val REQ_SKIP_BASE = 310
        private const val REQ_OPEN = 305

        private data class QueueRowIds(val rowId: Int, val numId: Int, val titleId: Int, val artistId: Int)

        private val EXTRA_QUEUE_ROWS = listOf(
            QueueRowIds(R.id.widget_next_row_1, R.id.widget_next_num_1, R.id.widget_next_title_1, R.id.widget_next_artist_1),
            QueueRowIds(R.id.widget_next_row_2, R.id.widget_next_num_2, R.id.widget_next_title_2, R.id.widget_next_artist_2),
            QueueRowIds(R.id.widget_next_row_3, R.id.widget_next_num_3, R.id.widget_next_title_3, R.id.widget_next_artist_3),
            QueueRowIds(R.id.widget_next_row_4, R.id.widget_next_num_4, R.id.widget_next_title_4, R.id.widget_next_artist_4),
        )

        fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val s = MusicWidgetHub.currentSnapshot()
            val showCover = WidgetPrefs.showCover
            val cover = if (showCover) MusicWidgetHub.currentCoverBitmap() else null
            val nextCover = if (showCover) MusicWidgetHub.nextCoverBitmap() else null
            val wideViews = buildViews(context, s, cover, nextCover, compact = false)
            val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val compactViews = buildViews(context, s, cover, nextCover, compact = true)
                RemoteViews(
                    mapOf(
                        SizeF(140f, 110f) to compactViews,
                        SizeF(250f, 110f) to wideViews,
                    ),
                )
            } else {
                wideViews
            }
            manager.updateAppWidget(ids, views)
        }

        internal fun buildViews(
            context: Context,
            s: MusicWidgetHub.Snapshot,
            cover: android.graphics.Bitmap?,
            nextCover: android.graphics.Bitmap?,
            compact: Boolean,
        ): RemoteViews {
            val swapped = WidgetPrefs.swapDashboardSections
            val layout = when {
                compact && swapped -> R.layout.widget_dashboard_compact_swapped
                compact -> R.layout.widget_dashboard_compact
                swapped -> R.layout.widget_dashboard_swapped
                else -> R.layout.widget_dashboard
            }
            val showLyrics = WidgetPrefs.showLyrics
            val currentLyric = if (showLyrics) {
                MusicWidgetHub.lyricLineOrFallback(context, s)
            } else {
                context.getString(R.string.widget_lyrics_disabled)
            }
            val upcoming = s.upcomingList()
            val next = upcoming.getOrNull(0)
            return RemoteViews(context.packageName, layout).apply {
                MusicWidgetHub.setStyledText(
                    this,
                    R.id.widget_title,
                    s.title.ifBlank { context.getString(R.string.app_name) },
                    if (compact) 11.5f else 14f,
                )
                if (cover != null) {
                    setImageViewBitmap(R.id.widget_cover, cover)
                } else {
                    setImageViewResource(R.id.widget_cover, R.mipmap.ic_launcher)
                }
                MusicWidgetHub.bindQualityBadge(
                    views = this,
                    badge = s.quality,
                    containerId = R.id.widget_quality_pill,
                    iconId = R.id.widget_quality_icon,
                    textId = R.id.widget_quality_text,
                    compact = compact,
                )
                setImageViewResource(R.id.widget_play, MusicWidgetHub.playPauseIcon(s.playing))
                setInt(R.id.widget_play, "setColorFilter", DARK_ICON_TINT)
                setOnClickPendingIntent(
                    R.id.widget_play,
                    MusicWidgetHub.broadcastIntent(context, DashboardWidget::class.java, MusicWidgetHub.ACTION_TOGGLE, REQ_PLAY),
                )

                // Up Next track 1.
                if (next != null) {
                    MusicWidgetHub.setStyledText(this, R.id.widget_next_title, next.title, if (compact) 10f else 11.5f)
                    MusicWidgetHub.setStyledText(this, R.id.widget_next_artist, next.artist, if (compact) 8.5f else 9.5f)
                    setOnClickPendingIntent(
                        R.id.widget_next_section,
                        MusicWidgetHub.broadcastIntent(context, DashboardWidget::class.java, MusicWidgetHub.skipActionForIndex(0), REQ_SKIP_BASE),
                    )
                } else {
                    MusicWidgetHub.setStyledText(this, R.id.widget_next_title, context.getString(R.string.widget_up_next_empty), if (compact) 10f else 11.5f)
                    MusicWidgetHub.setStyledText(this, R.id.widget_next_artist, "", if (compact) 8.5f else 9.5f)
                    MusicWidgetHub.openAppIntent(context, REQ_OPEN)?.let { open ->
                        setOnClickPendingIntent(R.id.widget_next_section, open)
                    }
                }

                // Active lyric line.
                MusicWidgetHub.setStyledText(this, R.id.widget_lyric_current, currentLyric, if (compact) 10f else 12f)

                if (!compact) {
                    MusicWidgetHub.setStyledText(this, R.id.widget_subtitle, WidgetFormat.formatArtistAndAlbum(s.artist, s.album), 11f)
                    MusicWidgetHub.setStyledText(this, R.id.widget_up_next_header, context.getString(R.string.widget_up_next_label), 9f)
                    MusicWidgetHub.setStyledText(this, R.id.widget_lyrics_header, context.getString(R.string.widget_lyrics_label), 9f)

                    setOnClickPendingIntent(
                        R.id.widget_previous,
                        MusicWidgetHub.broadcastIntent(context, DashboardWidget::class.java, MusicWidgetHub.ACTION_PREVIOUS, REQ_PREV),
                    )
                    setOnClickPendingIntent(
                        R.id.widget_next,
                        MusicWidgetHub.broadcastIntent(context, DashboardWidget::class.java, MusicWidgetHub.ACTION_NEXT, REQ_NEXT),
                    )
                    if (nextCover != null && next != null) {
                        setImageViewBitmap(R.id.widget_next_cover, nextCover)
                    } else {
                        setImageViewResource(R.id.widget_next_cover, R.mipmap.ic_launcher)
                    }

                    // Tracks 2..5 — each row taps to skip straight to that queued track.
                    EXTRA_QUEUE_ROWS.forEachIndexed { idx, rowIds ->
                        val qIndex = idx + 1
                        val entry = upcoming.getOrNull(qIndex)
                        if (entry != null && entry.title.isNotBlank()) {
                            setViewVisibility(rowIds.rowId, View.VISIBLE)
                            MusicWidgetHub.setStyledText(this, rowIds.numId, (qIndex + 1).toString(), 10f)
                            MusicWidgetHub.setStyledText(this, rowIds.titleId, entry.title, 10.5f)
                            MusicWidgetHub.setStyledText(this, rowIds.artistId, entry.artist, 9f)
                            setOnClickPendingIntent(
                                rowIds.rowId,
                                MusicWidgetHub.broadcastIntent(
                                    context,
                                    DashboardWidget::class.java,
                                    MusicWidgetHub.skipActionForIndex(qIndex),
                                    REQ_SKIP_BASE + qIndex,
                                ),
                            )
                        } else {
                            setViewVisibility(rowIds.rowId, View.GONE)
                        }
                    }

                    // Surrounding 6 lyric lines (prev2, prev, next, next2, next3, next4) filling the card cleanly.
                    val showSurrounding = showLyrics && s.lyrics.current.isNotBlank() && !s.ad
                    bindLyricLine(this, R.id.widget_lyric_prev2, s.lyrics.prev2, 9.5f, showSurrounding)
                    bindLyricLine(this, R.id.widget_lyric_prev, s.lyrics.prev, 10f, showSurrounding)
                    bindLyricLine(this, R.id.widget_lyric_next, s.lyrics.next, 10f, showSurrounding)
                    bindLyricLine(this, R.id.widget_lyric_next2, s.lyrics.next2, 9.5f, showSurrounding)
                    bindLyricLine(this, R.id.widget_lyric_next3, s.lyrics.next3, 9.5f, showSurrounding)
                    bindLyricLine(this, R.id.widget_lyric_next4, s.lyrics.next4, 9.5f, showSurrounding)
                }

                MusicWidgetHub.openAppIntent(context, REQ_OPEN)?.let { open ->
                    setOnClickPendingIntent(R.id.widget_root, open)
                    setOnClickPendingIntent(R.id.widget_header_section, open)
                    setOnClickPendingIntent(R.id.widget_lyrics_section, open)
                    if (!compact) setOnClickPendingIntent(R.id.widget_next_container, open)
                }
            }
        }

        private fun bindLyricLine(views: RemoteViews, id: Int, text: String, baseSp: Float, show: Boolean) {
            if (show && text.isNotBlank()) {
                MusicWidgetHub.setStyledText(views, id, text, baseSp)
                views.setViewVisibility(id, View.VISIBLE)
            } else {
                views.setViewVisibility(id, View.GONE)
            }
        }
    }
}
