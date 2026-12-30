package com.music.spotui.widget

import android.app.Application
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.test.core.app.ApplicationProvider
import app.myspoti.engine.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies every home screen widget layout actually inflates through Android's RemoteViews
 * (catching disallowed classes like `<View>` that cause "Can't load widget" on real launchers).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class WidgetInflationTest {

    @Test fun allWidgetLayoutsInflateViaRemoteViews() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val parent = FrameLayout(context)
        val layouts = listOf(
            R.layout.widget_now_playing,
            R.layout.widget_compact_player,
            R.layout.widget_quality_lyrics,
            R.layout.widget_quality_lyrics_wide,
            R.layout.widget_dashboard,
            R.layout.widget_dashboard_swapped,
            R.layout.widget_dashboard_compact,
            R.layout.widget_dashboard_compact_swapped,
        )
        for (layoutId in layouts) {
            val view = RemoteViews(context.packageName, layoutId).apply(context, parent)
            assertNotNull("Failed to inflate layout $layoutId", view)
        }
    }

    @Test fun lyricFallbackNeverDuplicatesArtistOrAlbum() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val s = MusicWidgetHub.Snapshot(
            title = "Ye Tune Kya Kiya",
            artist = "Pritam, Javed Bashir",
            album = "Once Upon a Time in Mumbaai Dobara",
            lyricsStatus = MusicWidgetHub.LyricsStatus.NONE,
        )
        val fallback = MusicWidgetHub.lyricLineOrFallback(context, s)
        assertEquals(context.getString(R.string.widget_lyrics_none), fallback)
        assertNotEquals(s.artist, fallback)
        assertNotEquals(s.album, fallback)
    }
}
