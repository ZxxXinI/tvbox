package com.tvbox.app.domain

import java.text.Normalizer

private const val TITLE_KEY_PREFIX = "title-v1:"
internal const val USE_DEFAULT_SKIP = -1

internal data class PlaybackSkipTitle(
    private val sharedKey: String?,
    private val recordKeys: List<String>,
) {
    fun overrideIn(overrides: Map<String, Int>): Int? {
        val shared = sharedKey?.let(overrides::get)
        if (shared != null) return shared.takeUnless { it == USE_DEFAULT_SKIP }
        return recordKeys.firstNotNullOfOrNull(overrides::get)
    }

    fun update(overrides: Map<String, Int>, seconds: Int?): Map<String, Int> {
        if (sharedKey != null) {
            // An explicit reset must not resurrect a legacy override from another record.
            return overrides - recordKeys.toSet() + (sharedKey to (seconds ?: USE_DEFAULT_SKIP))
        }
        return if (seconds == null) overrides - recordKeys.toSet() else overrides + (recordKeys.first() to seconds)
    }

    fun inheritLegacy(overrides: Map<String, Int>): Map<String, Int> {
        if (sharedKey == null || sharedKey in overrides) return overrides
        val legacy = overrideIn(overrides) ?: return overrides
        return overrides + (sharedKey to legacy)
    }
}

internal fun Movie.playbackSkipTitle(history: WatchHistoryItem? = null): PlaybackSkipTitle {
    val title = normalizeSkipTitle(name)
    val movieYear = skipReleaseYear(year)
    val historyYear = skipReleaseYear(history?.movieYear.orEmpty())
    val matchedHistory = history?.takeIf {
        title.isNotEmpty() && normalizeSkipTitle(it.movieName) == title &&
            (movieYear == null || historyYear == null || movieYear == historyYear)
    }
    val keyYear = movieYear ?: historyYear.takeIf { matchedHistory != null }
    val sharedKey = keyYear?.takeIf { title.isNotEmpty() }?.let { "$TITLE_KEY_PREFIX$it:$title" }
    val keys = listOfNotNull(
        matchedHistory?.let { "${it.apiLineId}:${it.movieId}" },
        "$apiLineId:$id",
        matchedHistory?.let { item ->
            val lineId = item.playedApiLineId
            val movieId = item.playedMovieId
            if (lineId != null && movieId != null) "$lineId:$movieId" else null
        },
    ).distinct()
    return PlaybackSkipTitle(sharedKey, keys)
}

private fun normalizeSkipTitle(title: String): String =
    normalizeResumeTitle(Normalizer.normalize(title, Normalizer.Form.NFKC))

private val releaseYearPattern = Regex("^(\\d{4})(?!\\d)")

private fun skipReleaseYear(year: String): Int? =
    releaseYearPattern.find(year.trim())?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1800..2199 }

internal fun Map<String, Int>.normalizedSkipOverrides(maxSeconds: Int): Map<String, Int> =
    mapValues { (key, value) ->
        if (key.startsWith(TITLE_KEY_PREFIX) && value == USE_DEFAULT_SKIP) value else value.coerceIn(0, maxSeconds)
    }

internal fun AppSettings.inheritPlaybackSkipDefaults(title: PlaybackSkipTitle): AppSettings = copy(
    introSkipOverrides = title.inheritLegacy(introSkipOverrides),
    outroSkipOverrides = title.inheritLegacy(outroSkipOverrides),
)
