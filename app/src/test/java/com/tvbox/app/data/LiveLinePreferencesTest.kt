package com.tvbox.app.data

import com.tvbox.app.domain.LiveChannel
import com.tvbox.app.domain.LiveChannelLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveLinePreferencesTest {
    private val first = LiveChannelLine("First", "https://test.invalid/first")
    private val favorite = LiveChannelLine(
        "Backup", "https://test.invalid/live", mapOf("Referer" to "https://test.invalid/", "User-Agent" to "TVBox"), "video/mp2t",
    )
    private val channel = LiveChannel(1, "Local", "News", listOf(first, favorite))

    @Test
    fun preferenceSurvivesReopenAndFollowsRequestAcrossReordering() {
        val entries = mutableMapOf<String, String>()
        fun reopen() = LiveLinePreferences(entries::get) { key, value -> entries[key] = value }
        reopen().recordStableLine("tv-source", channel, 1)
        val renamed = favorite.copy(name = "Renamed", headers = favorite.headers.entries.reversed().associate { it.toPair() })
        val reordered = channel.copy(number = 7, lines = listOf(renamed, first))

        assertEquals(0, reopen().preferredIndex("tv-source", reordered))
        assertNull(reopen().preferredIndex("tv-source", channel.copy(lines = listOf(first))))
        assertNull(reopen().preferredIndex("tv-source", channel.copy(lines = listOf(favorite.copy(headers = emptyMap())))))
        assertNull(reopen().preferredIndex("tv-source", channel.copy(lines = listOf(favorite.copy(mimeType = null)))))
    }

    @Test
    fun preferencesAreIndependentForSourcesGroupsAndChannels() {
        val preferences = LiveLinePreferences.inMemory()
        preferences.recordStableLine("source-a", channel, 1)
        assertNull(preferences.preferredIndex("source-b", channel))
        assertNull(preferences.preferredIndex(null, channel))
        assertNull(preferences.preferredIndex("source-a", channel.copy(groupName = "International")))
        assertNull(preferences.preferredIndex("source-a", channel.copy(name = "Another channel")))
        preferences.recordStableLine("source-a", channel, 0)
        assertEquals(0, preferences.preferredIndex("source-a", channel))
    }
}
