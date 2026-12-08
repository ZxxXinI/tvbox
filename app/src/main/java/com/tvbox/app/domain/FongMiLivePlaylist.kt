package com.tvbox.app.domain

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException

internal data class FongMiLiveSource(
    val channels: List<LiveChannel>,
    val url: String = "",
    val headers: Map<String, String> = emptyMap(),
    val mimeType: String? = null,
)

internal fun String.looksLikeTvJson(): Boolean {
    val text = trimStart()
    return when (text.firstOrNull()) {
        '[' -> text.drop(1).trimStart().firstOrNull() in listOf('{', ']')
        '{' -> text.drop(1).trimStart().firstOrNull() in listOf('"', '}')
        else -> false
    }
}

internal fun parseFongMiLiveSources(text: String): List<FongMiLiveSource> {
    val root = try {
        Json.parseToJsonElement(text)
    } catch (error: SerializationException) {
        throw IOException("JSON 频道列表格式无效。", error)
    }
    return when (root) {
        is JsonArray -> listOf(FongMiLiveSource(readGroups(root, emptyMap())))
        is JsonObject -> {
            val lives = root["lives"] as? JsonArray
            if (lives == null) listOf(root.toFongMiLiveSource())
            else lives.filterIsInstance<JsonObject>().map { it.toFongMiLiveSource() }
        }
        else -> emptyList()
    }
}

private fun JsonObject.toFongMiLiveSource(): FongMiLiveSource {
    val headers = streamHeaders()
    val groups = this["groups"] as? JsonArray
    val mimeType = liveMimeType()
    return if (groups.isNullOrEmpty()) FongMiLiveSource(emptyList(), string("url"), headers, mimeType)
    else FongMiLiveSource(readGroups(groups, headers, mimeType))
}

private fun JsonObject.liveMimeType(): String? = when (val format = string("format").substringBefore(';').trim().lowercase()) {
    "hls", "m3u8", "application/x-mpegurl", "application/vnd.apple.mpegurl", "audio/mpegurl", "audio/x-mpegurl" -> "application/x-mpegURL"
    else -> format.takeIf { '/' in it }
}

private fun readGroups(
    groups: JsonArray,
    sourceHeaders: Map<String, String>,
    sourceMimeType: String? = null,
): List<LiveChannel> = buildList {
    for (group in groups.filterIsInstance<JsonObject>()) {
        val groupName = group.string("name").ifEmpty { "其他" }
        val channels = group["channel"] as? JsonArray ?: continue
        for (channel in channels.filterIsInstance<JsonObject>()) {
            val name = cleanHtml(channel.string("name")).trim()
            if (name.isEmpty()) continue
            val urls = channel["urls"] as? JsonArray ?: continue
            val headers = sourceHeaders + channel.streamHeaders()
            val mimeType = channel.liveMimeType() ?: sourceMimeType
            val lines = urls.filterIsInstance<JsonPrimitive>().filter { it.isString }.mapNotNull { entry ->
                val label = entry.content.substringAfter('$', "").trim()
                entry.content.substringBefore('$').toLiveStreamLine(name = label, headers = headers)
                    ?.copy(mimeType = mimeType)
            }
            if (lines.isNotEmpty()) add(LiveChannel(size + 1, groupName, name, lines))
        }
    }
}

private fun JsonObject.streamHeaders(): Map<String, String> = buildMap {
    putLiveHeader("user-agent", string("ua"))
    putLiveHeader("referer", string("referer"))
    putLiveHeader("origin", string("origin"))
    putAll((this@streamHeaders["header"] as? JsonObject).toLiveHeaders())
}

internal fun JsonObject?.toLiveHeaders(): Map<String, String> = buildMap {
    this@toLiveHeaders?.forEach { (name, value) ->
        if (value is JsonPrimitive && value.isString) putLiveHeader(name, value.content)
    }
}

private fun JsonObject.string(key: String): String =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty().trim()
