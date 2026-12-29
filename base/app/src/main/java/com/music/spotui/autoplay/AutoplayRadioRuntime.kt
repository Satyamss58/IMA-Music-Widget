package com.music.spotui.autoplay

import com.music.spotui.data.entity.SongsModel
import com.music.spotui.di.Graph
import java.io.File

/**
 * Process-wide Endless Autoplay Radio runtime with lazy disk persistence
 * (gracefully falls back to in-memory storage during unit tests).
 */
object AutoplayRadioRuntime {
    val engine: EndlessAutoplayRadio by lazy {
        val file = runCatching { File(Graph.app.filesDir, "ima_autoplay_radio.json") }.getOrNull()
        EndlessAutoplayRadio(storeFile = file)
    }

    private val artistSplitRegex = Regex("""\s*(?:,|&|\bfeat\.?|\bft\.?)\s*""", RegexOption.IGNORE_CASE)

    fun parseArtists(label: String?): List<String> =
        label.orEmpty()
            .split(artistSplitRegex)
            .map { it.trim() }
            .filter { it.isNotBlank() }

    fun markPlayed(uri: String?, artistLabel: String? = null) {
        val norm = uri?.trim().orEmpty()
        if (norm.isBlank()) return
        engine.markPlayed(norm, parseArtists(artistLabel).firstOrNull())
    }

    fun onSkip(
        uri: String?,
        artistLabel: String?,
        positionMs: Long,
        durationMs: Long,
    ): Boolean {
        val norm = uri?.trim().orEmpty()
        if (!norm.startsWith(EndlessAutoplayRadio.SPOTIFY_TRACK_PREFIX)) return false
        return engine.recordFastSkip(norm, parseArtists(artistLabel), positionMs, durationMs)
    }

    fun onCompletion(uri: String?, artistLabel: String?) {
        val norm = uri?.trim().orEmpty()
        if (!norm.startsWith(EndlessAutoplayRadio.SPOTIFY_TRACK_PREFIX)) return
        engine.recordCompletion(norm, parseArtists(artistLabel))
    }

    fun <T> pickNext(
        items: List<T>,
        seedUri: String?,
        uriOf: (T) -> String,
        artistsOf: (T) -> List<String>,
        excludeUris: Set<String> = emptySet(),
    ): T? {
        if (items.isEmpty()) return null
        val byUri = LinkedHashMap<String, T>(items.size)
        val candidates = ArrayList<EndlessAutoplayRadio.Candidate>(items.size)
        for (item in items) {
            val uri = uriOf(item).trim()
            if (uri.isBlank() || byUri.containsKey(uri)) continue
            byUri[uri] = item
            candidates.add(EndlessAutoplayRadio.Candidate(uri, artistsOf(item)))
        }
        val picked = engine.selectNext(candidates, seedUri = seedUri, excludeUris = excludeUris)
        return picked?.let { byUri[it.uri] }
    }

    fun rankSongs(songs: List<SongsModel>, seedUri: String? = null): List<SongsModel> {
        if (songs.isEmpty()) return emptyList()
        val byUri = LinkedHashMap<String, SongsModel>(songs.size)
        val candidates = ArrayList<EndlessAutoplayRadio.Candidate>(songs.size)
        val passthrough = ArrayList<SongsModel>()
        for (song in songs) {
            val id = song.spotifyTrackId.trim()
            if (id.isBlank()) {
                passthrough.add(song)
                continue
            }
            val uri = EndlessAutoplayRadio.SPOTIFY_TRACK_PREFIX + id
            if (!byUri.containsKey(uri)) {
                byUri[uri] = song
                candidates.add(EndlessAutoplayRadio.Candidate(uri, parseArtists(song.singer)))
            }
        }
        val ranked = engine.selectCandidates(candidates, seedUri = seedUri, limit = candidates.size)
            .mapNotNull { byUri[it.uri] }
        val combined = ranked + passthrough
        return combined.ifEmpty { songs }
    }
}
