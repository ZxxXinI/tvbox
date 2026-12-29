package com.tvbox.app.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.tv.TvContract
import android.media.tv.TvContract.WatchNextPrograms
import android.net.Uri
import android.provider.BaseColumns
import android.util.Log
import com.tvbox.app.domain.WatchHistoryItem
import com.tvbox.app.domain.continueWatching
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class WatchNextHistoryRepository(
    private val delegate: HistoryRepository,
    private val synchronizer: WatchNextSynchronizer,
) : HistoryRepository {
    private val mutex = Mutex()
    private var reportedError = false

    override suspend fun getHistory() = change { getHistory() }
    override suspend fun saveProgress(item: WatchHistoryItem) = change { saveProgress(item) }
    override suspend fun deleteItem(item: WatchHistoryItem) = change { deleteItem(item) }
    override suspend fun clearHistory() = change { clearHistory() }

    private suspend fun change(operation: suspend HistoryRepository.() -> List<WatchHistoryItem>) = mutex.withLock {
        val history = delegate.operation()
        withContext(Dispatchers.IO) {
            try {
                synchronizer.sync(history)
                reportedError = false
            } catch (error: RuntimeException) {
                if (error is CancellationException) throw error
                if (!reportedError) Log.w("TVBoxWatchNext", "Could not synchronize Watch Next", error)
                reportedError = true
            }
        }
        history
    }

    companion object {
        fun forDevice(context: Context, delegate: HistoryRepository): HistoryRepository {
            val app = context.applicationContext
            if (!app.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
                app.packageManager.resolveContentProvider(TvContract.AUTHORITY, 0) == null
            ) return delegate
            return WatchNextHistoryRepository(delegate, WatchNextSynchronizer(AndroidWatchNextStore(app)))
        }
    }
}

internal data class WatchNextMetadata(
    val title: String,
    val posterUrl: String,
    val description: String,
    val episodeIndex: Int,
    val episodeTitle: String,
    val durationMs: Long,
)

internal data class WatchNextCard(
    val key: String,
    val apiLineId: String,
    val movieId: Int,
    val updatedAtEpochMs: Long,
    val positionMs: Long,
    val metadata: WatchNextMetadata,
)

internal data class WatchNextRow(val id: Long, val key: String)

internal interface WatchNextStore {
    fun rows(): List<WatchNextRow>
    fun insert(card: WatchNextCard): Long?
    fun update(id: Long, card: WatchNextCard): Boolean
    fun delete(id: Long): Boolean
}

internal fun WatchHistoryItem.watchNextKey() = "$apiLineId:$movieId"

internal class WatchNextSynchronizer(private val store: WatchNextStore) {
    private data class Synced(val id: Long, val card: WatchNextCard)
    private val lastSynced = mutableMapOf<String, Synced>()

    fun sync(history: List<WatchHistoryItem>) {
        val wanted = history.continueWatching(10).associateBy { it.watchNextKey() }
        val existing = store.rows().groupBy(WatchNextRow::key)
        lastSynced.keys.retainAll(wanted.keys)
        for ((key, rows) in existing) {
            // Keep at most one row per item, and do not touch non-TVBox rows.
            val obsolete = if (key in wanted) rows.drop(1) else rows
            obsolete.forEach { store.delete(it.id) }
        }
        for ((key, item) in wanted) {
            val card = WatchNextCard(
                key, item.apiLineId, item.movieId, item.updatedAtEpochMs, item.positionMs,
                WatchNextMetadata(
                    item.movieName, item.posterUrl,
                    listOf(item.episodeTitle, item.sourceName, item.apiLineName)
                        .filter(String::isNotBlank).joinToString(" · "),
                    item.episodeIndex, item.episodeTitle, item.durationMs,
                ),
            )
            val id = existing[key]?.firstOrNull()?.id
            val previous = lastSynced[key]?.takeIf { it.id == id }?.card
            if (previous != null && previous.metadata == card.metadata &&
                card.positionMs >= previous.positionMs && card.positionMs - previous.positionMs < 60_000L
            ) continue
            val writtenId = if (id == null) store.insert(card) else id.takeIf { store.update(it, card) }
            if (writtenId != null) lastSynced[key] = Synced(writtenId, card)
            else lastSynced.remove(key)
        }
    }
}

private class AndroidWatchNextStore(private val context: Context) : WatchNextStore {
    private val resolver = context.contentResolver
    private val table = WatchNextPrograms.CONTENT_URI

    override fun rows(): List<WatchNextRow> = checkNotNull(resolver.query(
        table,
        arrayOf(BaseColumns._ID, WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID, WatchNextPrograms.COLUMN_PACKAGE_NAME),
        null, null, null,
    )) { "TV provider did not return a cursor" }.use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                if (cursor.getString(2) != context.packageName) continue
                val key = cursor.getString(1) ?: continue
                add(WatchNextRow(cursor.getLong(0), key))
            }
        }
    }

    override fun insert(card: WatchNextCard): Long? =
        resolver.insert(table, values(card))?.lastPathSegment?.toLongOrNull()

    override fun update(id: Long, card: WatchNextCard): Boolean =
        resolver.update(TvContract.buildWatchNextProgramUri(id), values(card), null, null) > 0

    override fun delete(id: Long): Boolean =
        resolver.delete(TvContract.buildWatchNextProgramUri(id), null, null) > 0

    private fun values(card: WatchNextCard) = ContentValues().apply {
        val resumeUri = Uri.Builder().scheme("tvbox").authority("resume")
            .appendQueryParameter("line", card.apiLineId)
            .appendQueryParameter("id", card.movieId.toString()).build()
        val intentUri = Intent(Intent.ACTION_VIEW, resumeUri).setPackage(context.packageName)
            .toUri(Intent.URI_INTENT_SCHEME)
        val metadata = card.metadata
        put(WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID, card.key)
        put(WatchNextPrograms.COLUMN_TYPE, WatchNextPrograms.TYPE_MOVIE)
        put(WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE, WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE)
        put(WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS, card.updatedAtEpochMs)
        put(WatchNextPrograms.COLUMN_TITLE, metadata.title)
        put(WatchNextPrograms.COLUMN_SHORT_DESCRIPTION, metadata.description)
        put(WatchNextPrograms.COLUMN_INTENT_URI, intentUri)
        val poster = metadata.posterUrl.takeIf { it.startsWith("https://") || it.startsWith("http://") }
        put(WatchNextPrograms.COLUMN_POSTER_ART_URI, poster)
        put(WatchNextPrograms.COLUMN_POSTER_ART_ASPECT_RATIO, WatchNextPrograms.ASPECT_RATIO_2_3)
        put(WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS, card.positionMs.asMediaMillis())
        put(WatchNextPrograms.COLUMN_DURATION_MILLIS, metadata.durationMs.asMediaMillis())
    }

    private fun Long.asMediaMillis(): Int = coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
}
