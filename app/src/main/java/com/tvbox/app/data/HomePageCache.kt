package com.tvbox.app.data

import android.content.Context
import com.tvbox.app.domain.Category
import com.tvbox.app.domain.PagedMovies
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class HomePageCache internal constructor(
    private val read: () -> String?,
    private val write: (String) -> Boolean,
) {
    private var loaded: Map<String, HomeCacheRecord>? = null

    @Synchronized
    internal fun page(key: String, nowMs: Long): PagedMovies? =
        record(key, nowMs)?.page

    @Synchronized
    internal fun categories(key: String, nowMs: Long): List<Category>? =
        record(key, nowMs)?.categories

    internal fun storePage(key: String, page: PagedMovies, nowMs: Long, expiresAtMs: Long) {
        if (page.movies.isEmpty()) return
        val preview = page.copy(movies = page.movies.take(MAX_MOVIES_PER_PAGE).map { movie ->
            movie.copy(playSources = emptyList())
        })
        store(key, HomeCacheRecord(expiresAtMs = expiresAtMs, page = preview), nowMs)
    }

    internal fun storeCategories(key: String, categories: List<Category>, nowMs: Long, expiresAtMs: Long) {
        if (categories.isEmpty()) return
        store(key, HomeCacheRecord(expiresAtMs = expiresAtMs, categories = categories), nowMs)
    }

    private fun records(): Map<String, HomeCacheRecord> =
        loaded ?: runCatching {
            read()?.let { json.decodeFromString<Map<String, HomeCacheRecord>>(it) }
        }.getOrNull().orEmpty().also { loaded = it }

    private fun record(key: String, nowMs: Long): HomeCacheRecord? =
        records()[key]?.takeIf { it.expiresAtMs > nowMs }

    @Synchronized
    private fun store(key: String, entry: HomeCacheRecord, nowMs: Long) {
        runCatching {
            if (json.encodeToString(entry).length > MAX_RECORD_CHARS) return
            val updated = records().filterValues { it.expiresAtMs > nowMs }.toMutableMap()
            updated.remove(key)
            updated[key] = entry
            if (updated.size > MAX_RECORDS) updated.remove(updated.keys.first())
            if (write(json.encodeToString(updated))) loaded = updated
        }
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        const val MAX_RECORDS = 32
        const val MAX_RECORD_CHARS = 120_000
        const val MAX_MOVIES_PER_PAGE = 80
    }
}

@Serializable
private data class HomeCacheRecord(
    val expiresAtMs: Long,
    val categories: List<Category>? = null,
    val page: PagedMovies? = null,
)

internal fun homePageCache(context: Context): HomePageCache {
    val preferences = context.applicationContext.getSharedPreferences("home_page_cache", Context.MODE_PRIVATE)
    return HomePageCache(
        read = { preferences.getString("entries_v1", null) },
        write = { preferences.edit().putString("entries_v1", it).commit() },
    )
}
