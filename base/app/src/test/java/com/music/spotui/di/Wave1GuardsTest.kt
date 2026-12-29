package com.music.spotui.di

import com.music.spotui.playcount.PageAdFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Wave1GuardsTest {
    @Test fun detects30sPreviewForFullTrack() {
        val r = PlaybackDurationGuard.check(catalogDurationMs = 210_000L, streamDurationMs = 30_000L)
        assertEquals(PlaybackDurationGuard.Verdict.LIKELY_PREVIEW, r.verdict)
        assertTrue(r.shouldSkipSource)
    }

    @Test fun acceptsMatchingDuration() {
        val r = PlaybackDurationGuard.check(catalogDurationMs = 210_000L, streamDurationMs = 212_000L)
        assertEquals(PlaybackDurationGuard.Verdict.OK, r.verdict)
        assertFalse(r.shouldSkipSource)
    }

    @Test fun recoveryPolicyHandles403And429() {
        assertEquals(PlaybackRecoveryPolicy.Action.RE_RESOLVE_STREAM, PlaybackRecoveryPolicy.decide(403, false, false, 0).action)
        assertEquals(PlaybackRecoveryPolicy.Action.BACKOFF_AND_RETRY, PlaybackRecoveryPolicy.decide(429, false, false, 1).action)
        assertEquals(PlaybackRecoveryPolicy.Action.FALLBACK_NEXT_SOURCE, PlaybackRecoveryPolicy.decide(403, false, false, 3).action)
    }

    @Test fun pageAdFilterRemovesSponsoredItemsOnly() {
        val out = PageAdFilter.filter(
            items = listOf("ad_1" to "track", "trk_1" to "track", "trk_2" to "sponsored"),
            idOf = { it.first },
            typeOf = { it.second },
        )
        assertEquals(listOf("trk_1" to "track"), out)
    }
}
