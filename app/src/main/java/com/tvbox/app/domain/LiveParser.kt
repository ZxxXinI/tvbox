package com.tvbox.app.domain

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException
import java.net.URLDecoder

internal fun parseCustomTvChannels(raw: String): List<LiveChannel> {
    val text = raw.removePrefix("\uFEFF")
    if (text.lineSequence().any { it.trimStart().startsWith("#EXT-X-", ignoreCase = true) }) {
        throw IOException("这是单个节目或频道的 HLS 播放清单，请提供电视频道列表。")
    }
    val channels = parseLiveChannels(text)
    if (channels.isEmpty()) {
        throw IOException("未找到可用频道，请检查 M3U、TXT 或 FongMi JSON 列表中的频道名称和 HTTP(S) 播放地址。")
    }
    return channels
}

internal fun mergeLiveChannels(catalogs: List<List<LiveChannel>>): List<LiveChannel> {
    val channels = linkedMapOf<LiveChannelKey, MutableList<LiveChannelLine>>()
    for (catalog in catalogs) {
        for (channel in catalog) {
            val lines = channels.getOrPut(LiveChannelKey(channel.groupName, channel.name)) { mutableListOf() }
            lines.addAll(channel.lines)
        }
    }
    return channels.entries.mapIndexed { index, (key, lines) ->
        LiveChannel(index + 1, key.groupName, key.channelName, lines.distinctBy { it.requestKey })
    }
}

fun parseLiveChannels(raw: String): List<LiveChannel> {
    val text = raw.removePrefix("\uFEFF").trimStart()
    if (text.startsWith("<!doctype html", ignoreCase = true) || text.startsWith("<html", ignoreCase = true)) {
        return emptyList()
    }
    val header = text.takeWhile { !it.isWhitespace() }
    val isM3u = header.equals("#EXTM3U", ignoreCase = true) ||
        text.lineSequence().any { it.trimStart().startsWith("#EXTINF:", ignoreCase = true) }
    return if (isM3u) parseM3uLiveChannels(text) else parseTxtLiveChannels(text)
}

private fun parseTxtLiveChannels(raw: String): List<LiveChannel> {
    val channels = linkedMapOf<LiveChannelKey, LinkedHashMap<String, LiveChannelLine>>()
    var currentGroupName = "其他"

    raw.lineSequence().forEach { rawLine ->
        val line = rawLine.trim()
        if (line.isBlank() || line.startsWith('#')) return@forEach

        val commaIndex = line.indexOf(',')
        if (commaIndex <= 0 || commaIndex == line.lastIndex) return@forEach

        val name = cleanHtml(line.substring(0, commaIndex))
            .trim()
            .replace(cctvNumberPrefix, "")
        val sourcePart = line.substring(commaIndex + 1).trim()
        if (name.isBlank()) return@forEach

        if (sourcePart.equals("#genre#", ignoreCase = true)) {
            currentGroupName = name
            return@forEach
        }

        val key = LiveChannelKey(groupName = currentGroupName, channelName = name)
        for (source in sourcePart.split(txtLineSeparator)) {
            val parsedLine = source.toLiveChannelLineOrNull() ?: continue
            val lines = channels.getOrPut(key) { linkedMapOf() }
            lines.putIfAbsent(parsedLine.url, parsedLine)
        }
    }

    return channels.entries.mapIndexed { index, (key, lines) ->
        LiveChannel(index + 1, key.groupName, key.channelName, lines.values.toList())
    }
}

