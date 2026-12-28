package com.tvbox.app.data

import android.content.Context
import com.tvbox.app.domain.AiModelConfig
import com.tvbox.app.domain.AiProviders
import com.tvbox.app.domain.AppSettings
import com.tvbox.app.domain.CustomAiConfig
import com.tvbox.app.domain.DeviceMode
import com.tvbox.app.domain.CustomVideoApiLine
import com.tvbox.app.domain.PlaybackBufferSettings
import com.tvbox.app.domain.TvSourceSettings
import com.tvbox.app.domain.TvFontScale
import com.tvbox.app.domain.TvTheme
import com.tvbox.app.domain.VideoDecoderMode
import com.tvbox.app.domain.VideoScaleMode
import com.tvbox.app.domain.MAX_INTRO_SKIP_SECONDS
import com.tvbox.app.domain.MAX_OUTRO_SKIP_SECONDS
import com.tvbox.app.domain.normalizedSkipOverrides
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.withContext

interface AppSettingsRepository {
    suspend fun getSettings(): AppSettings
    suspend fun saveSettings(settings: AppSettings): AppSettings
}

class SharedAppSettingsRepository(context: Context) : AppSettingsRepository {
    private val prefs = context.applicationContext.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    override suspend fun getSettings(): AppSettings = withContext(Dispatchers.IO) {
        val aiProviderId = prefs.getString(KEY_AI_PROVIDER_ID, null) ?: AiProviders.default.id
        AppSettings(
            homeApiLineId = prefs.getString(KEY_HOME_API_LINE_ID, AppSettings().homeApiLineId)
                ?: AppSettings().homeApiLineId,
            homeSourcePromptHandled = prefs.getBoolean(KEY_HOME_SOURCE_PROMPT_HANDLED, false),
            customVideoApiLines = readCustomVideoApiLines(),
            useDefaultVideoSources = prefs.getBoolean(KEY_USE_DEFAULT_VIDEO_SOURCES, true),
            showDoubanHot = prefs.getBoolean(KEY_SHOW_DOUBAN_HOT, true),
            theme = TvTheme.fromStorageKey(prefs.getString(KEY_THEME, TvTheme.Default.storageKey)),
            fontScale = TvFontScale.fromStorageKey(prefs.getString(KEY_FONT_SCALE, TvFontScale.Normal.storageKey)),
            showShortcutKeyHints = prefs.getBoolean(KEY_SHOW_SHORTCUT_KEY_HINTS, true),
            aiProviderId = aiProviderId,
            aiModelConfigs = readAiModelConfigs(aiProviderId),
            customAiConfig = prefs.getString(KEY_CUSTOM_AI_CONFIG, null)?.let { raw ->
                runCatching { json.decodeFromString<CustomAiConfig>(raw) }.getOrNull()
            },
            checkUpdatesOnStartup = prefs.getBoolean(KEY_CHECK_UPDATES_ON_STARTUP, true),
            playbackAgentAutoSwitchEnabled = prefs.getBoolean(KEY_PLAYBACK_AGENT_AUTO_SWITCH, true),
            platformLiveDanmakuEnabled = prefs.getBoolean(KEY_PLATFORM_LIVE_DANMAKU_ENABLED, true),
            danmakuFontSizeSp = prefs.getInt(KEY_DANMAKU_FONT_SIZE_SP, 21).coerceIn(14, 40),
            danmakuAlphaPercent = prefs.getInt(KEY_DANMAKU_ALPHA_PERCENT, 100).coerceIn(20, 100),
            danmakuAreaPercent = prefs.getInt(KEY_DANMAKU_AREA_PERCENT, 50).coerceIn(20, 100),
            experimentalAdSkipEnabled = prefs.getBoolean(KEY_EXPERIMENTAL_AD_SKIP, true),
            mp2AudioEnabled = prefs.getBoolean(KEY_MP2_AUDIO_ENABLED, true),
            showPlaybackClock = prefs.getBoolean(KEY_SHOW_PLAYBACK_CLOCK, true),
            showPlaybackProgressLine = prefs.getBoolean(KEY_SHOW_PLAYBACK_PROGRESS_LINE, true),
            videoDecoderMode = VideoDecoderMode.fromStorageKey(prefs.getString(KEY_VIDEO_DECODER_MODE, null)),
            videoScaleMode = VideoScaleMode.fromStorageKey(prefs.getString(KEY_VIDEO_SCALE_MODE, null)),
            deviceMode = DeviceMode.fromStorageKey(prefs.getString(KEY_DEVICE_MODE, null)),
            defaultIntroSkipSeconds = prefs.getInt(KEY_INTRO_SKIP_DEFAULT, 0).coerceIn(0, MAX_INTRO_SKIP_SECONDS),
            introSkipOverrides = runCatching {
                json.decodeFromString<Map<String, Int>>(prefs.getString(KEY_INTRO_SKIP_OVERRIDES, "{}").orEmpty())
                    .normalizedSkipOverrides(MAX_INTRO_SKIP_SECONDS)
            }.getOrDefault(emptyMap()),
            defaultOutroSkipSeconds = prefs.getInt(KEY_OUTRO_SKIP_DEFAULT, 0).coerceIn(0, MAX_OUTRO_SKIP_SECONDS),
            outroSkipOverrides = runCatching {
                json.decodeFromString<Map<String, Int>>(prefs.getString(KEY_OUTRO_SKIP_OVERRIDES, "{}").orEmpty())
                    .normalizedSkipOverrides(MAX_OUTRO_SKIP_SECONDS)
            }.getOrDefault(emptyMap()),
            tvSources = runCatching {
                json.decodeFromString<TvSourceSettings>(prefs.getString(KEY_TV_SOURCES, "{}").orEmpty())
            }.getOrDefault(TvSourceSettings()),
            playbackBufferSettings = runCatching {
                json.decodeFromString<PlaybackBufferSettings>(prefs.getString(KEY_PLAYBACK_BUFFER_SETTINGS, "{}").orEmpty())
                    .normalized()
            }.getOrDefault(PlaybackBufferSettings()),
        )
    }

