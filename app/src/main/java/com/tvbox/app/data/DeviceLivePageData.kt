package com.tvbox.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Parses static JSON objects from public pages; no JavaScript is evaluated. */
internal fun String.staticObjects(marker: String, allowUndefined: Boolean = false): Sequence<JsonObject> =
    staticJsonValues(marker, '{', allowUndefined).mapNotNull { it as? JsonObject }

internal fun String.staticArrays(marker: String): Sequence<JsonArray> =
    staticJsonValues(marker, '[', false).mapNotNull { it as? JsonArray }

private fun String.staticJsonValues(marker: String, opening: Char, allowUndefined: Boolean): Sequence<JsonElement> =
    Regex(marker).findAll(this).take(24).mapNotNull { hit ->
        val start = hit.range.last + 1
        if (getOrNull(start) != opening) return@mapNotNull null
        val end = jsonValueEnd(start) ?: return@mapNotNull null
        val raw = substring(start, end)
        val payload = if (allowUndefined) raw.replaceBareUndefined() else raw
        runCatching { Json.parseToJsonElement(payload) }.getOrNull()
    }

private fun String.jsonValueEnd(start: Int): Int? {
    var depth = 0
    var quoted = false
    var escaped = false
    for (i in start until length) {
        val ch = this[i]
        if (quoted) {
            when {
                escaped -> escaped = false
                ch == '\\' -> escaped = true
                ch == '"' -> quoted = false
            }
        } else when (ch) {
            '"' -> quoted = true
            '{', '[' -> if (++depth > 100) return null
            '}', ']' -> if (--depth == 0) return i + 1
        }
    }
    return null
}

private fun String.quotedEnd(start: Int): Int? {
    if (getOrNull(start) != '"') return null
    var i = start + 1
    while (i < length) {
        when (this[i]) {
            '\\' -> i += 2
            '"' -> return i + 1
            else -> i++
        }
    }
    return null
}

private fun String.replaceBareUndefined(): String = buildString(length) {
    var i = 0
    while (i < this@replaceBareUndefined.length) {
        val ch = this@replaceBareUndefined[i]
        val end = if (ch == '"') this@replaceBareUndefined.quotedEnd(i) else null
        if (end != null) {
            append(this@replaceBareUndefined, i, end)
            i = end
        } else if (this@replaceBareUndefined.startsWith("undefined", i) &&
            this@replaceBareUndefined.getOrNull(i - 1)?.let { it.isLetterOrDigit() || it == '_' } != true &&
            this@replaceBareUndefined.getOrNull(i + 9)?.let { it.isLetterOrDigit() || it == '_' } != true
        ) {
            append("null")
            i += 9
        } else {
            append(ch)
            i++
        }
    }
}

private val paceMarker = Regex("""self\.__pace_f\.push\(\[\s*1\s*,\s*""")

internal fun String.paceChunks(): Sequence<String> {
    val starts = paceMarker.findAll(this).map { it.range.last + 1 }.take(129).toList()
    if (starts.isEmpty() || starts.size > 128) return emptySequence()
    return starts.map { at ->
        val end = quotedEnd(at) ?: return emptySequence()
        val bracket = (end until length).firstOrNull { !this[it].isWhitespace() } ?: return emptySequence()
        val paren = (bracket + 1 until length).firstOrNull { !this[it].isWhitespace() } ?: return emptySequence()
        if (this[bracket] != ']' || this[paren] != ')') return emptySequence()
        val decoded = runCatching { Json.parseToJsonElement(substring(at, end)) as? JsonPrimitive }.getOrNull()
            ?: return emptySequence()
        decoded.content
    }.asSequence()
}

/** The public bootstrap protocol stores some strings in length-delimited UTF-8 records. */
internal fun List<String>.paceText(reference: String): String? {
    if (!reference.matches(Regex("""\$[0-9a-fA-F]{1,8}"""))) return null
    val bytes = joinToString("").encodeToByteArray()
    val wanted = reference.drop(1)
    var offset = 0
    while (offset < bytes.size) {
        var colon = offset
        while (colon < bytes.size && colon - offset < 8 && bytes[colon].toInt().toChar().digitToIntOrNull(16) != null) colon++
        if (colon > offset && colon + 2 < bytes.size &&
            bytes[colon] == ':'.code.toByte() && bytes[colon + 1] == 'T'.code.toByte()
        ) {
            var comma = colon + 2
            while (comma < bytes.size && comma - colon < 10 && bytes[comma].toInt().toChar().digitToIntOrNull(16) != null) comma++
            if (comma >= bytes.size || bytes[comma] != ','.code.toByte()) return null
            val count = bytes.decodeToString(colon + 2, comma).toIntOrNull(16)?.takeIf { it in 0..524_288 } ?: return null
            val start = comma + 1
            val end = start + count
            if (end > bytes.size) return null
            if (wanted == bytes.decodeToString(offset, colon)) {
                return runCatching { bytes.decodeToString(start, end, throwOnInvalidSequence = true) }.getOrNull()
            }
            offset = end
        } else {
            while (offset < bytes.size && bytes[offset] != '\n'.code.toByte()) offset++
            offset++
        }
    }
    return null
}
