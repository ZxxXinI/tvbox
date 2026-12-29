package com.tvbox.app.data

import com.tvbox.app.domain.WatchHistoryItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchNextHistoryRepositoryTest {
    @Test
    fun syncsOnlyTenNewestUnfinishedItemsAndEvictsOldRows() {
        val store = Store()
        val sync = WatchNextSynchronizer(store)
        sync.sync(listOf(item(1)))
        val history = (1..11).map(::item) + listOf(
            item(12).copy(positionMs = 380_000),
            item(13).copy(positionMs = 0),
            item(14).copy(durationMs = 0),
        )
        sync.sync(history)
        assertEquals(((3..11).toList() + 14).toSet(), store.cards.values.map { it.movieId }.toSet())
    }

    @Test
    fun deletingOrClearingHistoryRemovesItsCards() = runBlocking {
        val store = Store()
        val repository = WatchNextHistoryRepository(History(), WatchNextSynchronizer(store))
        repository.saveProgress(item(1))
        repository.saveProgress(item(2))
        assertEquals(2, store.cards.size)
        repository.deleteItem(item(1))
        assertEquals(listOf(2), store.cards.values.map { it.movieId })
        repository.clearHistory()
        assertTrue(store.cards.isEmpty())
    }

    @Test
    fun throttlesSmallForwardProgressButUpdatesMetadataEpisodeAndRewind() {
        val store = Store()
        val sync = WatchNextSynchronizer(store)
        val item = item(1)
        sync.sync(listOf(item))
        sync.sync(listOf(item.copy(positionMs = 179_999)))
        assertEquals(0, store.updated)
        sync.sync(listOf(item.copy(positionMs = 180_000)))
        sync.sync(listOf(item.copy(positionMs = 170_000)))
        sync.sync(listOf(item.copy(positionMs = 171_000, movieName = "Renamed", posterUrl = "https://example.com/poster")))
        sync.sync(listOf(item.copy(positionMs = 172_000, episodeIndex = 1, durationMs = 500_000)))
        assertEquals(4, store.updated)
        assertEquals(1, store.cards.values.single().metadata.episodeIndex)
        assertEquals(500_000L, store.cards.values.single().metadata.durationMs)
    }

    @Test
    fun retriesRejectedWritesAndRefreshesExistingCardsAfterRestart() {
        val store = Store().apply { reject = true }
        val sync = WatchNextSynchronizer(store)
        val item = item(1)
        sync.sync(listOf(item))
        assertTrue(store.cards.isEmpty())
        store.reject = false
        sync.sync(listOf(item))
        store.reject = true
        sync.sync(listOf(item.copy(positionMs = 180_000)))
        assertEquals(120_000L, store.cards.values.single().positionMs)
        store.reject = false
        sync.sync(listOf(item.copy(positionMs = 175_000)))
        assertEquals(175_000L, store.cards.values.single().positionMs)
        WatchNextSynchronizer(store).sync(listOf(item.copy(positionMs = 180_000)))
        assertEquals(180_000L, store.cards.values.single().positionMs)
    }

    @Test
    fun keysKeepSameMovieIdsFromDifferentSourcesSeparateAndDuplicateRowsAreRemoved() {
        val store = Store()
        val sync = WatchNextSynchronizer(store)
        sync.sync(listOf(item(1), item(1).copy(apiLineId = "line-b")))
        store.insert(store.cards.values.first())
        sync.sync(listOf(item(1), item(1).copy(apiLineId = "line-b")))
        assertEquals(listOf("line-a:1", "line-b:1"), store.cards.values.map { it.key })
    }

    private fun item(id: Int) = WatchHistoryItem(
        apiLineId = "line-a", apiLineName = "Provider", movieId = id, movieName = "Film $id",
        posterUrl = "", typeName = "Series", remarks = "", sourceIndex = 0, sourceName = "Line",
        episodeIndex = 0, episodeTitle = "Episode 1", episodeUrl = "https://example.com/ep1.m3u8",
        positionMs = 120_000, durationMs = 400_000, updatedAtEpochMs = id.toLong(),
    )

    private class Store : WatchNextStore {
        private var nextId = 0L
        var reject = false
        var updated = 0
        val cards = linkedMapOf<Long, WatchNextCard>()
        override fun rows() = cards.map { (id, card) -> WatchNextRow(id, card.key) }
        override fun insert(card: WatchNextCard): Long? = if (reject) null else (++nextId).also { cards[it] = card }
        override fun update(id: Long, card: WatchNextCard): Boolean {
            if (reject || id !in cards) return false
            cards[id] = card
            updated++
            return true
        }
        override fun delete(id: Long) = cards.remove(id) != null
    }

    private class History : HistoryRepository {
        private val items = mutableListOf<WatchHistoryItem>()
        override suspend fun getHistory() = items.toList()
        override suspend fun saveProgress(item: WatchHistoryItem): List<WatchHistoryItem> {
            items.removeAll { it.watchNextKey() == item.watchNextKey() }
            items.add(item)
            return getHistory()
        }
        override suspend fun deleteItem(item: WatchHistoryItem): List<WatchHistoryItem> {
            items.removeAll { it.watchNextKey() == item.watchNextKey() }
            return getHistory()
        }
        override suspend fun clearHistory(): List<WatchHistoryItem> {
            items.clear()
            return getHistory()
        }
    }
}