    override suspend fun saveSettings(settings: AppSettings): AppSettings = withContext(Dispatchers.IO) {
        prefs.edit()
            .putString(KEY_HOME_API_LINE_ID, settings.homeApiLineId)
            .putBoolean(KEY_HOME_SOURCE_PROMPT_HANDLED, settings.homeSourcePromptHandled)
            .putString(KEY_CUSTOM_VIDEO_API_LINES, json.encodeToString(settings.customVideoApiLines))
            .putBoolean(KEY_USE_DEFAULT_VIDEO_SOURCES, settings.useDefaultVideoSources)
            .putBoolean(KEY_SHOW_DOUBAN_HOT, settings.showDoubanHot)
            .putString(KEY_THEME, settings.theme.storageKey)
            .putString(KEY_FONT_SCALE, settings.fontScale.storageKey)
            .putBoolean(KEY_SHOW_SHORTCUT_KEY_HINTS, settings.showShortcutKeyHints)
            .putString(KEY_AI_PROVIDER_ID, settings.aiProviderId)
            .putString(KEY_AI_MODEL_CONFIGS, json.encodeToString(settings.aiModelConfigs))
            .putString(KEY_CUSTOM_AI_CONFIG, settings.customAiConfig?.let { json.encodeToString(it) })
            .remove(KEY_AI_MODEL_NAME)
            .remove(KEY_AI_API_KEY)
            .putBoolean(KEY_CHECK_UPDATES_ON_STARTUP, settings.checkUpdatesOnStartup)
            .putBoolean(KEY_PLAYBACK_AGENT_AUTO_SWITCH, settings.playbackAgentAutoSwitchEnabled)
            .putBoolean(KEY_PLATFORM_LIVE_DANMAKU_ENABLED, settings.platformLiveDanmakuEnabled)
            .putInt(KEY_DANMAKU_FONT_SIZE_SP, settings.danmakuFontSizeSp)
            .putInt(KEY_DANMAKU_ALPHA_PERCENT, settings.danmakuAlphaPercent)
            .putInt(KEY_DANMAKU_AREA_PERCENT, settings.danmakuAreaPercent)
            .putString(KEY_PLAYBACK_BUFFER_SETTINGS, json.encodeToString(settings.playbackBufferSettings.normalized()))
            .putBoolean(KEY_EXPERIMENTAL_AD_SKIP, settings.experimentalAdSkipEnabled)
            .putBoolean(KEY_MP2_AUDIO_ENABLED, settings.mp2AudioEnabled)
            .putBoolean(KEY_SHOW_PLAYBACK_CLOCK, settings.showPlaybackClock)
            .putBoolean(KEY_SHOW_PLAYBACK_PROGRESS_LINE, settings.showPlaybackProgressLine)
            .putString(KEY_VIDEO_DECODER_MODE, settings.videoDecoderMode.storageKey)
            .putString(KEY_VIDEO_SCALE_MODE, settings.videoScaleMode.storageKey)
            .putString(KEY_DEVICE_MODE, settings.deviceMode.storageKey)
            .putInt(KEY_INTRO_SKIP_DEFAULT, settings.defaultIntroSkipSeconds.coerceIn(0, MAX_INTRO_SKIP_SECONDS))
            .putString(KEY_INTRO_SKIP_OVERRIDES, json.encodeToString(settings.introSkipOverrides))
            .putInt(KEY_OUTRO_SKIP_DEFAULT, settings.defaultOutroSkipSeconds.coerceIn(0, MAX_OUTRO_SKIP_SECONDS))
            .putString(KEY_OUTRO_SKIP_OVERRIDES, json.encodeToString(settings.outroSkipOverrides))
            .putString(KEY_TV_SOURCES, json.encodeToString(settings.tvSources))
            .apply()
        settings
    }

