package com.tvbox.app.domain

import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class IntroSkipTest {
    @Test fun defaultsAndOverridesRoundTripWithoutChangingHistory() {
        val key = PlaybackSkipTitle(null, listOf("source:1"))
        val global = AppSettings(defaultIntroSkipSeconds = 90)
        assertEquals(0, AppSettings().introSkipSeconds(key))
        assertEquals(90, global.introSkipSeconds(key))
        val disabled = global.withIntroSkipOverride(key, 0)
        assertEquals(0, disabled.introSkipSeconds(key))
        assertEquals(90, disabled.introSkipSeconds(PlaybackSkipTitle(null, listOf("other:1"))))
        val custom = global.withIntroSkipOverride(key, 35)
        assertEquals(35, custom.introSkipSeconds(key))
        assertEquals(90, custom.withIntroSkipOverride(key, null).introSkipSeconds(key))
        assertEquals(custom.introSkipOverrides,
            Json.decodeFromString<Map<String, Int>>(Json.encodeToString(custom.introSkipOverrides)))
        assertEquals(600, global.withIntroSkipOverride(key, 900).introSkipSeconds(key))
        assertEquals(0, global.withIntroSkipOverride(key, -1).introSkipSeconds(key))
    }

    @Test fun appliesOnceAndManualRewindDoesNotRearm() {
        val p = IntroSkipPolicy()
        p.begin(true, 90)
        assertEquals(90_000L, p.target(0, 600_000, true))
        assertNull(p.target(0, 600_000, true))
        p.begin(true, 90)
        p.cancel()
        assertNull(p.target(0, 600_000, true))
    }

    @Test fun resumingDoesNotRearmTheIntroEvenAcrossASourceSwitchAtZero() {
        val p = IntroSkipPolicy()
        p.onPlaylistLoaded(sameEpisode = false, fromStart = false, seconds = 90)
        p.onPlaylistLoaded(sameEpisode = true, fromStart = false, seconds = 90)
        assertNull(p.target(0, 600_000, true))
        assertNull(p.target(10_000, 600_000, true))
    }

    @Test fun anUnplayedIntroSurvivesAFailedSourceButDoesNotRunTwice() {
        val p = IntroSkipPolicy()
        p.onPlaylistLoaded(sameEpisode = false, fromStart = true, seconds = 30)
        assertNull(p.target(0, -1, false))
        p.onPlaylistLoaded(sameEpisode = true, fromStart = false, seconds = 60)
        assertEquals(30_000L, p.target(0, 600_000, true))
        p.onPlaylistLoaded(sameEpisode = true, fromStart = false, seconds = 60)
        assertNull(p.target(0, 600_000, true))
        p.onPlaylistLoaded(sameEpisode = false, fromStart = true, seconds = 60)
        assertEquals(60_000L, p.target(0, 600_000, true))
    }

    @Test fun waitsForTimelineAndIgnoresShortOrUnseekableMedia() {
        val p = IntroSkipPolicy()
        p.begin(true, 90)
        assertNull(p.target(0, -1, false))
        assertEquals(90_000L, p.target(100, 600_000, true))
        p.begin(true, 90)
        assertNull(p.target(0, 90_000, true))
        p.begin(true, 90)
        assertNull(p.target(0, 600_000, false))
        p.begin(true, 90)
        assertNull(p.target(95_000, 600_000, true))
        assertNull(p.target(0, 600_000, true))
    }

    @Test fun newEpisodeGetsNewSnapshot() {
        val p = IntroSkipPolicy()
        p.begin(true, 30)
        assertEquals(30_000L, p.target(0, 600_000, true))
        p.begin(true, 60)
        assertEquals(60_000L, p.target(0, 600_000, true))
        p.begin(true, 0)
        assertNull(p.target(0, 600_000, true))
    }
}
