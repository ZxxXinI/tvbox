package com.tvbox.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformLivePlaybackPolicyTest {
    @Test fun stableProfileIsScopedToTheTwoAffectedSites() {
        val huya = platformLivePlaybackPolicy("huya")
        assertNotNull(huya)
        assertEquals(huya, platformLivePlaybackPolicy(" DOUYIN "))
        listOf("bilibili", "douyu", "kuaishou", "").forEach { assertNull(platformLivePlaybackPolicy(it)) }
    }

    @Test fun rebufferIsLongerThanStartupWithoutExceedingTheBufferRange() {
        val policy = checkNotNull(platformLivePlaybackPolicy("huya"))
        assertTrue(policy.startupBufferMs > 0)
        assertTrue(policy.startupBufferMs < policy.rebufferMs)
        assertTrue(policy.rebufferMs <= policy.minBufferMs)
        assertTrue(policy.minBufferMs <= policy.maxBufferMs)
        assertTrue(policy.hlsTargetOffsetMs >= 2 * policy.rebufferMs)
        assertTrue(policy.recoveryTimeoutMs > policy.rebufferMs)
    }

    @Test fun explicitProtocolSupportsExtensionlessStreams() {
        assertEquals(PlatformLiveFormat.Hls, candidate("hls", "stream?id=42").playbackFormat())
        assertEquals(
            PlatformLiveFormat.Hls,
            candidate("Application/X-MPEGURL; charset=UTF-8", "live?id=42").playbackFormat(),
        )
        assertEquals(PlatformLiveFormat.Flv, candidate("http-flv", "stream?id=42").playbackFormat())
    }

    @Test fun clearPathSuffixOverridesStaleProtocolAndQueryDoesNotAffectDetection() {
        assertEquals(PlatformLiveFormat.Hls, candidate("flv", "channel.M3U8?name=media.flv").playbackFormat())
        assertEquals(PlatformLiveFormat.Flv, candidate("hls", "channel.flv#playlist.m3u8").playbackFormat())
        assertEquals(PlatformLiveFormat.Auto, candidate("", "live?next=playlist.m3u8").playbackFormat())
    }

    @Test fun directPlaybackUsesOnlyHuyaAndDouyinHttpFlv() {
        val flv = candidate("flv", "opaque&id=59")
        assertTrue(flv.supportsDirectFlv("huya"))
        assertTrue(flv.supportsDirectFlv(" DOUYIN "))
        assertFalse(flv.supportsDirectFlv("bilibili"))
        assertFalse(flv.supportsDirectFlv("douyu"))
        assertFalse(flv.copy(url = "rtmp://example.invalid/live.flv").supportsDirectFlv("huya"))
        assertFalse(candidate("flv", "channel.m3u8").supportsDirectFlv("douyin"))
        assertFalse(candidate("", "response").supportsDirectFlv("douyin"))
    }

    private fun candidate(protocol: String, path: String) =
        PlatformLiveStreamCandidate("test", protocol, "https://example.invalid/$path")
}