private fun parseM3uLiveChannels(raw: String): List<LiveChannel> {
    val channels = linkedMapOf<LiveChannelKey, LinkedHashMap<Pair<String, Map<String, String>>, LiveChannelLine>>()
    var pendingChannel: M3uChannelMetadata? = null
    var legacyGroups = emptyList<String>()
    val headers = linkedMapOf<String, String>()

    raw.lineSequence().forEach { rawLine ->
        val line = rawLine.trim()
        when {
            line.startsWith("#EXTINF:", ignoreCase = true) -> {
                pendingChannel = line.toM3uChannelMetadata()
                if (pendingChannel?.groupName?.isNotEmpty() == true) legacyGroups = emptyList()
                headers.clear()
            }
            line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                legacyGroups = line.substringAfter(':').split(';').map(String::trim).filter(String::isNotEmpty)
            }
            pendingChannel != null && line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                val option = line.substringAfter(':')
                val header = when (option.substringBefore('=').trim().lowercase()) {
                    "http-user-agent" -> "user-agent"
                    "http-referrer", "http-referer" -> "referer"
                    "http-origin" -> "origin"
                    else -> return@forEach
                }
                headers.putLiveHeader(header, option.substringAfter('=', "").trim().removeSurrounding("\""))
            }
            pendingChannel != null && line.startsWith("#EXTHTTP:", ignoreCase = true) -> {
                val jsonHeaders = try {
                    Json.parseToJsonElement(line.substringAfter(':')) as? JsonObject
                } catch (_: SerializationException) {
                    null
                }
                headers.putAll(jsonHeaders.toLiveHeaders())
            }
            line.isNotBlank() && !line.startsWith('#') -> {
                val metadata = pendingChannel ?: return@forEach
                pendingChannel = null
                val route = line.toLiveStreamLine(headers = headers) ?: return@forEach
                val groups = if (metadata.groupName.isNotEmpty()) listOf(metadata.groupName)
                else legacyGroups.ifEmpty { listOf("其他") }
                for (group in groups) {
                    val key = LiveChannelKey(group, metadata.channelName)
                    val lines = channels.getOrPut(key) { linkedMapOf() }
                    lines.putIfAbsent(route.requestKey, route.copy(name = "线路${lines.size + 1}"))
                }
            }
        }
    }

    return channels.entries.mapIndexed { index, (key, lines) ->
        LiveChannel(
            number = index + 1,
            groupName = key.groupName,
            name = key.channelName,
            lines = lines.values.toList(),
        )
    }
}

private fun String.toM3uChannelMetadata(): M3uChannelMetadata? {
    val displayName = substringAfter(',', missingDelimiterValue = "").trim()
    val channelName = extractM3uAttribute("tvg-name")
        .ifBlank { displayName }
        .let { cleanHtml(it).trim() }
        .ifBlank { return null }
    return M3uChannelMetadata(
        groupName = extractM3uAttribute("group-title"),
        channelName = channelName,
    )
}

private fun String.extractM3uAttribute(name: String): String {
    val match = Regex("(?:^|\\s)${Regex.escape(name)}=\\\"([^\\\"]*)\\\"", RegexOption.IGNORE_CASE)
        .find(this)
    return match?.groupValues?.getOrNull(1).orEmpty().trim()
}

private data class LiveChannelKey(
    val groupName: String,
    val channelName: String,
)

private data class M3uChannelMetadata(
    val groupName: String,
    val channelName: String,
)

private fun String.toLiveChannelLineOrNull(): LiveChannelLine? {
    val url = substringBefore('$').trim().httpLiveStreamUrlOrNull() ?: return null
    val lineName = substringAfter('$', "").substringBefore('$').trim()
        .takeIf { it.startsWith(LIVE_LINE_METADATA_PREFIX) }.orEmpty()
    return LiveChannelLine(name = lineName, url = url)
}

internal fun String.toLiveStreamLine(
    name: String = "",
    headers: Map<String, String> = emptyMap(),
): LiveChannelLine? {
    val url = substringBefore('|').trim().httpLiveStreamUrlOrNull() ?: return null
    val requestHeaders = headers.toMutableMap()
    for (field in substringAfter('|', "").split('&')) {
        val value = field.substringAfter('=', "")
        if (value.isEmpty()) continue
        try {
            requestHeaders.putLiveHeader(
                URLDecoder.decode(field.substringBefore('='), Charsets.UTF_8.name()),
                URLDecoder.decode(value, Charsets.UTF_8.name()),
            )
        } catch (_: IllegalArgumentException) {
            // A malformed header suffix does not invalidate the channel URL.
        }
    }
    return LiveChannelLine(name, url, requestHeaders.toMap())
}

internal fun MutableMap<String, String>.putLiveHeader(name: String, value: String) {
    val key = name.trim().lowercase().let { if (it == "referrer") "referer" else it }
    if (!liveHeaderName.matches(key) || value.any { it < ' ' && it != '\t' || it == '\u007f' }) return
    if (value.isNotBlank()) put(key, value.trim())
}

private fun String.httpLiveStreamUrlOrNull(): String? {
    val url = if (startsWith("video://", ignoreCase = true)) substring("video://".length) else this
    if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) return null
    return url.takeIf { it.toHttpUrlOrNull() != null }
}

private val cctvNumberPrefix = Regex("^\\d+(?=CCTV-)")
private val liveHeaderName = Regex("[a-z0-9!#\u0024%&'*+.^_`|~-]+")
// A hash followed by a new URL separates routes; other URL fragments stay intact.
private val txtLineSeparator = Regex("#\\s*(?=[a-z][a-z0-9+.-]*://)", RegexOption.IGNORE_CASE)
private const val LIVE_LINE_METADATA_PREFIX = "LR•IPV4•29『线路"
