package com.music.spotui.lossless

import java.io.File
import java.io.FileInputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight container header inspector for downloaded/local FLAC and ALAC files.
 * Reads at most 64 KB off the UI thread and caches parsed results per path.
 */
object LosslessHeaderProbe {
    private const val MAX_HEADER_BYTES = 65_536
    private val cache = ConcurrentHashMap<String, String>()

    fun inspectFile(path: String): StreamAudioHeader? {
        val file = File(path)
        if (!file.isFile || !file.canRead()) return null
        val bytes = runCatching {
            FileInputStream(file).use { input ->
                val cap = minOf(file.length(), MAX_HEADER_BYTES.toLong()).toInt().coerceAtLeast(0)
                val buf = ByteArray(cap)
                var readTotal = 0
                while (readTotal < cap) {
                    val n = input.read(buf, readTotal, cap - readTotal)
                    if (n <= 0) break
                    readTotal += n
                }
                if (readTotal == cap) buf else buf.copyOf(readTotal)
            }
        }.getOrNull() ?: return null
        return FlacReader.parseHeader(bytes) ?: AlacReader.parseHeader(bytes)
    }

    fun summaryForPath(path: String): String? {
        if (path.isBlank()) return null
        cache[path]?.let { return it.ifEmpty { null } }
        val header = inspectFile(path)
        val label = header?.let(::formatSummary).orEmpty()
        if (cache.size > 128) cache.clear()
        cache[path] = label
        return label.ifEmpty { null }
    }

    fun formatSummary(h: StreamAudioHeader): String {
        val rate = if (h.sampleRateHz % 1000 == 0) "${h.sampleRateHz / 1000} kHz"
        else "%.1f kHz".format(Locale.US, h.sampleRateHz / 1000.0)
        val tier = if (h.isHiResHeader) "Hi-Res container" else "Lossless container"
        return "${h.codec.name} · ${h.bitsPerSample}-bit · $rate ($tier)"
    }
}
