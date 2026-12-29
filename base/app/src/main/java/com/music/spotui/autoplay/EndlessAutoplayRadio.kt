package com.music.spotui.autoplay

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.LinkedHashSet
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

/**
 * Endless Autoplay Radio engine with persisted fast-skip artist penalty learning,
 * zero-duplicate session history, and strict queue/repeat precedence guards.
 */
class EndlessAutoplayRadio(
    private val storeFile: File? = null,
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val halfLifeDays: Double = 14.0,
    private val maxSessionHistory: Int = 250,
    private val maxArtistEntries: Int = 1024,
) {
    @Serializable
    data class ArtistRecord(
        val artistKey: String,
        val fastSkips: Int = 0,
        val completions: Int = 0,
        val lastUpdatedMs: Long = 0L,
    )

    data class Candidate(
        val uri: String,
        val artists: List<String> = emptyList(),
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val artistRecords = ConcurrentHashMap<String, ArtistRecord>()
    private val recentFile: File? = storeFile?.let { File(it.parentFile, "${it.nameWithoutExtension}_recent.json") }
    private val sessionLock = Any()
    private val sessionPlayed = LinkedHashSet<String>()
    @Volatile
    private var lastArtistKey: String? = null

    init {
        load()
        loadRecent()
    }

    /**
     * Queue & repeat precedence guard: never hijack repeat modes, pending user queue,
     * live FM radio, or data-saver sessions.
     */
    fun shouldRefill(
        autoplayEnabled: Boolean,
        repeatMode: Int,
        queuedCount: Int,
        nextUpCount: Int,
        isLiveRadio: Boolean = false,
        isDataSaver: Boolean = false,
    ): Boolean = autoplayEnabled &&
        repeatMode == 0 &&
        queuedCount <= 0 &&
        nextUpCount <= 0 &&
        !isLiveRadio &&
        !isDataSaver

    /**
     * True when the user skips early enough to signal disinterest without penalizing
     * near-complete plays of short tracks/interludes.
     */
    fun isFastSkip(positionMs: Long, durationMs: Long): Boolean {
        if (positionMs < 0L || positionMs > FAST_SKIP_MAX_MS) return false
        return durationMs <= 0L || positionMs < (durationMs * FAST_SKIP_FRACTION).toLong()
    }

    fun markPlayed(trackUri: String, primaryArtist: String? = null) {
        val norm = trackUri.trim()
        if (norm.isBlank()) return
        synchronized(sessionLock) {
            sessionPlayed.remove(norm)
            sessionPlayed.add(norm)
            while (sessionPlayed.size > maxSessionHistory) {
                val oldest = sessionPlayed.iterator().next()
                sessionPlayed.remove(oldest)
            }
        }
        primaryArtist?.let(::normalizeArtist)?.takeIf { it.isNotBlank() }?.let {
            lastArtistKey = it
        }
        saveRecent()
    }

    fun hasPlayedInSession(trackUri: String): Boolean = synchronized(sessionLock) {
        trackUri.trim() in sessionPlayed
    }

    fun resetSession() {
        synchronized(sessionLock) {
            sessionPlayed.clear()
        }
        lastArtistKey = null
        saveRecent()
    }

    fun recordFastSkip(
        trackUri: String,
        artists: List<String>,
        positionMs: Long,
        durationMs: Long,
    ): Boolean {
        markPlayed(trackUri)
        if (!isFastSkip(positionMs, durationMs)) return false
        val keys = artists.map(::normalizeArtist).filter { it.isNotBlank() }.distinct()
        if (keys.isEmpty()) return false
        val now = clockMs()
        for (key in keys) {
            artistRecords.compute(key) { _, prev ->
                (prev ?: ArtistRecord(key)).copy(
                    fastSkips = (prev?.fastSkips ?: 0) + 1,
                    lastUpdatedMs = now,
                )
            }
        }
        trimIfNeeded()
        save()
        return true
    }

    fun recordCompletion(trackUri: String, artists: List<String>) {
        markPlayed(trackUri, artists.firstOrNull())
        val keys = artists.map(::normalizeArtist).filter { it.isNotBlank() }.distinct()
        if (keys.isEmpty()) return
        val now = clockMs()
        for (key in keys) {
            artistRecords.compute(key) { _, prev ->
                (prev ?: ArtistRecord(key)).copy(
                    completions = (prev?.completions ?: 0) + 1,
                    lastUpdatedMs = now,
                )
            }
        }
        trimIfNeeded()
        save()
    }

    fun artistPenalty(artist: String): Double {
        val key = normalizeArtist(artist)
        if (key.isBlank()) return 0.0
        val rec = artistRecords[key] ?: return 0.0
        val raw = max(0.0, rec.fastSkips * SKIP_WEIGHT - rec.completions * COMPLETION_RECOVERY)
        if (raw <= 0.0) return 0.0
        val ageDays = max(0.0, (clockMs() - rec.lastUpdatedMs) / MS_PER_DAY)
        val decay = exp(-LN_2 * ageDays / halfLifeDays)
        return raw * decay
    }

    fun isArtistSuppressed(artist: String): Boolean = artistPenalty(artist) >= SUPPRESS_THRESHOLD

    /**
     * Filters duplicates & already-played session tracks, demotes fast-skipped artists
     * while preserving recommendation order among healthy picks, and falls back to the
     * least-penalized fresh track instead of stalling in silence.
     */
    fun selectCandidates(
        candidates: List<Candidate>,
        seedUri: String? = null,
        excludeUris: Set<String> = emptySet(),
        limit: Int = 10,
    ): List<Candidate> {
        if (limit <= 0 || candidates.isEmpty()) return emptyList()
        val seen = HashSet<String>(excludeUris.size + 16)
        seedUri?.trim()?.takeIf { it.isNotBlank() }?.let(seen::add)
        excludeUris.mapTo(seen) { it.trim() }
        synchronized(sessionLock) { seen.addAll(sessionPlayed) }

        val fresh = ArrayList<Candidate>(candidates.size)
        for (c in candidates) {
            val uri = c.uri.trim()
            if (!uri.startsWith(SPOTIFY_TRACK_PREFIX)) continue
            if (!seen.add(uri)) continue
            fresh.add(c.copy(uri = uri))
        }
        if (fresh.isEmpty()) return emptyList()

        val scored = fresh.mapIndexed { idx, cand ->
            val maxPen = cand.artists.maxOfOrNull(::artistPenalty) ?: 0.0
            val sameAsLast = lastArtistKey != null &&
                cand.artists.any { normalizeArtist(it) == lastArtistKey }
            val penalty = maxPen + if (sameAsLast) BACK_TO_BACK_PENALTY else 0.0
            Triple(cand, maxPen >= SUPPRESS_THRESHOLD, penalty to idx)
        }

        val healthy = scored.filterNot { it.second }
            .sortedWith(compareBy<Triple<Candidate, Boolean, Pair<Double, Int>>> { it.third.first }.thenBy { it.third.second })
            .map { it.first }

        if (healthy.size >= limit) return healthy.take(limit)

        val fallback = scored.filter { it.second }
            .sortedWith(compareBy<Triple<Candidate, Boolean, Pair<Double, Int>>> { it.third.first }.thenBy { it.third.second })
            .map { it.first }

        return (healthy + fallback).take(limit)
    }

    fun selectNext(
        candidates: List<Candidate>,
        seedUri: String? = null,
        excludeUris: Set<String> = emptySet(),
    ): Candidate? = selectCandidates(candidates, seedUri, excludeUris, limit = 1).firstOrNull()

    fun save() {
        val file = storeFile ?: return
        runCatching {
            val payload = json.encodeToString(artistRecords.values.toList())
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(payload)
            if (!tmp.renameTo(file)) {
                file.writeText(payload)
                tmp.delete()
            }
        }
    }

    private fun load() {
        val file = storeFile ?: return
        if (!file.isFile) return
        runCatching {
            val items = json.decodeFromString<List<ArtistRecord>>(file.readText())
            for (item in items) {
                if (item.artistKey.isNotBlank()) artistRecords[item.artistKey] = item
            }
        }.onFailure {
            artistRecords.clear()
        }
    }

    private fun saveRecent() {
        val file = recentFile ?: return
        val snapshot = synchronized(sessionLock) { sessionPlayed.toList() }
        runCatching {
            val payload = json.encodeToString(snapshot)
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(payload)
            if (!tmp.renameTo(file)) {
                file.writeText(payload)
                tmp.delete()
            }
        }
    }

    private fun loadRecent() {
        val file = recentFile ?: return
        if (!file.isFile) return
        runCatching {
            val items = json.decodeFromString<List<String>>(file.readText())
            synchronized(sessionLock) {
                for (uri in items.takeLast(maxSessionHistory)) {
                    val norm = uri.trim()
                    if (norm.startsWith(SPOTIFY_TRACK_PREFIX)) sessionPlayed.add(norm)
                }
            }
        }
    }

    private fun trimIfNeeded() {
        if (artistRecords.size <= maxArtistEntries) return
        val dropCount = artistRecords.size - maxArtistEntries
        artistRecords.values
            .sortedBy { it.lastUpdatedMs }
            .take(dropCount)
            .forEach { artistRecords.remove(it.artistKey) }
    }

    private fun normalizeArtist(artist: String): String = artist.trim().lowercase()

    companion object {
        const val SPOTIFY_TRACK_PREFIX = "spotify:track:"
        const val FAST_SKIP_MAX_MS = 20_000L
        const val FAST_SKIP_FRACTION = 0.25
        const val SKIP_WEIGHT = 1.5
        const val COMPLETION_RECOVERY = 0.6
        const val SUPPRESS_THRESHOLD = 2.8
        const val BACK_TO_BACK_PENALTY = 0.4
        private const val MS_PER_DAY = 86_400_000.0
        private val LN_2 = ln(2.0)
    }
}
