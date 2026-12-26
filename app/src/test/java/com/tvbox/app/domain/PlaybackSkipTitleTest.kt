package com.tvbox.app.domain

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackSkipTitleTest {
    private val original = Movie(
        id = 1, apiLineId = "first", apiLineName = "First", name = "长安 · Ａ",
        typeId = 1, typeName = "", posterUrl = "", remarks = "", year = "2024",
        area = "", language = "", actor = "", director = "", duration = "", description = "",
        playSources = emptyList(),
    )
    private val alternate = original.copy(id = 2, apiLineId = "second", name = "长安A", year = "2024-08-01")

    @Test fun equivalentTitlesShareBothSettingsButDifferentVersionsDoNot() {
        val settings = AppSettings(defaultIntroSkipSeconds = 90, defaultOutroSkipSeconds = 60)
            .withIntroSkipOverride(original.playbackSkipTitle(), 25)
            .withOutroSkipOverride(original.playbackSkipTitle(), 45)

        assertEquals(25, settings.introSkipSeconds(alternate.playbackSkipTitle()))
        assertEquals(45, settings.outroSkipSeconds(alternate.playbackSkipTitle()))
        listOf(alternate.copy(year = "1999"), alternate.copy(year = ""), alternate.copy(name = "别的剧"))
            .forEach {
                assertEquals(90, settings.introSkipSeconds(it.playbackSkipTitle()))
                assertEquals(60, settings.outroSkipSeconds(it.playbackSkipTitle()))
            }
    }

    @Test fun migrationAndResetSurvivePreferenceSerialization() {
        val settings = AppSettings(
            defaultIntroSkipSeconds = 90, defaultOutroSkipSeconds = 60,
            introSkipOverrides = mapOf("first:1" to 25, "second:2" to 48),
            outroSkipOverrides = mapOf("first:1" to 45, "second:2" to 18),
        )
        val migrated = settings.inheritPlaybackSkipDefaults(original.playbackSkipTitle())
        val other = alternate.playbackSkipTitle()
        assertEquals(25, migrated.introSkipSeconds(other))
        assertEquals(45, migrated.outroSkipSeconds(other))

        // Reset from a source with a different record ID; the old settings on the first source must stay ignored.
        val reset = migrated.withIntroSkipOverride(other, null).withOutroSkipOverride(other, null)
        val reloaded = reset.copy(
            introSkipOverrides = Json.decodeFromString<Map<String, Int>>(
                Json.encodeToString(reset.introSkipOverrides),
            ).normalizedSkipOverrides(MAX_INTRO_SKIP_SECONDS),
            outroSkipOverrides = Json.decodeFromString<Map<String, Int>>(
                Json.encodeToString(reset.outroSkipOverrides),
            ).normalizedSkipOverrides(MAX_OUTRO_SKIP_SECONDS),
        ).inheritPlaybackSkipDefaults(original.playbackSkipTitle())
        assertEquals(25, reloaded.introSkipOverrides["first:1"])
        assertEquals(45, reloaded.outroSkipOverrides["first:1"])
        assertEquals(90, reloaded.introSkipSeconds(original.playbackSkipTitle()))
        assertEquals(60, reloaded.outroSkipSeconds(original.playbackSkipTitle()))
    }

    @Test fun confirmedResumeKeepsLegacySettingsEvenWhenTheReplacementHasNoYear() {
        val history = WatchHistoryItem(
            movieId = 1, apiLineId = "first", movieName = "长安A", movieYear = "2024",
            posterUrl = "", typeName = "", remarks = "", sourceIndex = 0, sourceName = "",
            episodeIndex = 0, episodeTitle = "01", episodeUrl = "", positionMs = 10,
            durationMs = 100, updatedAtEpochMs = 1,
        )
        val title = alternate.copy(year = "").playbackSkipTitle(history)
        val initial = AppSettings(introSkipOverrides = mapOf("first:1" to 25))
        assertEquals(25, initial.introSkipSeconds(title))
        assertEquals(25, initial.inheritPlaybackSkipDefaults(title).introSkipSeconds(alternate.playbackSkipTitle()))
        assertEquals(0, initial.introSkipSeconds(alternate.copy(year = "1999").playbackSkipTitle(history)))
    }
}
