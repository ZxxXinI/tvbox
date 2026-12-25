package com.tvbox.app.data

import android.content.Context
import android.util.AtomicFile
import com.tvbox.app.domain.CustomTvSource
import com.tvbox.app.domain.LiveChannel
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class TvSubscriptionCache internal constructor(
    private val readText: (String) -> String?,
    private val writeText: (String, String) -> Unit,
    private val removeEntry: (String) -> Unit,
) {
    internal fun read(id: String): CachedTvSubscription? =
        runCatching { readText(id)?.let { json.decodeFromString<CachedTvSubscription>(it) } }.getOrNull()

    internal fun store(id: String, entry: CachedTvSubscription) {
        runCatching { writeText(id, json.encodeToString(entry)) }
    }

    internal fun remove(id: String) {
        runCatching { removeEntry(id) }
    }

    internal companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun inMemory(): TvSubscriptionCache {
            val entries = ConcurrentHashMap<String, String>()
            return TvSubscriptionCache(entries::get, { id, text -> entries[id] = text }, { entries.remove(it) })
        }
    }
}

@Serializable
internal data class CachedTvSubscription(
    val configKey: String,
    val fetchedAtMs: Long,
    val channels: List<LiveChannel>,
)

internal fun CustomTvSource.subscriptionConfigKey(): String =
    (subscriptionUrl.orEmpty() + "\u0000" + Json.encodeToString(selectedGroups.sorted())).subscriptionHash()

internal fun createTvSubscriptionCache(context: Context): TvSubscriptionCache {
    val directory = File(context.applicationContext.cacheDir, "tv-subscriptions-v1")
    fun file(id: String) = AtomicFile(File(directory, "${id.subscriptionHash()}.json"))
    return TvSubscriptionCache(
        readText = { id -> file(id).readFully().toString(Charsets.UTF_8) },
        writeText = { id, text ->
            if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
                throw IOException("Cannot create TV subscription cache")
            }
            val atomic = file(id)
            val output = atomic.startWrite()
            try {
                output.write(text.toByteArray(Charsets.UTF_8))
                atomic.finishWrite(output)
            } catch (error: Exception) {
                atomic.failWrite(output)
                throw error
            }
        },
        removeEntry = { id -> file(id).delete() },
    )
}

private fun String.subscriptionHash(): String =
    MessageDigest.getInstance("SHA-256").digest(toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
