package com.tvbox.app.domain

import kotlinx.serialization.Serializable

data class AppSettings(
    val homeApiLineId: String = "liangzi",
    val homeSourcePromptHandled: Boolean = false,
    val customVideoApiLines: List<CustomVideoApiLine> = emptyList(),
    val useDefaultVideoSources: Boolean = true,
    val showDoubanHot: Boolean = true,
    val theme: TvTheme = TvTheme.Default,
    val fontScale: TvFontScale = TvFontScale.Normal,
    val showShortcutKeyHints: Boolean = true,
    val aiProviderId: String = AiProviders.default.id,
    val aiModelConfigs: Map<String, AiModelConfig> = emptyMap(),
    val customAiConfig: CustomAiConfig? = null,
    val checkUpdatesOnStartup: Boolean = true,
    val playbackAgentAutoSwitchEnabled: Boolean = true,
    val platformLiveDanmakuEnabled: Boolean = true,
    val danmakuFontSizeSp: Int = 21,
    val danmakuAlphaPercent: Int = 100,
    val danmakuAreaPercent: Int = 50,
    val experimentalAdSkipEnabled: Boolean = true,
    val videoDecoderMode: VideoDecoderMode = VideoDecoderMode.Auto,
    val mp2AudioEnabled: Boolean = true,
    val showPlaybackClock: Boolean = true,
    val showPlaybackProgressLine: Boolean = true,
    val videoScaleMode: VideoScaleMode = VideoScaleMode.Fit,
    val deviceMode: DeviceMode = DeviceMode.Television,
    val defaultIntroSkipSeconds: Int = 0,
    val introSkipOverrides: Map<String, Int> = emptyMap(),
    val defaultOutroSkipSeconds: Int = 0,
    val outroSkipOverrides: Map<String, Int> = emptyMap(),
    val tvSources: TvSourceSettings = TvSourceSettings(),
    val playbackBufferSettings: PlaybackBufferSettings = PlaybackBufferSettings(),
)

@Serializable
data class TvSourceSettings(
    val useDefaultSources: Boolean = true,
    val customSources: List<CustomTvSource> = emptyList(),
) {
    val hasEnabledSources: Boolean get() = useDefaultSources || customSources.isNotEmpty()
}

@Serializable
data class CustomTvSource(
    val id: String,
    val name: String,
    val subscriptionUrl: String?,
    val selectedGroups: Set<String>,
    val channelCount: Int,
    val localChannels: List<LiveChannel> = emptyList(),
)

enum class DeviceMode(val storageKey: String, val displayName: String, val description: String) {
    Television("tv", "电视模式", "电视和盒子保持横屏，竖屏短剧在横屏窗口中显示。"),
    Mobile("mobile", "手机模式", "浏览页面使用竖屏触控布局，点播按影片比例切换横竖屏。"),
    ;

    companion object {
        fun fromStorageKey(value: String?): DeviceMode =
            entries.firstOrNull { it.storageKey == value } ?: Television
    }
}

enum class VideoDecoderMode(val storageKey: String, val displayName: String, val description: String) {
    Auto("auto", "自动（推荐）", "由系统和播放器选择适合的解码器"),
    PreferHardware("prefer_hardware", "优先硬解", "优先使用设备的硬件解码器，降低 CPU 负担"),
    PreferSoftware("prefer_software", "优先软解", "硬解花屏或黑屏时可尝试，较吃 CPU"),
    ;

    companion object {
        fun fromStorageKey(value: String?): VideoDecoderMode =
            entries.firstOrNull { it.storageKey == value } ?: Auto
    }
}

enum class VideoScaleMode(val storageKey: String, val displayName: String, val description: String) {
    Fit("fit", "自适应", "保持原始比例并完整显示；影片与屏幕比例不同时可能留黑边。"),
    Zoom("zoom", "裁剪铺满", "保持原始比例铺满屏幕；画面边缘可能被裁剪。"),
    Fill("fill", "拉伸铺满", "铺满屏幕并完整显示；人物和画面比例可能变形。"),
    ;

    companion object {
        fun fromStorageKey(value: String?): VideoScaleMode =
            entries.firstOrNull { it.storageKey == value } ?: Fit
    }
}

enum class TvTheme(
    val storageKey: String,
    val displayName: String,
) {
    Default("default", "默认主题"),
    Cinema("cinema", "影院主题"),
    Immersive("immersive", "沉浸主题"),
    ;

    companion object {
        fun fromStorageKey(value: String?): TvTheme =
            entries.firstOrNull { it.storageKey == value } ?: Default
    }
}

enum class TvFontScale(
    val storageKey: String,
    val displayName: String,
    val typographyScale: Float,
) {
    Normal("normal", "正常", 1f),
    Large("large", "大", 1.18f),
    ExtraLarge("extra_large", "超大", 1.36f),
    ;

    companion object {
        fun fromStorageKey(value: String?): TvFontScale =
            entries.firstOrNull { it.storageKey == value } ?: Normal
    }
}

@Serializable
data class CustomVideoApiLine(
    val id: String,
    val name: String,
    val baseUrl: String,
) {
    fun toApiLine(): ApiLine {
        return ApiLine(
            id = id,
            name = name,
            baseUrls = listOf(baseUrl),
        )
    }
}

fun List<CustomVideoApiLine>.toApiLines(): List<ApiLine> {
    return map { it.toApiLine() }
}

@Serializable
data class AiModelConfig(val modelId: String, val apiKey: String)

@Serializable
data class CustomAiConfig(val apiBaseUrl: String, val modelId: String, val apiKey: String)

data class AiProvider(
    val id: String,
    val name: String,
    val apiBaseUrl: String,
    val defaultModel: String,
    val isCustom: Boolean = false,
) {
    val chatCompletionsUrl: String
        get() {
            val normalized = apiBaseUrl.trim().trimEnd('/')
            return if (normalized.endsWith("/chat/completions")) {
                normalized
            } else {
                "$normalized/chat/completions"
            }
        }
}

object AiProviders {
    val custom = AiProvider("custom", "自定义", "", "", isCustom = true)

    val all = listOf(
        AiProvider(
            id = "agnes",
            name = "Agnes",
            apiBaseUrl = "https://apihub.agnes-ai.com/v1/chat/completions",
            defaultModel = "agnes-2.5-flash",
        ),
        AiProvider(
            id = "deepseek",
            name = "DeepSeek",
            apiBaseUrl = "https://api.deepseek.com",
            defaultModel = "deepseek-v4-flash",
        ),
        AiProvider(
            id = "siliconflow",
            name = "SiliconFlow",
            apiBaseUrl = "https://api.siliconflow.cn/v1",
            defaultModel = "Qwen/Qwen2.5-7B-Instruct",
        ),
        AiProvider(
            id = "qwen",
            name = "Qwen",
            apiBaseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
            defaultModel = "qwen-plus",
        ),
        custom,
    )

    val default: AiProvider = all.first()

    fun find(id: String): AiProvider = all.firstOrNull { it.id == id } ?: default
}