    private fun readCustomVideoApiLines(): List<CustomVideoApiLine> {
        val raw = prefs.getString(KEY_CUSTOM_VIDEO_API_LINES, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<CustomVideoApiLine>>(raw) }
            .getOrDefault(emptyList())
    }

    private fun readAiModelConfigs(providerId: String): Map<String, AiModelConfig> {
        val raw = prefs.getString(KEY_AI_MODEL_CONFIGS, null)
        if (raw != null) {
            return runCatching { json.decodeFromString<Map<String, AiModelConfig>>(raw) }
                .getOrDefault(emptyMap())
        }
        val model = prefs.getString(KEY_AI_MODEL_NAME, null)
        val key = prefs.getString(KEY_AI_API_KEY, null)
        val provider = AiProviders.find(providerId)
        if (provider.isCustom || (model == null && key == null)) return emptyMap()
        return mapOf(provider.id to AiModelConfig(model.orEmpty(), key.orEmpty()))
    }

    private companion object {
        const val KEY_HOME_API_LINE_ID = "home_api_line_id"
        const val KEY_HOME_SOURCE_PROMPT_HANDLED = "home_source_prompt_handled"
        const val KEY_CUSTOM_VIDEO_API_LINES = "custom_video_api_lines"
        const val KEY_USE_DEFAULT_VIDEO_SOURCES = "use_default_video_sources"
        const val KEY_SHOW_DOUBAN_HOT = "show_douban_hot"
        const val KEY_THEME = "theme"
        const val KEY_FONT_SCALE = "font_scale"
        const val KEY_SHOW_SHORTCUT_KEY_HINTS = "show_shortcut_key_hints"
        const val KEY_AI_PROVIDER_ID = "ai_provider_id"
        const val KEY_AI_MODEL_NAME = "ai_model_name"
        const val KEY_AI_API_KEY = "ai_api_key"
        const val KEY_AI_MODEL_CONFIGS = "ai_model_configs"
        const val KEY_CUSTOM_AI_CONFIG = "custom_ai_config"
        const val KEY_CHECK_UPDATES_ON_STARTUP = "check_updates_on_startup"
        const val KEY_PLAYBACK_AGENT_AUTO_SWITCH = "playback_agent_auto_switch"
        const val KEY_PLATFORM_LIVE_DANMAKU_ENABLED = "platform_live_danmaku_enabled"
        const val KEY_DANMAKU_FONT_SIZE_SP = "danmaku_font_size_sp"
        const val KEY_DANMAKU_ALPHA_PERCENT = "danmaku_alpha_percent"
        const val KEY_DANMAKU_AREA_PERCENT = "danmaku_area_percent"
        const val KEY_PLAYBACK_BUFFER_SETTINGS = "playback_buffer_settings"
        const val KEY_EXPERIMENTAL_AD_SKIP = "experimental_ad_skip"
        const val KEY_MP2_AUDIO_ENABLED = "mp2_audio_enabled"
        const val KEY_SHOW_PLAYBACK_CLOCK = "show_playback_clock"
        const val KEY_SHOW_PLAYBACK_PROGRESS_LINE = "show_playback_progress_line"
        const val KEY_VIDEO_DECODER_MODE = "video_decoder_mode"
        const val KEY_VIDEO_SCALE_MODE = "video_scale_mode"
        const val KEY_DEVICE_MODE = "device_mode"
        const val KEY_INTRO_SKIP_DEFAULT = "intro_skip_default_seconds"
        const val KEY_INTRO_SKIP_OVERRIDES = "intro_skip_movie_overrides"
        const val KEY_OUTRO_SKIP_DEFAULT = "outro_skip_default_seconds"
        const val KEY_OUTRO_SKIP_OVERRIDES = "outro_skip_movie_overrides"
        const val KEY_TV_SOURCES = "tv_sources"
    }
}
