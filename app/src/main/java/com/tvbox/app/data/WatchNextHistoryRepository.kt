package com.tvbox.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.tvprovider.media.tv.TvContractCompat
import androidx.tvprovider.media.tv.WatchNextProgram
import com.tvbox.app.domain.WatchHistoryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 观看历史 → Android TV 主屏「接下来播放」（Watch Next）。
 *
 * 包在原来的历史仓库外面：每次保存进度 / 清空历史后，把最近看的几部片同步到系统的 Watch Next 行；
 * 主屏上点一条会用 tvbox://resume?line=…&id=… 打开 App，从上次的线路、集数、进度接着播。
 * 系统只让每个 App 读写自己写进去的条目，用 internalProviderId（线路:影片 id）对应。
 */
class WatchNextHistoryRepository(
    context: Context,
    private val delegate: HistoryRepository,
) : HistoryRepository {
    private val appContext = context.applicationContext
    private val syncLock = Any()
    private val lastSynced = mutableMapOf<String, Pair<Int, Long>>() // key → (集数, 进度)，进度变化不大就不重写

    override suspend fun getHistory(): List<WatchHistoryItem> {
        val history = delegate.getHistory()
        sync(history) // 启动读历史时也同步一次，已有的观看历史马上出现在主屏；没变化的条目会跳过
        return history
    }

    override suspend fun saveProgress(item: WatchHistoryItem): List<WatchHistoryItem> {
        val history = delegate.saveProgress(item)
        sync(history)
        return history
    }

    override suspend fun deleteItem(item: WatchHistoryItem): List<WatchHistoryItem> {
        val history = delegate.deleteItem(item)
        sync(history) // 主屏「接下来播放」里也一起删掉
        return history
    }

    override suspend fun clearHistory(): List<WatchHistoryItem> {
        val history = delegate.clearHistory()
        sync(history)
        return history
    }

    private suspend fun sync(history: List<WatchHistoryItem>) = withContext(Dispatchers.IO) {
        synchronized(syncLock) {
            runCatching { syncNow(history) }
                .onFailure { Log.w(TAG, "同步主屏「接下来播放」失败", it) } // 不支持的设备 / 权限问题都不影响看片
        }
    }

    @SuppressLint("RestrictedApi")
    private fun syncNow(history: List<WatchHistoryItem>) {
        val wanted = history.sortedByDescending { it.updatedAtEpochMs }.take(MAX_ITEMS).associateBy { it.watchNextKey() }
        val existing = queryOwnPrograms() // key → 系统里的行 id
        // 历史里已经没有的（被清空 / 挤出最近 N 部）从主屏删掉
        existing.filterKeys { it !in wanted }.forEach { (key, id) ->
            appContext.contentResolver.delete(TvContractCompat.buildWatchNextProgramUri(id), null, null)
            lastSynced.remove(key)
        }
        wanted.forEach { (key, item) ->
            val id = existing[key]
            val previous = lastSynced[key]
            if (id != null && previous != null && previous.first == item.episodeIndex &&
                kotlin.math.abs(previous.second - item.positionMs) < MIN_POSITION_CHANGE_MS
            ) {
                return@forEach
            }
            val values = buildProgram(item).toContentValues()
            if (id == null) {
                appContext.contentResolver.insert(TvContractCompat.WatchNextPrograms.CONTENT_URI, values)
            } else {
                appContext.contentResolver.update(TvContractCompat.buildWatchNextProgramUri(id), values, null, null)
            }
            lastSynced[key] = item.episodeIndex to item.positionMs
        }
    }

    @SuppressLint("RestrictedApi")
    private fun queryOwnPrograms(): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        appContext.contentResolver.query(
            TvContractCompat.WatchNextPrograms.CONTENT_URI,
            arrayOf(TvContractCompat.WatchNextPrograms._ID, TvContractCompat.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID),
            null, null, null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val key = cursor.getString(1) ?: continue
                result[key] = cursor.getLong(0)
            }
        }
        return result
    }

    @SuppressLint("RestrictedApi")
    private fun buildProgram(item: WatchHistoryItem): WatchNextProgram {
        val description = listOf(item.episodeTitle, item.sourceName, item.apiLineName).filter { it.isNotBlank() }.joinToString(" · ")
        return WatchNextProgram.Builder()
            .setType(TvContractCompat.PreviewPrograms.TYPE_MOVIE)
            .setWatchNextType(TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE)
            .setLastEngagementTimeUtcMillis(item.updatedAtEpochMs)
            .setTitle(item.movieName)
            .setDescription(description)
            .setPosterArtUri(item.posterUrl.takeIf { it.isNotBlank() }?.let(Uri::parse))
            .setPosterArtAspectRatio(TvContractCompat.PreviewPrograms.ASPECT_RATIO_2_3)
            .setLastPlaybackPositionMillis(item.positionMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            .setDurationMillis(item.durationMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            .setInternalProviderId(item.watchNextKey())
            .setIntentUri(resumeUri(item))
            .build()
    }

    companion object {
        private const val TAG = "TVBoxWatchNext"
        private const val MAX_ITEMS = 10
        private const val MIN_POSITION_CHANGE_MS = 60_000L

        fun WatchHistoryItem.watchNextKey(): String = "$apiLineId:$movieId"

        /** 主屏点击后打开的地址，MainActivity 解析后调用“从历史继续播放”。 */
        fun resumeUri(item: WatchHistoryItem): Uri = Uri.Builder()
            .scheme("tvbox")
            .authority("resume")
            .appendQueryParameter("line", item.apiLineId)
            .appendQueryParameter("id", item.movieId.toString())
            .build()
    }
}
