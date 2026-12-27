package com.music.spotui.autoplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EndlessAutoplayRadioTest {

    @Test
    fun respectsRepeatQueueRadioAndDataSaverPrecedence() {
        val radio = EndlessAutoplayRadio()
        assertTrue(radio.shouldRefill(autoplayEnabled = true, repeatMode = 0, queuedCount = 0, nextUpCount = 0))
        assertFalse(radio.shouldRefill(autoplayEnabled = false, repeatMode = 0, queuedCount = 0, nextUpCount = 0))
        assertFalse(radio.shouldRefill(autoplayEnabled = true, repeatMode = 1, queuedCount = 0, nextUpCount = 0))
        assertFalse(radio.shouldRefill(autoplayEnabled = true, repeatMode = 2, queuedCount = 0, nextUpCount = 0))
        assertFalse(radio.shouldRefill(autoplayEnabled = true, repeatMode = 0, queuedCount = 1, nextUpCount = 0))
        assertFalse(radio.shouldRefill(autoplayEnabled = true, repeatMode = 0, queuedCount = 0, nextUpCount = 2))
        assertFalse(radio.shouldRefill(autoplayEnabled = true, repeatMode = 0, queuedCount = 0, nextUpCount = 0, isLiveRadio = true))
        assertFalse(radio.shouldRefill(autoplayEnabled = true, repeatMode = 0, queuedCount = 0, nextUpCount = 0, isDataSaver = true))
    }

    @Test
    fun fastSkipPenaltyDemotesArtistAndPersistsAcrossReloads() {
        var now = 1_700_000_000_000L
        val tmp = File.createTempFile("autoplay_penalties", ".json").apply { delete() }
        try {
            val radio = EndlessAutoplayRadio(storeFile = tmp, clockMs = { now })
            assertTrue(radio.recordFastSkip("spotify:track:s1", listOf("Skipped Artist"), positionMs = 5_000L, durationMs = 200_000L))
            assertTrue(radio.recordFastSkip("spotify:track:s2", listOf("Skipped Artist"), positionMs = 8_000L, durationMs = 180_000L))
            assertFalse(radio.recordFastSkip("spotify:track:s3", listOf("Late Skip"), positionMs = 90_000L, durationMs = 180_000L))

            val reloaded = EndlessAutoplayRadio(storeFile = tmp, clockMs = { now })
            assertTrue(reloaded.isArtistSuppressed("skipped artist"))
            assertFalse(reloaded.isArtistSuppressed("Late Skip"))

            val picked = reloaded.selectNext(
                candidates = listOf(
                    EndlessAutoplayRadio.Candidate("spotify:track:a1", listOf("Skipped Artist")),
                    EndlessAutoplayRadio.Candidate("spotify:track:b1", listOf("Fresh Artist")),
                ),
                seedUri = "spotify:track:seed",
            )
            assertEquals("spotify:track:b1", picked?.uri)

            // Penalty decays after 28 days (two half-lives)
            now += 28L * 86_400_000L
            assertFalse(reloaded.isArtistSuppressed("Skipped Artist"))
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun zeroDuplicateSessionHistoryAndGracefulFallback() {
        val radio = EndlessAutoplayRadio()
        radio.markPlayed("spotify:track:1", primaryArtist = "Artist A")
        radio.recordFastSkip("spotify:track:x1", listOf("Artist B"), 3_000L, 180_000L)
        radio.recordFastSkip("spotify:track:x2", listOf("Artist B"), 4_000L, 180_000L)

        val selected = radio.selectCandidates(
            candidates = listOf(
                EndlessAutoplayRadio.Candidate("spotify:track:1", listOf("Artist A")),
                EndlessAutoplayRadio.Candidate("spotify:track:seed", listOf("Artist C")),
                EndlessAutoplayRadio.Candidate("spotify:episode:9", listOf("Pod")),
                EndlessAutoplayRadio.Candidate("spotify:track:2", listOf("Artist B")),
                EndlessAutoplayRadio.Candidate("spotify:track:2", listOf("Artist B")),
            ),
            seedUri = "spotify:track:seed",
            limit = 5,
        )
        // Falls back to fresh track even if its artist is suppressed, never stalls or duplicates
        assertEquals(listOf("spotify:track:2"), selected.map { it.uri })
    }
}
