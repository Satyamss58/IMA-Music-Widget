package com.music.spotui.data

import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.SimpleCache
import com.music.spotui.cache.ListeningSignals
import com.music.spotui.cache.SmartCacheEvictor
import java.io.File

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object MediaCacheStartup {
    var clearPreviousSession: Boolean = false
        private set

    @Volatile
    var listeningSignals: ListeningSignals? = null
        private set

    @Volatile
    var smartEvictor: SmartCacheEvictor? = null
        private set

    fun prepareSession(context: Context) {
        clearPreviousSession = context.getSharedPreferences("myspoti_prefs", 0).getBoolean("clear_media_on_new_session", false)
    }

    fun open(context: Context, clearPreviousSession: Boolean, limit: Long): SimpleCache {
        val signals = listeningSignals ?: ListeningSignals(
            storeFile = File(context.filesDir, "ima_listening_signals.json"),
        ).also { listeningSignals = it }
        val evictor = SmartCacheEvictor(
            maxBytes = limit,
            signals = signals,
            keyToTrackId = { key -> key.removePrefix("ext:").substringBefore('#') },
        ).also { smartEvictor = it }
        return SimpleCache(File(context.cacheDir, "media"), evictor, StandaloneDatabaseProvider(context)).also { cache ->
            if (clearPreviousSession) {
                try { cache.keys.toList().forEach(cache::removeResource) }
                catch (error: Exception) {
                    cache.release()
                    throw error
                }
            }
        }
    }

    fun recordPlay(trackId: String?) {
        val id = trackId?.trim().orEmpty()
        if (id.isNotBlank()) listeningSignals?.recordPlay(id)
    }

    fun recordCompletion(trackId: String?) {
        val id = trackId?.trim().orEmpty()
        if (id.isNotBlank()) listeningSignals?.recordCompletion(id)
    }

    fun recordSkip(trackId: String?) {
        val id = trackId?.trim().orEmpty()
        if (id.isNotBlank()) listeningSignals?.recordSkip(id)
    }
}
