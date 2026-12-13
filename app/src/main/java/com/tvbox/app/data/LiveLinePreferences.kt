package com.tvbox.app.data

import android.content.Context
import android.content.SharedPreferences
import com.tvbox.app.domain.LiveChannel
import com.tvbox.app.domain.LiveStreamRequest
import java.security.MessageDigest
import java.util.Base64
import kotlinx.serialization.json.Json

class LiveLinePreferences internal constructor(
    private val read: (String) -> String?,
    private val write: (String, String) -> Unit,
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences("live_line_preferences", Context.MODE_PRIVATE),
    )

    private constructor(prefs: SharedPreferences) : this(
        read = { key -> prefs.getString(key, null) },
        write = { key, value -> prefs.edit().putString(key, value).apply() },
    )

    internal fun preferredIndex(sourceId: String?, channel: LiveChannel): Int? {
        val saved = read(channelKey(sourceId, channel)) ?: return null
        return channel.lines.indexOfFirst { it.requestKey.fingerprint() == saved }.takeIf { it >= 0 }
    }

    internal fun recordStableLine(sourceId: String?, channel: LiveChannel, index: Int) {
        val request = channel.lines.getOrNull(index)?.requestKey ?: return
        val key = channelKey(sourceId, channel)
        val fingerprint = request.fingerprint()
        if (read(key) != fingerprint) write(key, fingerprint)
    }

    private fun channelKey(sourceId: String?, channel: LiveChannel): String =
        fingerprint(listOf(sourceId, channel.groupName, channel.name))

    private fun LiveStreamRequest.fingerprint(): String = fingerprint(
        listOf(url, mimeType) + headers.toSortedMap().flatMap { (name, value) -> listOf(name, value) },
    )

    private fun fingerprint(fields: List<String?>): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(Json.encodeToString(fields).encodeToByteArray())
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    internal companion object {
        fun inMemory(): LiveLinePreferences {
            val entries = mutableMapOf<String, String>()
            return LiveLinePreferences(entries::get) { key, value -> entries[key] = value }
        }
    }
}
