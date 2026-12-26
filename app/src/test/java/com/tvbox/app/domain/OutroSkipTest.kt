package com.tvbox.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OutroSkipTest {
    @Test fun creditsAreOffByDefaultAndCanBeOverriddenPerTitle() {
        val defaults = AppSettings()
        val key = PlaybackSkipTitle(null, listOf("source:1"))
        assertEquals(0, defaults.outroSkipSeconds(key))
        val global = defaults.copy(defaultOutroSkipSeconds = 60)
        val disabledForTitle = global.withOutroSkipOverride(key, 0)
        assertEquals(0, disabledForTitle.outroSkipSeconds(key))
        assertEquals(60, disabledForTitle.outroSkipSeconds(PlaybackSkipTitle(null, listOf("source:2"))))
        val custom = global.withOutroSkipOverride(key, 45)
        assertEquals(45, custom.outroSkipSeconds(key))
        assertEquals(60, custom.withOutroSkipOverride(key, null).outroSkipSeconds(key))
        assertEquals(MAX_OUTRO_SKIP_SECONDS, global.withOutroSkipOverride(key, 999).outroSkipSeconds(key))
    }

    @Test fun skipsToNextEpisodeOnceAtCutoffThenRearmsForNextMedia() {
        val policy = OutroSkipPolicy()
        assertNull(policy.action(569_999, 600_000, 30, seekable = true, hasNextEpisode = true))
        assertEquals(
            OutroSkipAction.NextEpisode,
            policy.action(570_000, 600_000, 30, seekable = true, hasNextEpisode = true),
        )
        assertNull(policy.action(571_000, 600_000, 30, seekable = true, hasNextEpisode = true))
        policy.beginMedia()
        assertEquals(
            OutroSkipAction.NextEpisode,
            policy.action(570_050, 600_000, 30, seekable = true, hasNextEpisode = true),
        )
    }

    @Test fun endsMovieOrFinalEpisodeAndDoesNotSkipAgainAfterRewind() {
        val policy = OutroSkipPolicy()
        assertEquals(OutroSkipAction.Finish, policy.action(540_000, 600_000, 60, true, false))
        assertNull(policy.action(530_000, 600_000, 60, true, false))
        assertNull(policy.action(540_000, 600_000, 60, true, false))
    }

    @Test fun ignoresDisabledUnknownUnseekableAndOversizedCredits() {
        val policy = OutroSkipPolicy()
        assertNull(policy.action(590_000, 600_000, 0, true, false))
        assertNull(policy.action(590_000, 0, 60, true, false))
        assertNull(policy.action(590_000, 600_000, 60, false, false))
        assertNull(policy.action(59_000, 60_000, 60, true, false))
        assertNull(policy.action(59_000, 60_000, 120, true, false))
        assertNull(policy.action(600_000, 600_000, 60, true, false))
    }

    @Test fun doesNotImmediatelySkipEpisodeWhenIntroAndOutroOverlap() {
        val policy = OutroSkipPolicy()
        assertNull(policy.action(40_000, 60_000, 20, true, true, skippedIntroUntilMs = 40_000))
        assertEquals(
            OutroSkipAction.NextEpisode,
            policy.action(40_000, 60_000, 20, true, true, skippedIntroUntilMs = 30_000),
        )
    }
}
