package com.tvbox.app.data

import com.tvbox.app.data.WatchNextHistoryRepository.Companion.watchNextKey
import com.tvbox.app.domain.WatchHistoryItem
import org.junit.Assert.assertEquals
import org.junit.Test

class WatchNextHistoryRepositoryTest {
    @Test
    fun watchNextKeyCombinesLineAndMovieId() {
        val item = WatchHistoryItem(
            apiLineId = "line-a",
            apiLineName = "线路 A",
            movieId = 42,
            movieName = "测试影片",
            posterUrl = "",
            typeName = "电视剧",
            remarks = "更新至第10集",
            sourceIndex = 0,
            sourceName = "主线路",
            episodeIndex = 1,
            episodeTitle = "第2集",
            episodeUrl = "https://example.com/ep2.m3u8",
            positionMs = 120_000L,
            durationMs = 2_400_000L,
            updatedAtEpochMs = 1_700_000_000_000L,
        )
        assertEquals("line-a:42", item.watchNextKey())
    }
}
