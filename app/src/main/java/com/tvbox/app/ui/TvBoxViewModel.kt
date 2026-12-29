package com.tvbox.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvbox.app.data.AppSettingsRepository
import com.tvbox.app.BuildConfig
import com.tvbox.app.data.AiApiEndpoints
import com.tvbox.app.data.AiModelListResult
import com.tvbox.app.data.fetchAiModels
import com.tvbox.app.data.isAiApiKey
import com.tvbox.app.data.isAiModelId
import com.tvbox.app.data.resolveCustomAiApiKey
import com.tvbox.app.data.AiRecommendationRepository
import com.tvbox.app.data.AppUpdateRepository
import com.tvbox.app.data.BilibiliLoginStatus
import com.tvbox.app.data.DefaultAiRecommendationRepository
import com.tvbox.app.data.DefaultMovieRepository
import com.tvbox.app.data.DefaultLiveRepository
import com.tvbox.app.data.CustomTvRefresh
import com.tvbox.app.data.DefaultDoubanHotRepository
import com.tvbox.app.data.DoubanHotRepository
import com.tvbox.app.data.HistoryRepository
import com.tvbox.app.data.LiveLinePreferences
import com.tvbox.app.data.LiveRepository
import com.tvbox.app.data.LOCAL_TV_SOURCE_PATH_HINT
import com.tvbox.app.data.LocalTvPathPermissionRequired
import com.tvbox.app.data.normalizeLocalTvSourcePath
import com.tvbox.app.data.MovieRepository
import com.tvbox.app.data.OnlineTitleSuggestionRepository
import com.tvbox.app.data.TitleSuggestionRepository
import com.tvbox.app.data.VideoSourceCatalogRepository
import com.tvbox.app.data.MovieDetailUpdate
import com.tvbox.app.data.PlaybackHealthRepository
import com.tvbox.app.data.DefaultPlatformLiveRepository
import com.tvbox.app.data.PlatformLiveRepository
import com.tvbox.app.data.PlatformLiveFavoritesRepository
import com.tvbox.app.data.PhoneFormServer
import com.tvbox.app.data.PhoneFormSubmission
import com.tvbox.app.data.PhoneSearchServer
import com.tvbox.app.data.PhoneSearchMode
import com.tvbox.app.data.phoneFormLocalAddress
import com.tvbox.app.data.aiConfigServer
import com.tvbox.app.data.customAiConfigServer
import com.tvbox.app.data.userAiRequestConfigOrNull
import com.tvbox.app.data.videoApiConfigServer
import com.tvbox.app.data.normalizeTvSubscriptionUrl
import com.tvbox.app.data.tvSourcePhoneForm
import com.tvbox.app.data.getHomeCategoriesOrNull
import com.tvbox.app.data.loadAvailableHomeCatalog
import com.tvbox.app.data.probeHomeSources
import com.tvbox.app.domain.AiRecommendationItem
import com.tvbox.app.domain.AiModelConfig
import com.tvbox.app.domain.AppSettings
import com.tvbox.app.domain.inheritPlaybackSkipDefaults
import com.tvbox.app.domain.playbackSkipTitle
import com.tvbox.app.domain.withIntroSkipOverride
import com.tvbox.app.domain.MAX_OUTRO_SKIP_SECONDS
import com.tvbox.app.domain.withOutroSkipOverride
import com.tvbox.app.domain.DeviceMode
import com.tvbox.app.domain.AiProviders
import com.tvbox.app.domain.ApiLine
import com.tvbox.app.domain.AppUpdate
import com.tvbox.app.domain.Category
import com.tvbox.app.domain.CustomAiConfig
import com.tvbox.app.domain.CustomVideoApiLine
import com.tvbox.app.domain.CustomTvSource
import com.tvbox.app.domain.DoubanHotItem
import com.tvbox.app.domain.HomeCatalogFacets
import com.tvbox.app.domain.HomeCatalogFilters
import com.tvbox.app.domain.homeCatalogKind
import com.tvbox.app.domain.homeFilterSupport
import com.tvbox.app.domain.observe
import com.tvbox.app.domain.LiveChannel
import com.tvbox.app.domain.LiveChannelCatalog
import com.tvbox.app.domain.Movie
import com.tvbox.app.domain.PagedMovies
import com.tvbox.app.domain.PlaybackAgent
import com.tvbox.app.domain.PlaybackAgentDecision
import com.tvbox.app.domain.PlaybackBufferSettings
import com.tvbox.app.domain.PlaybackHealthSnapshot
import com.tvbox.app.domain.PlaybackIssueType
import com.tvbox.app.domain.PlatformLiveCategory
import com.tvbox.app.domain.PlatformLiveParentCategory
import com.tvbox.app.domain.PlatformLiveRoom
import com.tvbox.app.domain.PlatformLiveSite
import com.tvbox.app.domain.ResolvedPlatformLiveStream
import com.tvbox.app.domain.WatchHistoryItem
import com.tvbox.app.domain.continueWatching
import com.tvbox.app.domain.TvTheme
import com.tvbox.app.domain.VideoDecoderMode
import com.tvbox.app.domain.TvFontScale
import com.tvbox.app.domain.TvSourceSettings
import com.tvbox.app.domain.findBestTitleMatchIndex
import com.tvbox.app.domain.playbackHealthKey
import com.tvbox.app.domain.resumeEpisodeIndex
import com.tvbox.app.domain.toApiLines
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.UUID
import kotlin.coroutines.ContinuationInterceptor

enum class TvScreen {
    Home,
    ImmersiveCatalog,
    History,
    Search,
    Detail,
    Player,
    Live,
    PlatformLive,
    Settings,
    AiRecommend,
}

enum class HomeFeedMode {
    DoubanHot,
    Catalog,
}

enum class PlatformLiveDestination {
    Sites,
    Favorites,
    ParentCategories,
    Categories,
    Rooms,
    Player,
}

data class AiRecommendationUiItem(
    val recommendation: AiRecommendationItem,
)

data class HistoryResumeState(
    val item: WatchHistoryItem,
    val searching: Boolean = true,
    val recoveryEnabled: Boolean = true,
    val failedUrls: Set<String> = emptySet(),
    val failurePositionMs: Long? = null,
)

data class TvBoxUiState(
    val screen: TvScreen = TvScreen.Home,
    val settingsReturnScreen: TvScreen = TvScreen.Home,
    val apiLines: List<ApiLine> = emptyList(),
    val selectedApiLineId: String = "",
    val homeSourcePicker: HomeSourcePickerState? = null,
    val categories: List<Category> = emptyList(),
    val homeFeedMode: HomeFeedMode = HomeFeedMode.DoubanHot,
    val selectedParentCategoryId: Int? = null,
    val selectedCategoryId: Int? = null,
    val homeCatalogFilters: HomeCatalogFilters = HomeCatalogFilters(),
    val homeCatalogFacets: HomeCatalogFacets = HomeCatalogFacets(),
    val movies: List<Movie> = emptyList(),
    val doubanHotMovies: List<DoubanHotItem> = emptyList(),
    val doubanHotFallbackActive: Boolean = false,
    val homeNotice: String? = null,
    val immersiveHomeNavigationVisible: Boolean = false,
    val resolvingDoubanHotId: String? = null,
    val page: Int = 1,
    val pageCount: Int = 1,
    val total: Int = 0,
    val homeLoading: Boolean = false,
    val loadingMore: Boolean = false,
    val homeError: String? = null,
    val homeLoadMoreFailed: Boolean = false,
    val historyItems: List<WatchHistoryItem> = emptyList(),
    val searchQuery: String = "",
    val searchTitleSuggestions: List<String> = emptyList(),
    val searchResults: List<Movie> = emptyList(),
    val searchLoading: Boolean = false,
    val searchError: String? = null,
    val searchCompletedSources: Int = 0,
    val searchTotalSources: Int = 0,
    val searchFailedSources: Int = 0,
    val detailMovie: Movie? = null,
    val historyResume: HistoryResumeState? = null,
    val detailLoading: Boolean = false,
    val detailError: String? = null,
    val detailCompletedSources: Int = 0,
    val detailTotalSources: Int = 0,
    val detailReturnScreen: TvScreen = TvScreen.Home,
    val selectedSourceIndex: Int = 0,
    val selectedEpisodeIndex: Int = 0,
    val playerSourceIndex: Int = 0,
    val playerEpisodeIndex: Int = 0,
    val playerStartPositionMs: Long = 0L,
    val playerCanSkipIntro: Boolean = false,
    val phoneSearchSessionMode: PhoneSearchMode? = null,
    val phoneSearchUrl: String? = null,
    val phoneSearchError: String? = null,
    val phoneSearchCompletedNonce: Int = 0,
    val playerSpeed: Float = 1f,
    val playerPlayWhenReady: Boolean = true,
    val liveCatalog: LiveChannelCatalog = LiveChannelCatalog(),
    val liveSourceId: String? = null,
    val liveChannelIndex: Int = 0,
    internal val livePlaybackOverride: LiveChannel? = null,
    val liveLineIndex: Int = 0,
    val liveSelectionId: Long = 0,
    val liveLoading: Boolean = false,
    val liveError: String? = null,
    val platformLiveDestination: PlatformLiveDestination = PlatformLiveDestination.Sites,
    val platformLiveSites: List<PlatformLiveSite> = emptyList(),
    val platformLiveFavorites: List<PlatformLiveRoom> = emptyList(),
    val platformLiveFavoriteError: String? = null,
    val bilibiliLogin: BilibiliLoginStatus? = null,
    val bilibiliLoginStatusError: String? = null,
    val bilibiliLoginDialogVisible: Boolean = false,
    val bilibiliLoginSwitching: Boolean = false,
    val bilibiliLoginQrUrl: String? = null,
    val bilibiliLoginMessage: String = "",
    val platformLivePlayerReturnDestination: PlatformLiveDestination = PlatformLiveDestination.Rooms,
    val platformLiveSelectedSite: PlatformLiveSite? = null,
    val platformLiveParentCategories: List<PlatformLiveParentCategory> = emptyList(),
    val platformLiveSelectedParentCategory: PlatformLiveParentCategory? = null,
    val platformLiveCategories: List<PlatformLiveCategory> = emptyList(),
    val platformLiveSelectedCategory: PlatformLiveCategory? = null,
    val platformLiveRooms: List<PlatformLiveRoom> = emptyList(),
    val platformLiveRoomQuery: String = "",
    val platformLiveRoomIndex: Int = 0,
    val platformLiveRoomPage: Int = 1,
    val platformLiveRoomPageCount: Int = 1,
    val platformLiveLoading: Boolean = false,
    val platformLiveLoadingMore: Boolean = false,
    val platformLiveLoadMoreFailed: Boolean = false,
    val platformLiveResolving: Boolean = false,
    val platformLiveError: String? = null,
    val platformLiveStream: ResolvedPlatformLiveStream? = null,
    val availableUpdate: AppUpdate? = null,
    val updateDialogVisible: Boolean = false,
    val updateChecking: Boolean = false,
    val updateDownloading: Boolean = false,
    val updateDownloadProgress: Int? = null,
    val updateDownloadedApkPath: String? = null,
    val updateAutoInstallPath: String? = null,
    val updateAwaitingInstallPermission: Boolean = false,
    val updateExporting: Boolean = false,
    val updateExportMessage: String? = null,
    val updateError: String? = null,
    val appSettings: AppSettings = AppSettings(),
    val tvSourceEditor: TvSourceEditorState? = null,
    val appSettingsLoaded: Boolean = false,
    val playbackHealth: PlaybackHealthSnapshot = PlaybackHealthSnapshot(),
    val aiQuery: String = "",
    val aiTitle: String = "推荐",
    val aiResults: List<AiRecommendationUiItem> = emptyList(),
    val aiLoading: Boolean = false,
    val aiVoiceListening: Boolean = false,
    val aiError: String? = null,
    val aiResolvingKeyword: String? = null,
    val aiConfigDialogVisible: Boolean = false,
    val aiConfigServerUrl: String? = null,
    val aiConfigServerError: String? = null,
    val aiConfigSavedMessage: String? = null,
    val videoApiConfigDialogVisible: Boolean = false,
    val videoApiConfigServerUrl: String? = null,
    val videoApiConfigServerError: String? = null,
    val videoApiConfigSavedMessage: String? = null,
) {
    val liveChannels: List<LiveChannel>
        get() = liveCatalog.channelsFor(liveSourceId)

    val livePlayingChannel: LiveChannel?
        get() = livePlaybackOverride ?: liveChannels.getOrNull(liveChannelIndex)

    val canLoadMore: Boolean
        get() = page < pageCount && homeError == null && !homeLoading && !loadingMore

    val canShowDoubanHot: Boolean
        get() = appSettings.useDefaultVideoSources && appSettings.showDoubanHot

    val isShowingDoubanHot: Boolean
        get() = canShowDoubanHot && homeFeedMode == HomeFeedMode.DoubanHot && !doubanHotFallbackActive

    val homeItemCount: Int
        get() = if (isShowingDoubanHot) doubanHotMovies.size else movies.size

    val selectedApiLine: ApiLine?
        get() = apiLines.firstOrNull { it.id == selectedApiLineId }

    val visiblePlatformLiveRooms: List<PlatformLiveRoom>
        get() = if (platformLiveRoomQuery.isBlank()) platformLiveRooms else platformLiveRooms.filter { room ->
            room.anchor.contains(platformLiveRoomQuery, ignoreCase = true) ||
                room.title.contains(platformLiveRoomQuery, ignoreCase = true)
        }

    val preferredHomeApiLine: ApiLine?
        get() = apiLines.firstOrNull { it.id == appSettings.homeApiLineId }

    internal val aiConfigured: Boolean
        get() = appSettings.userAiRequestConfigOrNull() != null

    internal val aiInputEnabled: Boolean
        get() = appSettingsLoaded && aiConfigured && !aiLoading && !aiVoiceListening && aiResolvingKeyword == null

    internal val phoneSearchMode: PhoneSearchMode?
        get() = when (screen) {
            TvScreen.Search -> PhoneSearchMode.Search
            TvScreen.AiRecommend -> PhoneSearchMode.AiRecommend
            else -> null
        }

    val phoneSearchDialogVisible: Boolean
        get() = phoneSearchSessionMode != null && phoneSearchSessionMode == phoneSearchMode

    internal val showCinemaNavigation: Boolean
        get() = appSettings.theme == TvTheme.Cinema && when (screen) {
            TvScreen.Live, TvScreen.Player, TvScreen.PlatformLive -> false
            else -> true
        }
}

class TvBoxViewModel(
    private val repository: MovieRepository = DefaultMovieRepository(),
    private val doubanHotRepository: DoubanHotRepository = DefaultDoubanHotRepository(),
    private val liveRepository: LiveRepository = DefaultLiveRepository(),
    private val platformLiveRepository: PlatformLiveRepository = DefaultPlatformLiveRepository(),
    private val aiRecommendationRepository: AiRecommendationRepository = DefaultAiRecommendationRepository(),
    private val appUpdateRepository: AppUpdateRepository = DefaultAppUpdateRepositoryPlaceholder(),
    private val appSettingsRepository: AppSettingsRepository = DefaultAppSettingsRepositoryPlaceholder(),
    private val videoSourceCatalogRepository: VideoSourceCatalogRepository? = null,
    private val playbackHealthRepository: PlaybackHealthRepository = DefaultPlaybackHealthRepositoryPlaceholder(),
    private val historyRepository: HistoryRepository,
    private val platformLiveFavoritesRepository: PlatformLiveFavoritesRepository,
    private val localTvFileReader: suspend (String) -> Pair<String, List<LiveChannel>> = {
        error("当前设备无法读取文件路径。")
    },
    private val phoneSearchHostProvider: () -> String = ::phoneFormLocalAddress,
    private val liveLinePreferences: LiveLinePreferences = LiveLinePreferences.inMemory(),
    private val titleSuggestionRepository: TitleSuggestionRepository = OnlineTitleSuggestionRepository(),
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope) {
    private val _state = MutableStateFlow(TvBoxUiState())
    val state: StateFlow<TvBoxUiState> = _state.asStateFlow()

    private var homeJob: Job? = null
    private val _immersiveCatalog = MutableStateFlow<ImmersiveCatalogState?>(null)
    internal val immersiveCatalog = _immersiveCatalog.asStateFlow()
    private var immersiveCatalogJob: Job? = null
    private var immersiveCatalogSession = 0L
    private var homeSourceProbeJob: Job? = null
    private var videoSourceSyncJob: Job? = null
    private var videoSourceSettingsLoaded = false
    private var pendingDefaultVideoSources: List<ApiLine>? = null
    private var doubanHotResolveJob: Job? = null
    private var searchJob: Job? = null
    private var titleSuggestionJob: Job? = null
    private var detailJob: Job? = null
    private var historyResumeJob: Job? = null
    private var watchNextResumeJob: Job? = null
    private val initializationJob: Job
    private var retryDetailRequest: (() -> Unit)? = null
    private var liveJob: Job? = null
    private var tvSubscriptionRefreshJob: Job? = null
    private var tvSubscriptionRefreshForeground = false
    private var tvSourcePreviewJob: Job? = null
    private var activeTvSourceForm: PhoneFormServer? = null
    private var platformLiveJob: Job? = null
    private var platformLiveResolveJob: Job? = null
    private var bilibiliLoginJob: Job? = null
    private var bilibiliStatusJob: Job? = null
    private var platformLiveRecoveryInProgress = false
    private var deviceLiveRefreshedDuringRecovery = false
    private val platformLiveFavoritesMutex = Mutex()
    private val historyWriteMutex = Mutex()
    private var aiJob: Job? = null
    private var aiLookupJob: Job? = null
    private var updateJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var updateInstallStateJob: Job? = null
    private var settingsWriteJob: Job? = null
    private var activeAiConfigServer: PhoneFormServer? = null
    private var activeVideoConfigServer: PhoneFormServer? = null
    private var phoneSearchServer: PhoneSearchServer? = null
    private var phoneSearchStartJob: Job? = null
    private var phoneSearchGeneration = 0L
    private val playbackAgent = PlaybackAgent()

    init {
        restorePendingUpdateDownload()
        val defaultApiLineId = repository.apiLines.firstOrNull()?.id.orEmpty()
        _state.update {
            it.copy(
                apiLines = repository.apiLines,
                selectedApiLineId = defaultApiLineId,
            )
        }
        loadPlatformLiveFavorites()
        initializationJob = viewModelScope.launch {
            val settings = runCatching { appSettingsRepository.getSettings() }
                .getOrDefault(AppSettings())
            videoSourceCatalogRepository?.loadCachedSources()?.let(repository::replaceDefaultApiLines)
            repository.updateCustomApiLines(settings.customVideoApiLines.toApiLines())
            repository.setDefaultApiLinesEnabled(settings.useDefaultVideoSources)
            val availableApiLines = repository.apiLines
            val selectedApiLineId = settings.homeApiLineId
                .takeIf { apiLineId -> availableApiLines.any { it.id == apiLineId } }
                ?: availableApiLines.firstOrNull()?.id.orEmpty()
            val playbackHealth = runCatching { playbackHealthRepository.getSnapshot() }
                .getOrDefault(PlaybackHealthSnapshot())
            _state.update {
                it.copy(
                    apiLines = availableApiLines,
                    selectedApiLineId = selectedApiLineId,
                    homeFeedMode = if (settings.useDefaultVideoSources && settings.showDoubanHot) {
                        it.homeFeedMode
                    } else HomeFeedMode.Catalog,
                    appSettings = settings,
                    appSettingsLoaded = true,
                    playbackHealth = playbackHealth,
                )
            }
            if (_state.value.screen == TvScreen.Live) loadLiveChannels()
            scheduleTvSubscriptionRefresh()
            loadHistory()
            videoSourceSettingsLoaded = true
            syncVideoSources()
            if (settings.homeSourcePromptHandled || availableApiLines.isEmpty()) {
                refreshHome()
            } else {
                _state.update { it.copy(homeSourcePicker = HomeSourcePickerState(onboarding = true)) }
                startHomeSourceProbe()
            }
            if (settings.checkUpdatesOnStartup) {
                checkForAppUpdate()
            }
        }
    }

    fun syncVideoSources() {
        val catalog = videoSourceCatalogRepository ?: return
        if (!videoSourceSettingsLoaded || !_state.value.appSettings.useDefaultVideoSources ||
            videoSourceSyncJob?.isActive == true
        ) return
        videoSourceSyncJob = viewModelScope.launch {
            try {
                val sources = catalog.refreshSources()
                currentCoroutineContext().ensureActive()
                if (sources != null) pendingDefaultVideoSources = sources
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // A network or verification failure leaves the active list intact.
            }
        }
    }

    // Apply only at navigation or refresh boundaries so a scan or playback keeps its source set.
    private fun applyPendingVideoSources(): Boolean {
        val pending = pendingDefaultVideoSources ?: return false
        val state = _state.value
        if (state.homeSourcePicker != null || !state.appSettings.useDefaultVideoSources) return false
        pendingDefaultVideoSources = null
        repository.replaceDefaultApiLines(pending)
        val lines = repository.apiLines
        if (lines == state.apiLines) return false
        val active = lines.firstOrNull { it.id == state.selectedApiLineId }
            ?: lines.firstOrNull { it.id == state.appSettings.homeApiLineId }
            ?: lines.firstOrNull()
        val homeChanged = active != state.selectedApiLine
        if (homeChanged) homeJob?.cancel()
        _state.update {
            if (homeChanged) {
                it.copy(
                    apiLines = lines,
                    selectedApiLineId = active?.id.orEmpty(),
                    selectedParentCategoryId = null,
                    selectedCategoryId = null,
                    homeCatalogFilters = HomeCatalogFilters(),
                    homeCatalogFacets = HomeCatalogFacets(),
                    categories = emptyList(),
                    movies = emptyList(),
                    doubanHotMovies = emptyList(),
                    page = 1,
                    pageCount = 1,
                    total = 0,
                    homeError = null,
                    homeNotice = null,
                )
            } else it.copy(apiLines = lines)
        }
        return homeChanged
    }

    fun refreshHome(forceRefresh: Boolean = false) {
        if (_state.value.screen == TvScreen.Home) applyPendingVideoSources()
        _state.update { state ->
            if (state.homeFeedMode == HomeFeedMode.DoubanHot) {
                state.copy(doubanHotFallbackActive = false, homeNotice = null)
            } else {
                state
            }
        }
        loadHomePage(reset = true, forceRefresh = forceRefresh)
    }

    fun selectDoubanHot() {
        val current = _state.value
        if (!current.appSettingsLoaded || !current.canShowDoubanHot) return
        if (current.isShowingDoubanHot && current.doubanHotMovies.isNotEmpty()) return
        _state.update {
            it.copy(
                homeFeedMode = HomeFeedMode.DoubanHot,
                selectedParentCategoryId = null,
                selectedCategoryId = null,
                homeCatalogFilters = HomeCatalogFilters(),
                homeCatalogFacets = HomeCatalogFacets(),
                movies = emptyList(),
                doubanHotMovies = emptyList(),
                doubanHotFallbackActive = false,
                homeNotice = null,
                page = 1,
                pageCount = 1,
                total = 0,
            )
        }
        loadHomePage(reset = true)
    }

    fun selectParentCategory(parentCategoryId: Int?) {
        val current = _state.value
        if (current.selectedParentCategoryId == parentCategoryId && current.homeFeedMode == HomeFeedMode.Catalog) return
        _state.update {
            it.copy(
                homeFeedMode = HomeFeedMode.Catalog,
                selectedParentCategoryId = parentCategoryId,
                selectedCategoryId = null,
                homeCatalogFilters = HomeCatalogFilters(),
                homeCatalogFacets = HomeCatalogFacets(),
                movies = emptyList(),
                doubanHotFallbackActive = false,
                homeNotice = null,
                page = 1,
                pageCount = 1,
                total = 0,
            )
        }
        loadHomePage(reset = true)
    }

    fun updateShowDoubanHot(show: Boolean) {
        val current = _state.value
        if (!current.appSettingsLoaded || current.appSettings.showDoubanHot == show) return
        val settings = current.appSettings.copy(showDoubanHot = show)
        if (!show) doubanHotResolveJob?.cancel()
        saveSettings(settings)
        _state.update {
            if (show) it.copy(appSettings = settings)
            else it.copy(appSettings = settings, doubanHotMovies = emptyList(), resolvingDoubanHotId = null)
        }
        if (!show && current.homeFeedMode == HomeFeedMode.DoubanHot) {
            selectParentCategory(null)
        } else if (show && current.homeFeedMode == HomeFeedMode.Catalog && current.selectedParentCategoryId == null) {
            selectDoubanHot()
        }
    }

    fun selectChildCategory(categoryId: Int?) {
        val current = _state.value
        if (current.selectedCategoryId == categoryId) return
        val parentCategoryId = current.categories
            .firstOrNull { it.id == categoryId }
            ?.parentId
            ?.takeIf { it > 0 }
            ?: current.selectedParentCategoryId
        _state.update {
            it.copy(
                homeFeedMode = HomeFeedMode.Catalog,
                selectedParentCategoryId = parentCategoryId,
                selectedCategoryId = categoryId,
                homeCatalogFilters = if (parentCategoryId == current.selectedParentCategoryId) it.homeCatalogFilters else HomeCatalogFilters(),
                homeCatalogFacets = if (parentCategoryId == current.selectedParentCategoryId) it.homeCatalogFacets else HomeCatalogFacets(),
                movies = emptyList(),
                doubanHotFallbackActive = false,
                homeNotice = null,
                page = 1,
                pageCount = 1,
                total = 0,
            )
        }
        loadHomePage(reset = true)
    }

    fun selectHomeCatalogFilters(filters: HomeCatalogFilters) {
        val current = _state.value
        if (current.homeFeedMode != HomeFeedMode.Catalog || current.selectedParentCategoryId == null ||
            current.homeCatalogFilters == filters
        ) return
        val options = current.homeCatalogFacets
        if ((filters.area != null && options.areas.none { it.value == filters.area }) ||
            (filters.year != null && filters.year !in options.years) ||
            (filters.genre != null && filters.genre !in options.genres)
        ) return
        _state.update { it.copy(homeCatalogFilters = filters) }
        loadHomePage(reset = true)
    }

    fun selectApiLine(apiLineId: String) {
        updateHomeApiLine(apiLineId)
    }

    fun openHomeSourcePicker() {
        if (_state.value.homeSourcePicker != null) return
        if (applyPendingVideoSources()) refreshHome()
        if (_state.value.apiLines.isEmpty()) return
        _state.update { it.copy(homeSourcePicker = HomeSourcePickerState(onboarding = false)) }
    }

    fun startHomeSourceProbe() {
        val picker = _state.value.homeSourcePicker ?: return
        if (picker.testing) return
        val lines = _state.value.apiLines.distinctBy { it.id }
        _state.update {
            it.copy(homeSourcePicker = picker.copy(testing = true, tested = false, probes = emptyMap()))
        }
        homeSourceProbeJob = viewModelScope.launch {
            repository.probeHomeSources(lines).collect { result ->
                currentCoroutineContext().ensureActive()
                _state.update { state ->
                    val active = state.homeSourcePicker ?: return@update state
                    state.copy(homeSourcePicker = active.copy(probes = active.probes + (result.apiLineId to result)))
                }
            }
            currentCoroutineContext().ensureActive()
            _state.update { state ->
                state.copy(homeSourcePicker = state.homeSourcePicker?.copy(testing = false, tested = true))
            }
        }
    }

    fun dismissHomeSourcePicker() = finishHomeSourcePicker(null)

    fun selectHomeSource(apiLineId: String) {
        val current = _state.value
        if (current.homeSourcePicker?.testing != false || current.apiLines.none { it.id == apiLineId }) return
        finishHomeSourcePicker(apiLineId)
    }

    private fun finishHomeSourcePicker(apiLineId: String?) {
        val picker = _state.value.homeSourcePicker ?: return
        homeSourceProbeJob?.cancel()
        val current = _state.value
        val nextSettings = current.appSettings.copy(
            homeSourcePromptHandled = current.appSettings.homeSourcePromptHandled || picker.onboarding,
            homeApiLineId = apiLineId ?: current.appSettings.homeApiLineId,
        )
        if (nextSettings != current.appSettings) saveSettings(nextSettings)
        _state.update { it.copy(homeSourcePicker = null, appSettings = nextSettings) }
        if (apiLineId != null) {
            updateHomeApiLine(
                apiLineId,
                forceRefresh = picker.onboarding || apiLineId != current.appSettings.homeApiLineId,
            )
        } else if (picker.onboarding) {
            refreshHome()
        }
    }

    fun updateHomeApiLine(apiLineId: String, forceRefresh: Boolean = false) {
        val current = _state.value
        if (current.apiLines.none { it.id == apiLineId }) return
        if (!forceRefresh && current.appSettings.homeApiLineId == apiLineId && current.selectedApiLineId == apiLineId &&
            current.homeError == null
        ) return
        val settings = current.appSettings.copy(homeApiLineId = apiLineId)
        if (settings != current.appSettings) saveSettings(settings)
        _state.update {
            it.copy(
                appSettings = settings,
                selectedApiLineId = apiLineId,
                selectedParentCategoryId = null,
                selectedCategoryId = null,
                homeCatalogFilters = HomeCatalogFilters(),
                homeCatalogFacets = HomeCatalogFacets(),
                categories = emptyList(),
                movies = emptyList(),
                doubanHotMovies = emptyList(),
                doubanHotFallbackActive = false,
                homeNotice = null,
                page = 1,
                pageCount = 1,
                total = 0,
                homeError = null,
            )
        }
        refreshHome()
    }

    fun loadNextPage() {
        val current = _state.value
        if (!current.canLoadMore) return
        loadHomePage(reset = false, forceRefresh = current.homeLoadMoreFailed || current.homeNotice != null)
    }

    fun openHome() {
        if (_state.value.screen == TvScreen.AiRecommend) cancelAiLookup()
        _state.update {
            it.copy(
                screen = TvScreen.Home,
                detailReturnScreen = TvScreen.Home,
                platformLiveDestination = PlatformLiveDestination.Sites,
                platformLiveStream = null,
            )
        }
        if (applyPendingVideoSources()) refreshHome()
    }

    fun openSearch() = openSearchMode(SearchMode.Title)

    fun openAiRecommend() = openSearchMode(SearchMode.Ai)

    internal fun openSearchMode(mode: SearchMode) {
        val current = _state.value
        if (current.screen == mode.destination) return
        if (current.phoneSearchSessionMode != null) closePhoneSearchDialog()
        cancelAiLookup()
        _state.update { it.copy(screen = mode.destination, aiVoiceListening = false) }
    }

    fun openLive() {
        if (_state.value.screen == TvScreen.AiRecommend) cancelAiLookup()
        _state.update { state ->
            val opened = state.copy(screen = TvScreen.Live, liveError = null)
            val channel = state.liveChannels.getOrNull(state.liveChannelIndex)
            if (state.screen == TvScreen.Live || channel == null) opened
            else opened.copy(
                liveSelectionId = state.liveSelectionId + 1,
                liveLineIndex = liveLinePreferences.preferredIndex(state.liveSourceId, channel) ?: state.liveLineIndex,
            )
        }
        if (_state.value.livePlayingChannel == null || _state.value.liveLoading) {
            loadLiveChannels()
        }
    }

    fun openPlatformLive() {
        if (_state.value.screen == TvScreen.AiRecommend) cancelAiLookup()
        refreshBilibiliLoginStatus()
        _state.update {
            it.copy(
                screen = TvScreen.PlatformLive,
                platformLiveDestination = PlatformLiveDestination.Sites,
                platformLiveError = null,
                platformLiveStream = null,
            )
        }
        if (_state.value.platformLiveSites.isEmpty()) {
            loadPlatformLiveSites()
        } else {
            returnToPlatformLiveBrowse()
        }
    }

    fun refreshBilibiliLoginStatus() {
        bilibiliStatusJob?.cancel()
        _state.update { it.copy(bilibiliLoginStatusError = null) }
        bilibiliStatusJob = viewModelScope.launch {
            try {
                val status = platformLiveRepository.bilibiliLoginStatus()
                _state.update { it.copy(bilibiliLogin = status, bilibiliLoginStatusError = null) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.update { it.copy(bilibiliLoginStatusError = "暂时无法检查 B站账号") }
            }
        }
    }

    fun openBilibiliLoginDialog() = openBilibiliLoginDialogInternal(forceQrcode = false)

    fun switchBilibiliAccount() = openBilibiliLoginDialogInternal(forceQrcode = true)

    private fun openBilibiliLoginDialogInternal(forceQrcode: Boolean) {
        bilibiliLoginJob?.cancel()
        val alreadyLoggedIn = _state.value.bilibiliLogin?.loggedIn == true
        val showAccountOnly = alreadyLoggedIn && !forceQrcode
        _state.update {
            it.copy(
                bilibiliLoginDialogVisible = true,
                bilibiliLoginSwitching = forceQrcode && alreadyLoggedIn,
                bilibiliLoginQrUrl = null,
                bilibiliLoginMessage = if (showAccountOnly) "" else "正在获取二维码…",
            )
        }
        if (showAccountOnly) return
        bilibiliLoginJob = viewModelScope.launch {
            try {
                repeat(5) {
                    val qrcode = platformLiveRepository.bilibiliLoginQrcode()
                    _state.update { it.copy(bilibiliLoginQrUrl = qrcode.url, bilibiliLoginMessage = "请用 B站 App 扫码") }
                    var pollFailures = 0
                    polling@ for (pollIndex in 0 until 100) {
                        delay(2_000L)
                        val poll = try {
                            platformLiveRepository.bilibiliLoginPoll(qrcode.qrcodeKey)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            if (++pollFailures >= 3) {
                                _state.update { it.copy(bilibiliLoginQrUrl = null, bilibiliLoginMessage = "无法获取扫码状态，请关闭后重试") }
                                return@launch
                            }
                            _state.update { it.copy(bilibiliLoginMessage = "暂时无法检查扫码状态，正在重试…") }
                            continue@polling
                        }
                        pollFailures = 0
                        _state.update { it.copy(bilibiliLoginMessage = poll.message) }
                        when (poll.state) {
                            "success" -> {
                                refreshBilibiliLoginStatus()
                                delay(900L)
                                closeBilibiliLoginDialog()
                                return@launch
                            }
                            "expired" -> break@polling
                            "error" -> {
                                _state.update { it.copy(bilibiliLoginQrUrl = null) }
                                return@launch
                            }
                        }
                    }
                    _state.update { it.copy(bilibiliLoginQrUrl = null, bilibiliLoginMessage = "二维码已过期，正在刷新…") }
                }
                _state.update { it.copy(bilibiliLoginMessage = "扫码超时，请关闭后重试") }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.update { it.copy(bilibiliLoginQrUrl = null, bilibiliLoginMessage = "无法获取 B站登录二维码，请关闭后重试") }
            }
        }
    }

    fun closeBilibiliLoginDialog() {
        bilibiliLoginJob?.cancel()
        bilibiliLoginJob = null
        _state.update { it.copy(bilibiliLoginDialogVisible = false, bilibiliLoginSwitching = false, bilibiliLoginQrUrl = null) }
    }

    fun logoutBilibili() {
        closeBilibiliLoginDialog()
        bilibiliStatusJob?.cancel()
        viewModelScope.launch {
            runCatching { platformLiveRepository.bilibiliLogout() }
                .onFailure { error -> _state.update { it.copy(bilibiliLoginMessage = error.userMessage()) } }
                .onSuccess {
                    _state.update {
                        it.copy(
                            bilibiliLogin = BilibiliLoginStatus(loggedIn = false),
                            bilibiliLoginStatusError = null,
                            bilibiliLoginMessage = "已退出登录",
                        )
                    }
                    closeBilibiliLoginDialog()
                }
        }
    }

    fun openSettings() {
        openSettings(returnTo = TvScreen.Home)
    }

    fun openAiSettings() {
        if (_state.value.screen == TvScreen.AiRecommend) openSettings(returnTo = TvScreen.AiRecommend)
    }

    private fun openSettings(returnTo: TvScreen) {
        if (_state.value.screen == TvScreen.AiRecommend) cancelAiLookup()
        _state.update { it.copy(screen = TvScreen.Settings, settingsReturnScreen = returnTo, updateError = null) }
        refreshPlaybackHealth()
    }

    fun refreshLive() {
        loadLiveChannels(force = true)
    }

    internal fun setTvSubscriptionRefreshForeground(foreground: Boolean) {
        if (tvSubscriptionRefreshForeground == foreground) return
        tvSubscriptionRefreshForeground = foreground
        scheduleTvSubscriptionRefresh()
    }

    private fun scheduleTvSubscriptionRefresh() {
        tvSubscriptionRefreshJob?.cancel()
        tvSubscriptionRefreshJob = null
        val current = _state.value
        if (!tvSubscriptionRefreshForeground || !current.appSettingsLoaded) return
        val subscriptions = current.appSettings.tvSources.customSources.filter { it.subscriptionUrl != null }
        if (subscriptions.isEmpty()) return
        tvSubscriptionRefreshJob = viewModelScope.launch {
            while (true) {
                val refresh = liveRepository.refreshCustomSubscriptions(subscriptions) ?: break
                currentCoroutineContext().ensureActive()
                applyTvSubscriptionRefresh(refresh, subscriptions)
                delay(refresh.nextCheckInMs.coerceAtLeast(1))
            }
        }
    }

    private fun applyTvSubscriptionRefresh(refresh: CustomTvRefresh, subscriptions: List<CustomTvSource>) {
        if (refresh.sources.isEmpty()) return
        val onlineIds = subscriptions.mapTo(hashSetOf()) { it.id }
        _state.update { state ->
            if (state.liveLoading || state.appSettings.tvSources.customSources.filter { it.subscriptionUrl != null } != subscriptions ||
                state.screen != TvScreen.Live && state.liveCatalog.sources.isEmpty()
            ) return@update state
            val refreshed = refresh.sources.associateBy { it.id }
            val sources = state.liveCatalog.sources.map { if (it.id in onlineIds) refreshed[it.id] ?: it else it }
            val existingIds = sources.mapTo(hashSetOf()) { it.id }
            val catalog = LiveChannelCatalog(sources + refresh.sources.filterNot { it.id in existingIds })
            if (catalog == state.liveCatalog) return@update state
            state.withLiveCatalog(catalog, preservePlayback = state.screen == TvScreen.Live)
        }
    }

    fun openTvSourceManager() {
        val current = _state.value
        if (!current.appSettingsLoaded) return
        if (current.screen == TvScreen.Live) {
            liveJob?.cancel()
            _state.update { it.copy(liveLoading = false, livePlaybackOverride = null) }
            openSettings(returnTo = TvScreen.Live)
        }
        if (_state.value.screen == TvScreen.Settings) {
            _state.update { it.copy(tvSourceEditor = TvSourceEditorState()) }
        }
    }

    fun setDefaultTvSources(enabled: Boolean) {
        if (!_state.value.appSettingsLoaded) return
        updateTvSourceSettings(_state.value.appSettings.tvSources.copy(useDefaultSources = enabled))
    }

    fun openTvSubscription() {
        closeTvSourceQr()
        updateTvSourceEditor {
            it.copy(inputMode = TvSourceInputMode.Subscription, pickerRequested = false, pathPermissionRequired = false, error = null)
        }
    }

    fun openTvLocalImport() {
        closeTvSourceQr()
        updateTvSourceEditor {
            it.copy(inputMode = TvSourceInputMode.LocalFile, pickerRequested = true, pathPermissionRequired = false, error = null)
        }
    }

    fun onTvLocalPickerOpened() {
        updateTvSourceEditor { it.copy(pickerRequested = false) }
    }

    fun updateTvLocalFilePath(path: String) {
        updateTvSourceEditor { it.copy(filePath = path.take(2048), pathPermissionRequired = false, error = null) }
    }

    fun previewTvLocalFilePath() {
        val editor = _state.value.tvSourceEditor ?: return
        if (editor.inputMode != TvSourceInputMode.LocalFile) return
        val path = normalizeLocalTvSourcePath(editor.filePath)
        if (path == null) {
            reportTvSourceError(LOCAL_TV_SOURCE_PATH_HINT)
            return
        }
        previewLocalTvSource { localTvFileReader(path) }
    }

    fun updateTvSubscriptionAddress(address: String) {
        updateTvSourceEditor { it.copy(address = address.take(2048), error = null) }
    }

    fun previewTvSubscription() {
        val editor = _state.value.tvSourceEditor ?: return
        if (editor.inputMode != TvSourceInputMode.Subscription) return
        val url = normalizeTvSubscriptionUrl(editor.address)
        if (url == null) {
            reportTvSourceError("请输入有效的 HTTP(S) 订阅地址。")
            return
        }
        loadTvSourcePreview {
            TvSourceImportPreview(
                name = java.net.URI(url).host ?: "在线订阅",
                subscriptionUrl = url,
                channels = liveRepository.getSubscription(url),
            )
        }
    }

    fun previewLocalTvSource(read: suspend () -> Pair<String, List<LiveChannel>>) {
        if (_state.value.tvSourceEditor?.inputMode != TvSourceInputMode.LocalFile) return
        closeTvSourceQr()
        loadTvSourcePreview {
            val (name, channels) = read()
            TvSourceImportPreview(name, subscriptionUrl = null, channels)
        }
    }

    private fun loadTvSourcePreview(read: suspend () -> TvSourceImportPreview) {
        tvSourcePreviewJob?.cancel()
        updateTvSourceEditor { it.copy(loading = true, error = null, preview = null, pathPermissionRequired = false) }
        tvSourcePreviewJob = viewModelScope.launch {
            try {
                val preview = read()
                currentCoroutineContext().ensureActive()
                updateTvSourceEditor { it.copy(loading = false, preview = preview) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportTvSourceError(
                    if (error is SecurityException) "无法读取文件，请通过系统文件选择器重新选择。"
                    else error.userMessage(),
                    pathPermissionRequired = error is LocalTvPathPermissionRequired,
                )
            }
        }
    }

    fun reportTvSourceError(message: String, pathPermissionRequired: Boolean = false) {
        updateTvSourceEditor { it.copy(loading = false, error = message, pathPermissionRequired = pathPermissionRequired) }
    }

    fun toggleTvSourceGroup(group: String) {
        updateTvSourceEditor { editor ->
            val preview = editor.preview ?: return@updateTvSourceEditor editor
            val selected = preview.selectedGroups
            val groups = if (group in selected) selected - group else selected + group
            editor.copy(preview = preview.copy(selectedGroups = groups))
        }
    }

    fun saveTvSource() {
        val preview = _state.value.tvSourceEditor?.preview ?: return
        val selectedChannels = preview.channels.filter { it.groupName in preview.selectedGroups }
        if (selectedChannels.isEmpty()) return
        val current = _state.value.appSettings.tvSources
        val existing = preview.subscriptionUrl?.let { url -> current.customSources.firstOrNull { it.subscriptionUrl == url } }
        val source = CustomTvSource(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = existing?.name ?: preview.name,
            subscriptionUrl = preview.subscriptionUrl,
            selectedGroups = preview.selectedGroups,
            channelCount = selectedChannels.size,
            localChannels = if (preview.subscriptionUrl == null) selectedChannels else emptyList(),
        )
        val sources = if (existing == null) current.customSources + source
        else current.customSources.map { if (it.id == existing.id) source else it }
        updateTvSourceSettings(current.copy(customSources = sources))
        updateTvSourceEditor { TvSourceEditorState() }
    }

    fun removeTvSource(sourceId: String) {
        val current = _state.value.appSettings.tvSources
        if (current.customSources.none { it.id == sourceId }) return
        updateTvSourceSettings(current.copy(customSources = current.customSources.filterNot { it.id == sourceId }))
        viewModelScope.launch { liveRepository.forgetCustomSubscription(sourceId) }
    }

    private fun updateTvSourceSettings(sources: TvSourceSettings) {
        val current = _state.value
        if (current.appSettings.tvSources == sources) return
        liveJob?.cancel()
        val settings = current.appSettings.copy(tvSources = sources)
        _state.update {
            it.copy(
                appSettings = settings,
                liveCatalog = LiveChannelCatalog(),
                liveSourceId = null,
                liveChannelIndex = 0,
                livePlaybackOverride = null,
                liveLineIndex = 0,
                liveLoading = false,
                liveError = null,
            )
        }
        saveSettings(settings)
        if (current.appSettings.tvSources.customSources != sources.customSources) scheduleTvSubscriptionRefresh()
        if (_state.value.screen == TvScreen.Live) loadLiveChannels()
    }

    fun openTvSourceQr() {
        val current = _state.value
        val editor = current.tvSourceEditor ?: return
        val mode = editor.inputMode ?: return
        if (current.screen != TvScreen.Settings || editor.loading) return
        closeTvSourceQr()
        updateTvSourceEditor { it.copy(qrVisible = true) }
        lateinit var form: PhoneFormServer
        form = tvSourcePhoneForm(
            scope = viewModelScope,
            onSubmit = { value ->
                withContext(Dispatchers.Main.immediate) {
                    val state = _state.value
                    if (activeTvSourceForm !== form || !form.isSessionActive || state.screen != TvScreen.Settings ||
                        state.tvSourceEditor?.inputMode != mode
                    ) {
                        PhoneFormSubmission.Inactive("电视已离开扫码页面，请重新扫码。")
                    } else {
                        activeTvSourceForm = null
                        closeTvSourceQr()
                        when (mode) {
                            TvSourceInputMode.LocalFile -> {
                                updateTvLocalFilePath(value)
                                previewTvLocalFilePath()
                            }
                            TvSourceInputMode.Subscription -> {
                                updateTvSubscriptionAddress(value)
                                previewTvSubscription()
                            }
                        }
                        PhoneFormSubmission.Accepted
                    }
                }
            },
            localFile = mode == TvSourceInputMode.LocalFile,
            onExpired = {
                withContext(Dispatchers.Main.immediate) {
                    if (activeTvSourceForm === form) {
                        activeTvSourceForm = null
                        updateTvSourceEditor { it.copy(qrUrl = null, qrError = "二维码已过期，请重新生成。") }
                    }
                }
            },
        )
        activeTvSourceForm = form
        viewModelScope.launch {
            try {
                val url = withContext(Dispatchers.IO) { form.start() }
                if (activeTvSourceForm === form) updateTvSourceEditor { it.copy(qrUrl = url) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (activeTvSourceForm === form) {
                    updateTvSourceEditor { it.copy(qrError = "无法生成二维码。请确认设备已联网，手机已连接同一网络的 WIFI。") }
                }
            }
        }
    }

    fun closeTvSourceQr() {
        activeTvSourceForm?.stop()
        activeTvSourceForm = null
        updateTvSourceEditor { it.copy(qrVisible = false, qrUrl = null, qrError = null) }
    }

    fun backTvSourceEditor() {
        val current = _state.value
        val editor = current.tvSourceEditor ?: return
        if (editor.qrVisible) {
            closeTvSourceQr()
            return
        }
        tvSourcePreviewJob?.cancel()
        when {
            editor.preview != null || editor.loading ->
                updateTvSourceEditor { it.copy(preview = null, loading = false, error = null, pathPermissionRequired = false) }
            editor.inputMode != null -> updateTvSourceEditor {
                it.copy(inputMode = null, error = null, pickerRequested = false, pathPermissionRequired = false)
            }
            else -> {
                dismissTvSourceEditor()
                if (current.settingsReturnScreen == TvScreen.Live) {
                    _state.update { it.copy(settingsReturnScreen = TvScreen.Home) }
                    openLive()
                }
            }
        }
    }

    fun dismissTvSourceEditor() {
        tvSourcePreviewJob?.cancel()
        closeTvSourceQr()
        _state.update { it.copy(tvSourceEditor = null) }
    }

    private fun updateTvSourceEditor(transform: (TvSourceEditorState) -> TvSourceEditorState) {
        _state.update { state -> state.copy(tvSourceEditor = state.tvSourceEditor?.let(transform)) }
    }

    fun refreshPlatformLive() {
        val current = _state.value
        when (current.platformLiveDestination) {
            PlatformLiveDestination.Sites -> loadPlatformLiveSites()
            PlatformLiveDestination.Favorites -> loadPlatformLiveFavorites()
            PlatformLiveDestination.ParentCategories, PlatformLiveDestination.Categories -> {
                current.platformLiveSelectedSite?.let(::loadPlatformLiveCategories)
            }
            PlatformLiveDestination.Rooms -> _state.value.platformLiveSelectedCategory?.let {
                loadPlatformLiveRooms(it, reset = true)
            }
            PlatformLiveDestination.Player -> resolvePlatformLiveRoom(forceRefresh = true)
        }
    }

    fun checkForAppUpdate(showError: Boolean = false) {
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            _state.update { it.copy(updateChecking = true, updateError = null) }
            runCatching { appUpdateRepository.checkForUpdate(BuildConfig.VERSION_CODE.toLong()) }
                .onSuccess { update ->
                    _state.update {
                        if (update == null) {
                            it.copy(updateChecking = false)
                        } else if (it.updateDownloading || it.updateDownloadedApkPath != null) {
                            it.copy(updateChecking = false)
                        } else {
                            it.copy(
                                availableUpdate = update,
                                updateDialogVisible = true,
                                updateChecking = false,
                                updateDownloading = false,
                                updateDownloadProgress = null,
                                updateDownloadedApkPath = null,
                                updateError = null,
                            )
                        }
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            updateChecking = false,
                            updateDialogVisible = showError && it.availableUpdate != null,
                            updateError = if (showError) error.userMessage() else null,
                        )
                    }
                }
        }
    }

    fun dismissUpdateDialog() {
        if (_state.value.availableUpdate?.force == true) return
        _state.update { it.copy(updateDialogVisible = false, updateError = null) }
    }

    fun startUpdateDownload() {
        val update = _state.value.availableUpdate ?: return
        if (_state.value.updateDownloading) return
        updateDownloadJob?.cancel()
        _state.update {
            it.copy(updateDialogVisible = false, updateDownloading = true,
                updateDownloadProgress = 0, updateDownloadedApkPath = null,
                updateAutoInstallPath = null, updateAwaitingInstallPermission = false, updateError = null,
                updateExporting = false, updateExportMessage = null)
        }
        updateDownloadJob = viewModelScope.launch {
            try {
                updateInstallStateJob?.join()
                val apkFile = appUpdateRepository.downloadUpdate(update) { progress ->
                    _state.update { it.copy(updateDownloadProgress = progress.takeIf { value -> value >= 0 }) }
                }
                val autoInstall = appUpdateRepository.shouldAutoInstall(apkFile.absolutePath)
                val awaitingPermission = appUpdateRepository.isAwaitingInstallPermission(apkFile.absolutePath)
                _state.update {
                    it.copy(updateDownloading = false, updateDownloadProgress = 100,
                        updateDownloadedApkPath = apkFile.absolutePath,
                        updateAwaitingInstallPermission = awaitingPermission,
                        updateAutoInstallPath = apkFile.absolutePath.takeIf { autoInstall }, updateError = null)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                _state.update {
                    it.copy(updateDownloading = false, updateDownloadProgress = null,
                        updateDownloadedApkPath = null, updateAutoInstallPath = null,
                        updateAwaitingInstallPermission = false, updateError = error.userMessage())
                }
            }
        }
    }

    private fun restorePendingUpdateDownload() {
        viewModelScope.launch {
            val pending = runCatching { appUpdateRepository.pendingDownload() }.getOrNull() ?: return@launch
            if (_state.value.updateDownloading) return@launch
            _state.update { it.copy(availableUpdate = pending, updateDialogVisible = false) }
            startUpdateDownload()
        }
    }

    fun markUpdateInstallPrompted(apkPath: String) {
        _state.update { it.copy(updateAutoInstallPath = null, updateDialogVisible = false,
            updateAwaitingInstallPermission = false, updateError = null) }
        persistUpdateInstallState { appUpdateRepository.markInstallPrompted(apkPath) }
    }

    fun beginUpdateInstallAttempt(apkPath: String): Boolean {
        if (_state.value.updateDownloadedApkPath != apkPath || _state.value.updateExporting) return false
        // Consume only the UI event, not the persistent successful-launch marker.
        _state.update { it.copy(updateAutoInstallPath = null, updateDialogVisible = false,
            updateAwaitingInstallPermission = false, updateError = null) }
        return true
    }

    fun awaitUpdateInstallPermission(apkPath: String, message: String? = null) {
        if (_state.value.updateDownloadedApkPath != apkPath) return
        _state.update { it.copy(updateAutoInstallPath = null, updateAwaitingInstallPermission = true,
            updateError = message) }
        persistUpdateInstallState { appUpdateRepository.setAwaitingInstallPermission(apkPath, true) }
    }

    fun resumeUpdateInstallAfterPermission(apkPath: String) {
        _state.update {
            if (it.updateDownloadedApkPath == apkPath && it.updateAwaitingInstallPermission)
                it.copy(updateAutoInstallPath = apkPath, updateError = null) else it
        }
    }

    fun reportUpdateInstallFailure(apkPath: String, message: String, fileMissing: Boolean = false) {
        _state.update { it.copy(updateAutoInstallPath = null, updateAwaitingInstallPermission = false,
            updateDownloadedApkPath = if (fileMissing) null else it.updateDownloadedApkPath, updateError = message) }
        persistUpdateInstallState {
            if (fileMissing) appUpdateRepository.forgetDownload(apkPath)
            else appUpdateRepository.setAwaitingInstallPermission(apkPath, false)
        }
    }

    fun beginUpdateApkExport(apkPath: String): Boolean {
        if (_state.value.updateDownloadedApkPath != apkPath || _state.value.updateExporting) return false
        _state.update { it.copy(updateAutoInstallPath = null, updateAwaitingInstallPermission = false,
            updateExporting = true, updateExportMessage = null, updateError = null) }
        persistUpdateInstallState { appUpdateRepository.chooseManualInstall(apkPath) }
        return true
    }

    fun cancelUpdateApkExport(message: String = "已取消保存，安装包仍保留") {
        _state.update { it.copy(updateExporting = false, updateExportMessage = message) }
    }

    fun saveUpdateApk(apkPath: String, destination: android.net.Uri?) {
        _state.update { it.copy(updateExporting = true, updateExportMessage = null) }
        viewModelScope.launch {
            try {
                updateInstallStateJob?.join()
                val location = appUpdateRepository.exportUpdateApk(apkPath, destination)
                _state.update { it.copy(updateExporting = false,
                    updateExportMessage = "已保存：$location。请通过文件管理器打开安装") }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.w("TVBoxUpdate", "Unable to export update APK", error)
                _state.update { it.copy(updateExporting = false, updateExportMessage = "保存失败：${error.userMessage()}") }
            }
        }
    }

    private fun persistUpdateInstallState(write: suspend () -> Unit) {
        val previous = updateInstallStateJob
        updateInstallStateJob = viewModelScope.launch {
            previous?.join()
            try { write() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { android.util.Log.w("TVBoxUpdate", "Unable to persist install state", error) }
        }
    }

    fun openHistory() {
        loadHistory()
        _state.update { it.copy(screen = TvScreen.History) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            runCatching { historyRepository.clearHistory() }
                .onSuccess { history ->
                    _state.update { it.copy(historyItems = history) }
                }
        }
    }

    fun deleteHistoryItem(item: WatchHistoryItem) {
        viewModelScope.launch {
            historyWriteMutex.withLock {
                runCatching { historyRepository.deleteItem(item) }
                    .onSuccess { history ->
                        _state.update { it.copy(historyItems = history) }
                    }
            }
        }
    }

    fun updateStartupUpdateCheck(enabled: Boolean) {
        val settings = _state.value.appSettings.copy(checkUpdatesOnStartup = enabled)
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    fun updatePlaybackAgentAutoSwitch(enabled: Boolean) {
        val settings = _state.value.appSettings.copy(playbackAgentAutoSwitchEnabled = enabled)
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    fun updateDanmakuSettings(
        enabled: Boolean? = null,
        fontSizeSp: Int? = null,
        alphaPercent: Int? = null,
        areaPercent: Int? = null,
    ) {
        val current = _state.value.appSettings
        val settings = current.copy(
            platformLiveDanmakuEnabled = enabled ?: current.platformLiveDanmakuEnabled,
            danmakuFontSizeSp = (fontSizeSp ?: current.danmakuFontSizeSp).coerceIn(14, 40),
            danmakuAlphaPercent = (alphaPercent ?: current.danmakuAlphaPercent).coerceIn(20, 100),
            danmakuAreaPercent = (areaPercent ?: current.danmakuAreaPercent).coerceIn(20, 100),
        )
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    fun updatePlaybackBufferSettings(bufferSettings: PlaybackBufferSettings) {
        val settings = _state.value.appSettings.copy(playbackBufferSettings = bufferSettings.normalized())
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    fun updateExperimentalAdSkip(enabled: Boolean) {
        val settings = _state.value.appSettings.copy(experimentalAdSkipEnabled = enabled)
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    fun updateMp2Audio(enabled: Boolean) {
        val current = _state.value
        if (!current.appSettingsLoaded || current.appSettings.mp2AudioEnabled == enabled) return
        val settings = current.appSettings.copy(mp2AudioEnabled = enabled)
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    fun updateShowPlaybackClock(show: Boolean) {
        val current = _state.value
        if (!current.appSettingsLoaded || current.appSettings.showPlaybackClock == show) return
        val settings = current.appSettings.copy(showPlaybackClock = show)
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    fun updateShowPlaybackProgressLine(show: Boolean) {
        val current = _state.value
        if (!current.appSettingsLoaded || current.appSettings.showPlaybackProgressLine == show) return
        val settings = current.appSettings.copy(showPlaybackProgressLine = show)
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    fun updateVideoDecoderMode(mode: VideoDecoderMode) {
        val current = _state.value
        if (!current.appSettingsLoaded || current.appSettings.videoDecoderMode == mode) return
        val settings = current.appSettings.copy(videoDecoderMode = mode)
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    fun updateVideoScaleMode(mode: com.tvbox.app.domain.VideoScaleMode) {
        val settings = _state.value.appSettings.copy(videoScaleMode = mode)
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    fun updateAiProvider(providerId: String) {
        val provider = AiProviders.find(providerId)
        val current = _state.value.appSettings
        if (current.aiProviderId == provider.id) return
        closeAiConfigDialog()
        val settings = current.copy(aiProviderId = provider.id)
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings, aiError = null) }
    }

    fun openAiConfigDialog() {
        closeAiConfigDialog(stopOnly = true)
        val current = _state.value.appSettings
        val provider = AiProviders.find(current.aiProviderId)
        lateinit var server: PhoneFormServer
        suspend fun acceptConfig(update: (AppSettings) -> AppSettings): PhoneFormSubmission =
            withContext(Dispatchers.Main.immediate) {
                val state = _state.value
                if (activeAiConfigServer !== server || !server.isSessionActive ||
                    state.screen != TvScreen.Settings || AiProviders.find(state.appSettings.aiProviderId) != provider
                ) {
                    PhoneFormSubmission.Inactive("电视已离开此配置会话，请重新扫码。")
                } else {
                    val settings = update(state.appSettings)
                    saveSettings(settings)
                    _state.update {
                        it.copy(
                            appSettings = settings,
                            aiError = null,
                            aiConfigServerUrl = null,
                            aiConfigServerError = null,
                            aiConfigSavedMessage = "大模型配置已保存。",
                        )
                    }
                    PhoneFormSubmission.Accepted
                }
            }
        val onExpired: suspend () -> Unit = {
            withContext(Dispatchers.Main.immediate) {
                if (activeAiConfigServer === server && _state.value.aiConfigSavedMessage == null) {
                    _state.update {
                        it.copy(aiConfigServerUrl = null, aiConfigServerError = "二维码已过期，请重新生成。")
                    }
                }
            }
        }
        server = if (provider.isCustom) {
            customAiConfigServer(
                scope = viewModelScope,
                saved = current.customAiConfig,
                onSubmit = { config -> acceptConfig { it.copy(customAiConfig = config) } },
                onExpired = onExpired,
            )
        } else {
            aiConfigServer(
                scope = viewModelScope,
                provider = provider,
                modelName = current.aiModelConfigs[provider.id]?.modelId.orEmpty().ifBlank { provider.defaultModel },
                onSubmit = { model, apiKey ->
                    acceptConfig {
                        it.copy(aiModelConfigs = it.aiModelConfigs + (provider.id to AiModelConfig(model, apiKey)))
                    }
                },
                onExpired = onExpired,
            )
        }
        activeAiConfigServer = server
        _state.update {
            it.copy(
                aiConfigDialogVisible = true,
                aiConfigServerUrl = null,
                aiConfigServerError = null,
                aiConfigSavedMessage = null,
            )
        }
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { server.start() } }.onSuccess { url ->
                if (activeAiConfigServer === server && server.isSessionActive) {
                    _state.update {
                        if (it.aiConfigSavedMessage != null) it
                        else it.copy(aiConfigServerUrl = url, aiConfigServerError = null)
                    }
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                if (activeAiConfigServer === server) {
                    _state.update {
                        it.copy(aiConfigServerUrl = null, aiConfigServerError = "启动配置服务失败：${error.userMessage()}")
                    }
                }
            }
        }
    }

    fun closeAiConfigDialog() {
        closeAiConfigDialog(stopOnly = false)
    }

    internal fun saveAiConfigurationFromDevice(
        providerId: String, apiBaseUrl: String, modelId: String, typedKey: String,
    ): String? {
        val current = _state.value
        val provider = AiProviders.find(current.appSettings.aiProviderId)
        if (current.screen != TvScreen.Settings || !current.useMobileLayout || provider.id != providerId) {
            return "配置已切换，请重新打开。"
        }
        val model = modelId.trim()
        if (!model.isAiModelId()) return "请选择模型，或填写有效的模型 ID。"
        val settings = current.appSettings
        val updated = if (provider.isCustom) {
            val endpoints = AiApiEndpoints.parse(apiBaseUrl) ?: return "请填写有效的 HTTP 或 HTTPS API 地址。"
            val apiKey = resolveCustomAiApiKey(typedKey, settings.customAiConfig, endpoints)
                ?: return "请填写此地址的有效 API Key。"
            settings.copy(customAiConfig = CustomAiConfig(endpoints.baseUrl, model, apiKey))
        } else {
            val apiKey = typedKey.trim().ifEmpty { settings.aiModelConfigs[provider.id]?.apiKey.orEmpty() }
            if (!apiKey.isAiApiKey()) return "请填写有效的 API Key。"
            settings.copy(aiModelConfigs = settings.aiModelConfigs + (provider.id to AiModelConfig(model, apiKey)))
        }
        saveSettings(updated)
        _state.update { it.copy(appSettings = updated, aiError = null) }
        return null
    }

    internal suspend fun loadCustomAiModelsFromDevice(apiBaseUrl: String, typedKey: String): AiModelListResult {
        val current = _state.value
        if (current.screen != TvScreen.Settings || !current.useMobileLayout ||
            !AiProviders.find(current.appSettings.aiProviderId).isCustom
        ) return AiModelListResult(error = "配置已切换，请重新打开。")
        val endpoints = AiApiEndpoints.parse(apiBaseUrl)
            ?: return AiModelListResult(error = "请填写有效的 HTTP 或 HTTPS API 地址。")
        val apiKey = resolveCustomAiApiKey(typedKey, current.appSettings.customAiConfig, endpoints)
            ?: return AiModelListResult(error = "请填写此地址的有效 API Key。")
        return fetchAiModels(endpoints, apiKey)
    }

    internal fun addVideoApiFromDevice(lineName: String, apiUrl: String): String? {
        val current = _state.value
        if (current.screen != TvScreen.Settings || !current.useMobileLayout) return "配置已关闭，请重新打开。"
        return applyCustomVideoApi(lineName, apiUrl)
    }

    fun openVideoApiConfigDialog() {
        closeVideoApiConfigDialog(stopOnly = true)
        lateinit var server: PhoneFormServer
        server = videoApiConfigServer(
            scope = viewModelScope,
            onSubmit = { submittedName, submittedUrl ->
                withContext(Dispatchers.Main.immediate) {
                    if (activeVideoConfigServer !== server || !server.isSessionActive ||
                        _state.value.screen != TvScreen.Settings
                    ) {
                        PhoneFormSubmission.Inactive("电视已离开此配置会话，请重新扫码。")
                    } else {
                        val error = applyCustomVideoApi(submittedName, submittedUrl)
                        if (error != null) PhoneFormSubmission.Invalid(error) else {
                            _state.update {
                                it.copy(
                                    videoApiConfigServerUrl = null,
                                    videoApiConfigServerError = null,
                                    videoApiConfigSavedMessage = "已添加视频接口：${submittedName.trim()}",
                                )
                            }
                            PhoneFormSubmission.Accepted
                        }
                    }
                }
            },
            onExpired = {
                withContext(Dispatchers.Main.immediate) {
                    if (activeVideoConfigServer === server && _state.value.videoApiConfigSavedMessage == null) {
                        _state.update {
                            it.copy(videoApiConfigServerUrl = null, videoApiConfigServerError = "二维码已过期，请重新生成。")
                        }
                    }
                }
            },
        )
        activeVideoConfigServer = server
        _state.update {
            it.copy(
                videoApiConfigDialogVisible = true,
                videoApiConfigServerUrl = null,
                videoApiConfigServerError = null,
                videoApiConfigSavedMessage = null,
            )
        }
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { server.start() } }
                .onSuccess { url ->
                    if (activeVideoConfigServer === server && server.isSessionActive) {
                        _state.update {
                            if (it.videoApiConfigSavedMessage != null) it
                            else it.copy(videoApiConfigServerUrl = url, videoApiConfigServerError = null)
                        }
                    }
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    if (activeVideoConfigServer === server) {
                        _state.update {
                            it.copy(videoApiConfigServerUrl = null, videoApiConfigServerError = "启动配置服务失败：${error.userMessage()}")
                        }
                    }
                }
        }
    }

    fun closeVideoApiConfigDialog() {
        closeVideoApiConfigDialog(stopOnly = false)
    }

    private fun closeAiConfigDialog(stopOnly: Boolean) {
        activeAiConfigServer?.stop()
        activeAiConfigServer = null
        if (!stopOnly) {
            _state.update {
                it.copy(
                    aiConfigDialogVisible = false,
                    aiConfigServerUrl = null,
                    aiConfigServerError = null,
                    aiConfigSavedMessage = null,
                )
            }
        }
    }

    private fun closeVideoApiConfigDialog(stopOnly: Boolean) {
        activeVideoConfigServer?.stop()
        activeVideoConfigServer = null
        if (!stopOnly) {
            _state.update {
                it.copy(
                    videoApiConfigDialogVisible = false,
                    videoApiConfigServerUrl = null,
                    videoApiConfigServerError = null,
                    videoApiConfigSavedMessage = null,
                )
            }
        }
    }

    private fun applyCustomVideoApi(lineName: String, apiUrl: String): String? {
        val normalizedName = lineName.trim()
        val normalizedUrl = normalizeMacCmsApiUrl(apiUrl)
            ?: return "请输入 http:// 或 https:// 开头的 MacCms 接口地址。"
        if (normalizedName.isBlank()) {
            return "接口名称需要填写。"
        }

        val customLine = CustomVideoApiLine(
            id = customVideoApiLineId(normalizedUrl),
            name = normalizedName,
            baseUrl = normalizedUrl,
        )
        val currentSettings = _state.value.appSettings
        val customLines = (currentSettings.customVideoApiLines
            .filterNot { it.id == customLine.id || it.baseUrl.equals(customLine.baseUrl, ignoreCase = true) } +
            customLine)
        applyVideoSourceSettings(currentSettings.copy(customVideoApiLines = customLines), keepCurrentHome = true)
        return null
    }

    internal fun setCustomVideoSourceAsHome(sourceId: String) {
        val current = _state.value
        if (current.screen == TvScreen.Settings && current.appSettingsLoaded &&
            current.appSettings.customVideoApiLines.any { it.id == sourceId }
        ) updateHomeApiLine(sourceId)
    }

    fun setDefaultVideoSources(enabled: Boolean) {
        val current = _state.value
        if (!current.appSettingsLoaded || current.appSettings.useDefaultVideoSources == enabled) return
        if (!enabled) {
            videoSourceSyncJob?.cancel()
            videoSourceSyncJob = null
        }
        applyVideoSourceSettings(current.appSettings.copy(useDefaultVideoSources = enabled))
        if (enabled) syncVideoSources()
    }

    fun removeCustomVideoSource(sourceId: String) {
        val current = _state.value
        if (!current.appSettingsLoaded) return
        val settings = current.appSettings
        val remaining = settings.customVideoApiLines.filterNot { it.id == sourceId }
        if (remaining.size == settings.customVideoApiLines.size) return
        applyVideoSourceSettings(settings.copy(customVideoApiLines = remaining))
    }

    private fun applyVideoSourceSettings(requested: AppSettings, keepCurrentHome: Boolean = false) {
        repository.updateCustomApiLines(requested.customVideoApiLines.toApiLines())
        repository.setDefaultApiLinesEnabled(requested.useDefaultVideoSources)
        val lines = repository.apiLines
        val current = _state.value
        // Adding an unrelated source doesn't invalidate the active feed or change a saved preference,
        // including when the active feed is temporarily using a fallback.
        if (keepCurrentHome && lines.any { it.id == current.selectedApiLineId }) {
            saveSettings(requested)
            _state.update { it.copy(apiLines = lines, appSettings = requested) }
            return
        }
        searchJob?.cancel()
        doubanHotResolveJob?.cancel()
        homeSourceProbeJob?.cancel()
        val homeId = lines.firstOrNull { it.id == requested.homeApiLineId }?.id
            ?: lines.firstOrNull()?.id.orEmpty()
        val settings = requested.copy(homeApiLineId = homeId)
        saveSettings(settings)
        _state.update {
            it.copy(
                apiLines = lines,
                selectedApiLineId = homeId,
                appSettings = settings,
                homeFeedMode = if (!settings.useDefaultVideoSources || !settings.showDoubanHot) {
                    HomeFeedMode.Catalog
                } else if (!it.appSettings.useDefaultVideoSources) {
                    HomeFeedMode.DoubanHot
                } else it.homeFeedMode,
                homeSourcePicker = null,
                selectedParentCategoryId = null,
                selectedCategoryId = null,
                homeCatalogFilters = HomeCatalogFilters(),
                homeCatalogFacets = HomeCatalogFacets(),
                categories = emptyList(),
                movies = emptyList(),
                doubanHotMovies = emptyList(),
                doubanHotFallbackActive = false,
                resolvingDoubanHotId = null,
                homeNotice = null,
                page = 1,
                pageCount = 1,
                total = 0,
                searchLoading = false,
                searchResults = emptyList(),
                searchError = null,
                searchCompletedSources = 0,
                searchTotalSources = 0,
                searchFailedSources = 0,
            )
        }
        refreshHome()
    }

    fun updateSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    internal fun editSearchQuery(query: String) {
        val state = _state.value
        if (state.screen != TvScreen.Search || state.searchQuery == query) return
        clearSearchTitleSuggestions()
        updateSearchQuery(query)
        val keyword = query.trim()
        if (keyword.isEmpty() || state.phoneSearchDialogVisible) return
        titleSuggestionJob = viewModelScope.launch {
            delay(300)
            val titles = try {
                titleSuggestionRepository.suggest(keyword)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
            currentCoroutineContext().ensureActive()
            _state.update {
                if (it.screen == TvScreen.Search && it.searchQuery == query && !it.phoneSearchDialogVisible) {
                    it.copy(searchTitleSuggestions = titles)
                } else it
            }
        }
    }

    internal fun selectSearchTitleSuggestion(title: String): Boolean {
        val current = _state.value
        if (current.screen != TvScreen.Search || title !in current.searchTitleSuggestions) return false
        updateSearchQuery(title)
        submitSearch()
        return true
    }

    internal fun clearSearchTitleSuggestions() {
        titleSuggestionJob?.cancel()
        titleSuggestionJob = null
        _state.update {
            if (it.searchTitleSuggestions.isEmpty()) it else it.copy(searchTitleSuggestions = emptyList())
        }
    }

    fun openPhoneSearchDialog() {
        val current = _state.value
        val mode = current.phoneSearchMode ?: return
        if (mode == PhoneSearchMode.AiRecommend && !current.aiInputEnabled) return
        if (mode == PhoneSearchMode.Search) clearSearchTitleSuggestions()
        closePhoneSearchDialog()
        val generation = phoneSearchGeneration
        val callbackDispatcher = viewModelScope.coroutineContext[ContinuationInterceptor] ?: Dispatchers.Main.immediate
        _state.update { it.copy(phoneSearchSessionMode = mode) }
        val server = PhoneSearchServer(viewModelScope,
            onSubmit = { query ->
                withContext(callbackDispatcher) {
                    val state = _state.value
                    if (generation != phoneSearchGeneration || !state.phoneSearchDialogVisible ||
                        state.phoneSearchSessionMode != mode || phoneSearchServer?.isSessionActive != true ||
                        (mode == PhoneSearchMode.AiRecommend && !state.aiInputEnabled)
                    ) {
                        "扫码窗口已关闭或过期，请重新扫码。"
                    } else {
                        when (mode) {
                            PhoneSearchMode.Search -> {
                                updateSearchQuery(query)
                                submitSearch()
                            }
                            PhoneSearchMode.AiRecommend -> submitAiRecommendation(query)
                        }
                        null
                    }
                }
            },
            onDelivered = {
                withContext(callbackDispatcher) {
                    if (generation == phoneSearchGeneration) {
                        if (mode == PhoneSearchMode.Search) {
                            _state.update { it.copy(phoneSearchCompletedNonce = it.phoneSearchCompletedNonce + 1) }
                        }
                        closePhoneSearchDialog()
                    }
                }
            },
            onExpired = {
                withContext(callbackDispatcher) {
                    if (generation == phoneSearchGeneration) _state.update {
                        it.copy(phoneSearchUrl = null, phoneSearchError = "二维码已过期，请重新生成。")
                    }
                }
            },
            hostProvider = phoneSearchHostProvider,
            mode = mode,
        )
        phoneSearchServer = server
        phoneSearchStartJob = viewModelScope.launch {
            try {
                val session = withContext(Dispatchers.IO) { server.start() }
                if (generation != phoneSearchGeneration) server.stop()
                else _state.update { it.copy(phoneSearchUrl = session.url) }
            } catch (cancelled: CancellationException) {
                server.stop()
                throw cancelled
            } catch (error: Exception) {
                server.stop()
                if (generation == phoneSearchGeneration) _state.update { it.copy(phoneSearchError = error.userMessage()) }
            }
        }
    }

    fun closePhoneSearchDialog() {
        phoneSearchGeneration++
        phoneSearchStartJob?.cancel()
        phoneSearchStartJob = null
        phoneSearchServer?.stop()
        phoneSearchServer = null
        _state.update { it.copy(phoneSearchSessionMode = null, phoneSearchUrl = null, phoneSearchError = null) }
    }

    internal fun closePhoneSearchDialogFor(mode: PhoneSearchMode) {
        if (_state.value.phoneSearchSessionMode == mode) closePhoneSearchDialog()
    }

    fun updateAiQuery(query: String) {
        _state.update { it.copy(aiQuery = query, aiVoiceListening = false, aiError = null) }
    }

    fun submitAiRecommendation() {
        submitAiRecommendation(query = _state.value.aiQuery)
    }

    fun submitAiRecommendation(query: String) {
        submitAiRecommendationInternal(query = query, refreshBatch = false)
    }

    fun refreshAiRecommendationBatch() {
        submitAiRecommendationInternal(query = _state.value.aiQuery, refreshBatch = true)
    }

    fun showAiMessage(message: String) {
        _state.update {
            if (it.screen != TvScreen.AiRecommend) return@update it
            it.copy(
                aiLoading = false,
                aiVoiceListening = false,
                aiResolvingKeyword = null,
                aiError = message,
            )
        }
    }

    fun startAiVoiceListening() {
        _state.update {
            if (it.screen != TvScreen.AiRecommend) return@update it
            it.copy(
                aiLoading = false,
                aiVoiceListening = true,
                aiResolvingKeyword = null,
                aiError = null,
            )
        }
    }

    private fun submitAiRecommendationInternal(query: String, refreshBatch: Boolean) {
        val config = _state.value.appSettings.userAiRequestConfigOrNull() ?: return
        val trimmedQuery = query.trim()
        if (trimmedQuery.isBlank()) {
            _state.update { it.copy(aiVoiceListening = false, aiResults = emptyList(), aiError = "请输入找片需求") }
            return
        }
        val excludedNames = if (refreshBatch) {
            _state.value.aiResults.map { it.recommendation.name }
        } else {
            emptyList()
        }
        val requestQuery = buildAiRecommendationRequest(trimmedQuery, excludedNames)
        aiJob?.cancel()
        cancelAiLookup()
        aiJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    aiQuery = trimmedQuery,
                    aiLoading = true,
                    aiVoiceListening = false,
                    aiError = null,
                    aiResults = emptyList(),
                    aiResolvingKeyword = null,
                    aiTitle = if (refreshBatch) "AI 正在换一批" else "AI 正在找片",
                )
            }
            val result = runCatching {
                val recommendations = aiRecommendationRepository.getRecommendations(
                    query = requestQuery,
                    userConfig = config,
                )
                recommendations.title to recommendations.items.map { AiRecommendationUiItem(recommendation = it) }
            }
            currentCoroutineContext().ensureActive()
            result.onSuccess { (title, items) ->
                _state.update {
                    it.copy(
                        aiLoading = false,
                        aiVoiceListening = false,
                        aiTitle = title.ifBlank { "AI 推荐" },
                        aiResults = items,
                        aiError = if (items.isEmpty()) "AI 没有返回可展示的推荐" else null,
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        aiLoading = false,
                        aiVoiceListening = false,
                        aiResults = emptyList(),
                        aiResolvingKeyword = null,
                        aiError = error.userMessage(),
                    )
                }
            }
        }
    }

    fun openAiRecommendation(item: AiRecommendationItem) {
        if (_state.value.screen != TvScreen.AiRecommend) return
        val keyword = item.searchKeyword.ifBlank { item.name }.trim()
        if (keyword.isBlank()) {
            _state.update { it.copy(aiError = "暂无该视频资源") }
            return
        }
        aiLookupJob?.cancel()
        aiLookupJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    aiError = null,
                    aiResolvingKeyword = keyword,
                )
            }
            val result = runCatching { findPlayableMovie(item) }
            currentCoroutineContext().ensureActive()
            if (_state.value.screen != TvScreen.AiRecommend) return@launch
            result
                .onSuccess { movie ->
                    if (movie == null) {
                        _state.update {
                            it.copy(
                                aiResolvingKeyword = null,
                                aiError = "暂无该视频资源",
                            )
                        }
                    } else {
                        _state.update { it.copy(aiResolvingKeyword = null, aiError = null) }
                        openDetail(movie.id, movie.apiLineId)
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            aiResolvingKeyword = null,
                            aiError = error.userMessage(),
                        )
                    }
                }
        }
    }

    private fun cancelAiLookup() {
        aiLookupJob?.cancel()
        aiLookupJob = null
        _state.update { if (it.aiResolvingKeyword != null) it.copy(aiResolvingKeyword = null) else it }
    }

    fun openDoubanHotDetail(item: DoubanHotItem) {
        val current = _state.value
        if (!current.canShowDoubanHot || current.resolvingDoubanHotId == item.doubanId) return

        val apiLineId = current.selectedApiLineId
        doubanHotResolveJob?.cancel()
        doubanHotResolveJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    homeNotice = null,
                    resolvingDoubanHotId = item.doubanId,
                )
            }
            val result = runCatching { findPlayableDoubanMovie(item.title, apiLineId) }
            currentCoroutineContext().ensureActive()
            result
                .onSuccess { movie ->
                    _state.update { it.copy(resolvingDoubanHotId = null) }
                    if (movie == null) {
                        _state.update { it.copy(homeNotice = "暂无该视频资源") }
                    } else {
                        openDetail(movie.id, apiLineId)
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            resolvingDoubanHotId = null,
                            homeNotice = error.userMessage(),
                        )
                    }
                }
        }
    }

    fun submitSearch() = search(retryUnavailableSources = false)

    fun retrySearch() = search(retryUnavailableSources = true)

    private fun search(retryUnavailableSources: Boolean) {
        clearSearchTitleSuggestions()
        val query = _state.value.searchQuery.trim()
        if (query.isBlank()) {
            _state.update { it.copy(searchResults = emptyList(), searchError = "请输入搜索关键词") }
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    searchLoading = true,
                    searchError = null,
                    searchResults = emptyList(),
                    searchCompletedSources = 0,
                    searchTotalSources = 0,
                    searchFailedSources = 0,
                )
            }
            val current = _state.first { it.appSettingsLoaded }
            if (current.apiLines.isEmpty()) {
                _state.update { it.copy(searchLoading = false, searchError = NO_VIDEO_SOURCES) }
                return@launch
            }
            try {
                repository.searchProgressively(
                    apiLineId = current.preferredHomeApiLine?.id ?: current.selectedApiLineId,
                    page = 1,
                    keyword = query,
                    retryUnavailableSources = retryUnavailableSources,
                ).collect { update ->
                    val finished = update.completedSources == update.totalSources
                    val failedSources = update.completedSources - update.successfulSources
                    _state.update {
                        it.copy(
                            searchLoading = !finished,
                            searchResults = update.movies,
                            searchCompletedSources = update.completedSources,
                            searchTotalSources = update.totalSources,
                            searchFailedSources = failedSources,
                            searchError = when {
                                !finished || update.movies.isNotEmpty() -> null
                                update.successfulSources == 0 -> "暂时无法连接视频源，请重试"
                                failedSources > 0 -> "可用视频源未找到相关影片，部分视频源请求失败"
                                else -> "没有找到相关影片"
                            },
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.update {
                    it.copy(searchLoading = false, searchError = error.userMessage())
                }
            }
        }
    }

    fun openDetail(movieId: Int, apiLineId: String = _state.value.selectedApiLineId) {
        historyResumeJob?.cancel()
        detailJob?.cancel()
        retryDetailRequest = { openDetail(movieId, apiLineId) }
        val current = _state.value
        val returnScreen = when (current.screen) {
            TvScreen.ImmersiveCatalog -> TvScreen.ImmersiveCatalog
            TvScreen.AiRecommend -> TvScreen.AiRecommend
            TvScreen.Search -> TvScreen.Search
            TvScreen.History -> TvScreen.History
            TvScreen.Detail -> current.detailReturnScreen
            else -> TvScreen.Home
        }
        _state.update {
            it.copy(
                screen = TvScreen.Detail,
                detailReturnScreen = returnScreen,
                detailMovie = null,
                historyResume = null,
                detailLoading = true,
                detailError = null,
                detailCompletedSources = 0,
                detailTotalSources = 0,
                selectedSourceIndex = 0,
                selectedEpisodeIndex = 0,
                playerSourceIndex = 0,
                playerEpisodeIndex = 0,
                playerStartPositionMs = 0L,
            )
        }
        detailJob = viewModelScope.launch {
            var receivedPrimary = false
            var showingCachedPreview = false
            try {
                repository.getDetailProgressively(apiLineId = apiLineId, id = movieId).collect { update ->
                    currentCoroutineContext().ensureActive()
                    if (receivedPrimary && !showingCachedPreview) {
                        _state.update { it.appendDetailSources(update) }
                    } else {
                        _state.update { state ->
                            val sourceIndex = resolveBestPlaybackSourceIndex(
                                state, update.movie, update.movie.preferredSourceIndex(), episodeIndex = 0,
                            )
                            state.copy(
                                detailMovie = update.movie,
                                detailLoading = false,
                                detailError = null,
                                detailCompletedSources = update.completedSources,
                                detailTotalSources = update.totalSources,
                                selectedSourceIndex = sourceIndex,
                                playerSourceIndex = sourceIndex,
                            )
                        }
                        receivedPrimary = true
                        showingCachedPreview = update.cachedPreview
                    }
                }
                if (!receivedPrimary) {
                    _state.update {
                        it.copy(detailLoading = false, detailError = "影片详情不存在")
                    }
                } else if (showingCachedPreview) {
                    _state.update { it.copy(detailTotalSources = 0) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                currentCoroutineContext().ensureActive()
                _state.update {
                    if (receivedPrimary) it.copy(detailTotalSources = 0)
                    else it.copy(detailLoading = false, detailError = error.userMessage())
                }
            }
        }
    }

    fun selectPlaySource(index: Int) {
        _state.update { state ->
            val maxIndex = (state.detailMovie?.playSources?.lastIndex ?: 0).coerceAtLeast(0)
            state.copy(
                selectedSourceIndex = index.coerceIn(0, maxIndex),
                selectedEpisodeIndex = 0,
            )
        }
    }

    fun openPlayer(sourceIndex: Int, episodeIndex: Int, startPositionMs: Long = 0L) {
        stopHistoryRecovery()
        _state.update { state ->
            val movie = state.detailMovie
            val maxSourceIndex = (movie?.playSources?.lastIndex ?: 0).coerceAtLeast(0)
            val requestedSourceIndex = sourceIndex.coerceIn(0, maxSourceIndex)
            val requestedSource = movie?.playSources?.getOrNull(requestedSourceIndex)
            val requestedEpisodeIndex = episodeIndex.coerceIn(
                0,
                (requestedSource?.episodes?.lastIndex ?: 0).coerceAtLeast(0),
            )
            val selectedSourceIndex = movie?.let {
                resolveBestPlaybackSourceIndex(
                    state = state,
                    movie = it,
                    requestedSourceIndex = requestedSourceIndex,
                    episodeIndex = requestedEpisodeIndex,
                )
            } ?: requestedSourceIndex
            val selectedSource = movie?.playSources?.getOrNull(selectedSourceIndex)
            val selectedEpisodeIndex = requestedEpisodeIndex.coerceIn(
                0,
                (selectedSource?.episodes?.lastIndex ?: 0).coerceAtLeast(0),
            )
            state.copy(
                screen = TvScreen.Player,
                selectedSourceIndex = selectedSourceIndex,
                selectedEpisodeIndex = selectedEpisodeIndex,
                playerSourceIndex = selectedSourceIndex,
                playerEpisodeIndex = selectedEpisodeIndex,
                playerStartPositionMs = startPositionMs.coerceAtLeast(0L),
                playerCanSkipIntro = startPositionMs <= 0L,
                playerPlayWhenReady = true,
            )
        }
    }

    fun clearPlaybackStats() {
        viewModelScope.launch {
            runCatching { playbackHealthRepository.clear() }
                .onSuccess { snapshot ->
                    _state.update { it.copy(playbackHealth = snapshot) }
                }
        }
    }

    /** 主屏「接下来播放」点进来：按线路 + 影片 id 找到历史记录，从上次的线路、集数、进度继续。 */
    fun resumeFromWatchNext(apiLineId: String, movieId: Int) {
        watchNextResumeJob?.cancel()
        watchNextResumeJob = viewModelScope.launch {
            initializationJob.join()
            state.first { it.homeSourcePicker == null }
            val item = try {
                historyRepository.getHistory().continueWatching(Int.MAX_VALUE)
                    .firstOrNull { it.apiLineId == apiLineId && it.movieId == movieId }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (item != null) resumeHistory(item, returnScreen = TvScreen.History) else openHistory()
        }
    }

    fun resumeHistory(item: WatchHistoryItem, returnScreen: TvScreen = TvScreen.Home) {
        historyResumeJob?.cancel()
        detailJob?.cancel()
        retryDetailRequest = { resumeHistory(item, returnScreen) }
        _state.update {
            it.copy(
                screen = TvScreen.Detail,
                detailReturnScreen = returnScreen,
                detailMovie = null,
                historyResume = HistoryResumeState(item),
                detailLoading = true,
                detailError = null,
                detailCompletedSources = 0,
                detailTotalSources = 0,
                selectedSourceIndex = item.sourceIndex,
                selectedEpisodeIndex = item.episodeIndex,
            )
        }
        historyResumeJob = viewModelScope.launch {
            try {
                repository.findResumeSources(item).collect { candidate ->
                    currentCoroutineContext().ensureActive()
                    _state.update { it.applyResumeCandidate(item, candidate) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Finish this lookup just as when all candidate sources have failed.
            }
            currentCoroutineContext().ensureActive()
            _state.update { state ->
                val resume = state.historyResume ?: return@update state
                state.copy(
                    historyResume = resume.copy(searching = false),
                    detailLoading = false,
                    detailError = if (state.detailMovie == null) "暂时无法找到这一集的播放地址，请重试" else null,
                )
            }
        }
    }

    private fun stopHistoryRecovery() {
        val resume = _state.value.historyResume ?: return
        historyResumeJob?.cancel()
        _state.update {
            it.copy(historyResume = resume.copy(searching = false, recoveryEnabled = false, failurePositionMs = null))
        }
    }

    internal fun reportHistoryPlaybackFailure(positionMs: Long, issueType: PlaybackIssueType?): Boolean {
        val current = _state.value
        val resume = current.historyResume ?: return false
        if (!resume.recoveryEnabled || !current.appSettings.playbackAgentAutoSwitchEnabled ||
            current.screen != TvScreen.Player
        ) return false
        val url = current.detailMovie?.playSources?.getOrNull(current.playerSourceIndex)
            ?.episodes?.getOrNull(current.playerEpisodeIndex)?.url ?: return false
        if (issueType != null) recordPlaybackIssue(current, issueType)
        _state.update {
            it.copy(historyResume = resume.copy(
                failedUrls = resume.failedUrls + url,
                failurePositionMs = positionMs.coerceAtLeast(0L),
            ))
        }
        return true
    }

    internal fun recoverHistoryPlayback(): Boolean {
        val current = _state.value
        val resume = current.historyResume ?: return false
        val position = resume.failurePositionMs ?: return false
        if (current.screen != TvScreen.Player || !current.playerPlayWhenReady ||
            !current.appSettings.playbackAgentAutoSwitchEnabled || !resume.recoveryEnabled
        ) return false
        val target = current.historyPlaybackTarget() ?: return false
        _state.update {
            it.copy(
                historyResume = resume.copy(failurePositionMs = null),
                selectedSourceIndex = target.first, playerSourceIndex = target.first,
                selectedEpisodeIndex = target.second, playerEpisodeIndex = target.second,
                playerStartPositionMs = position, playerCanSkipIntro = false,
            )
        }
        return true
    }

    internal fun clearHistoryPlaybackFailure() {
        _state.update { state ->
            val resume = state.historyResume ?: return@update state
            if (resume.failurePositionMs == null && resume.failedUrls.isEmpty()) return@update state
            state.copy(historyResume = resume.copy(failurePositionMs = null, failedUrls = emptySet()))
        }
    }

    internal fun retryHistoryPlayback() {
        val current = _state.value
        val resume = current.historyResume ?: return
        val position = resume.failurePositionMs ?: return
        if (current.screen == TvScreen.Player && !resume.searching) {
            val latest = current.historyItems.firstOrNull {
                it.apiLineId == resume.item.apiLineId && it.movieId == resume.item.movieId
            } ?: resume.item
            resumeHistory(latest.copy(positionMs = position), current.detailReturnScreen)
        }
    }

    fun playNextEpisode() {
        val current = _state.value
        val episodes = current.detailMovie
            ?.playSources
            ?.getOrNull(current.playerSourceIndex)
            ?.episodes
            .orEmpty()
        if (current.playerEpisodeIndex < episodes.lastIndex) {
            stopHistoryRecovery()
            _state.update {
                val nextEpisodeIndex = it.playerEpisodeIndex + 1
                it.copy(
                    selectedSourceIndex = it.playerSourceIndex,
                    selectedEpisodeIndex = nextEpisodeIndex,
                    playerEpisodeIndex = nextEpisodeIndex,
                    playerStartPositionMs = 0L,
                    playerCanSkipIntro = true,
                )
            }
        }
    }

    fun playPreviousEpisode() {
        if (_state.value.playerEpisodeIndex > 0) {
            stopHistoryRecovery()
            _state.update {
                val previousEpisodeIndex = it.playerEpisodeIndex - 1
                it.copy(
                    selectedSourceIndex = it.playerSourceIndex,
                    selectedEpisodeIndex = previousEpisodeIndex,
                    playerEpisodeIndex = previousEpisodeIndex,
                    playerStartPositionMs = 0L,
                    playerCanSkipIntro = true,
                )
            }
        }
    }

    fun switchToNextPlayableSource(
        blockedSourceIndexes: Set<Int>,
        positionMs: Long,
        playWhenReady: Boolean,
        issueType: PlaybackIssueType? = null,
        autoTriggered: Boolean = true,
    ): PlaybackAgentDecision {
        val current = _state.value
        if (issueType != null) {
            recordPlaybackIssue(current, issueType)
        }
        if (autoTriggered && !current.appSettings.playbackAgentAutoSwitchEnabled) {
            return PlaybackAgentDecision(nextSourceIndex = null)
        }
        val movie = current.detailMovie ?: return PlaybackAgentDecision(nextSourceIndex = null)
        val decision = playbackAgent.selectNextSource(
            movie = movie,
            currentSourceIndex = current.playerSourceIndex,
            episodeIndex = current.playerEpisodeIndex,
            blockedSourceIndexes = blockedSourceIndexes,
            healthSnapshot = current.playbackHealth,
        )
        val nextSourceIndex = decision.nextSourceIndex ?: return decision

        if (!switchPlayerSource(nextSourceIndex, positionMs, playWhenReady)) {
            return PlaybackAgentDecision(nextSourceIndex = null)
        }
        return decision
    }

    fun recordPlaybackSuccess() {
        val current = _state.value
        val key = current.playbackHealthKeyOrNull() ?: return
        viewModelScope.launch {
            runCatching { playbackHealthRepository.recordSuccess(key, System.currentTimeMillis()) }
                .onSuccess { snapshot ->
                    _state.update { it.copy(playbackHealth = snapshot) }
                }
        }
    }

    fun updateDeviceMode(mode: DeviceMode) {
        if (_state.value.appSettings.deviceMode == mode) return
        val settings = _state.value.appSettings.copy(deviceMode = mode)
        _state.update { it.copy(appSettings = settings) }
        saveSettings(settings)
    }

    fun updateDefaultIntroSkipSeconds(seconds: Int) {
        val settings = _state.value.appSettings.copy(defaultIntroSkipSeconds = seconds.coerceIn(0, 600))
        _state.update { it.copy(appSettings = settings) }
        saveSettings(settings)
    }

    fun consumeIntroStartRequest(playbackKey: String?) {
        _state.update {
            if (playbackKey != null && it.currentPlaybackKey() == playbackKey) it.copy(playerCanSkipIntro = false) else it
        }
    }

    fun updateMovieIntroSkipSeconds(seconds: Int?) {
        val current = _state.value
        val title = current.detailMovie?.playbackSkipTitle(current.historyResume?.item) ?: return
        val settings = current.appSettings.withIntroSkipOverride(title, seconds)
        _state.update { it.copy(appSettings = settings) }
        saveSettings(settings)
    }

    fun updateDefaultOutroSkipSeconds(seconds: Int) {
        val settings = _state.value.appSettings.copy(defaultOutroSkipSeconds = seconds.coerceIn(0, MAX_OUTRO_SKIP_SECONDS))
        _state.update { it.copy(appSettings = settings) }
        saveSettings(settings)
    }

    fun updateMovieOutroSkipSeconds(seconds: Int?) {
        val current = _state.value
        val title = current.detailMovie?.playbackSkipTitle(current.historyResume?.item) ?: return
        val settings = current.appSettings.withOutroSkipOverride(title, seconds)
        _state.update { it.copy(appSettings = settings) }
        saveSettings(settings)
    }

    internal fun migrateCurrentPlaybackSkipSettings() {
        val current = _state.value
        if (current.screen != TvScreen.Player || !current.appSettingsLoaded) return
        val title = current.detailMovie?.playbackSkipTitle(current.historyResume?.item) ?: return
        val settings = current.appSettings.inheritPlaybackSkipDefaults(title)
        if (settings == current.appSettings) return
        _state.update { it.copy(appSettings = settings) }
        saveSettings(settings)
    }

    fun updateTheme(theme: TvTheme) {
        if (_state.value.appSettings.theme == theme) return
        val settings = _state.value.appSettings.copy(theme = theme)
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    internal suspend fun cachedImmersiveHomePreview(apiLineId: String, typeIds: List<Int>): PagedMovies? =
        repository.getCachedHomePage(apiLineId, previewTypeIds = typeIds)

    internal suspend fun loadImmersiveHomePreview(apiLineId: String, typeIds: List<Int>, forceRefresh: Boolean): PagedMovies =
        repository.getHomePreview(apiLineId, typeIds, forceRefresh)

    internal fun openImmersiveCatalog(shelf: ImmersiveShelf, selectedId: Int?) {
        val current = _state.value
        val source = current.selectedApiLine ?: return
        val categories = current.categories.immersiveCategories(shelf)
        if (categories.allIds.isEmpty() && shelf != ImmersiveShelf.All) return
        _immersiveCatalog.value = ImmersiveCatalogState(
            sessionId = ++immersiveCatalogSession, source = source, shelf = shelf, categories = categories,
            selectedId = selectedId?.takeIf { id -> categories.tabs.any { it.id == id } },
        )
        _state.update { it.copy(screen = TvScreen.ImmersiveCatalog) }
        loadImmersiveCatalog()
    }

    internal fun selectImmersiveCatalogType(id: Int?) {
        val current = _immersiveCatalog.value ?: return
        if (id == current.selectedId || (id != null && current.categories.tabs.none { it.id == id })) return
        _immersiveCatalog.value = current.copy(selectedId = id, movies = emptyList(), nextPage = 1)
        loadImmersiveCatalog(replace = true)
    }

    internal fun selectImmersiveCatalogFilters(filters: HomeCatalogFilters) {
        val current = _immersiveCatalog.value ?: return
        if (current.filters == filters || !current.source.homeFilterSupport().accepts(filters)) return
        _immersiveCatalog.value = current.copy(filters = filters, movies = emptyList(), nextPage = 1)
        loadImmersiveCatalog(replace = true)
    }

    internal fun loadImmersiveCatalog(replace: Boolean = false) {
        val current = _immersiveCatalog.value ?: return
        val page = current.nextPage ?: return
        if (current.loading && !replace) return
        immersiveCatalogJob?.cancel()
        _immersiveCatalog.value = current.copy(loading = true, error = null)
        immersiveCatalogJob = viewModelScope.launch {
            try {
                val result = repository.getMoviesByTypeIds(
                    current.source.id, page, current.selectedId?.let(::listOf) ?: current.categories.allIds,
                    current.filters,
                )
                currentCoroutineContext().ensureActive()
                val movies = (current.movies + result.movies).distinctBy { it.apiLineId to it.id }
                _immersiveCatalog.value = current.copy(
                    movies = movies,
                    facets = if (current.filters.isActive) current.facets else current.facets.observe(
                        result.movies, current.shelf.facetKind, current.source.homeFilterSupport(),
                    ),
                    nextPage = (page + 1).takeIf {
                        result.page == page && page < result.pageCount && movies.size > current.movies.size
                    },
                    loading = false,
                    error = null,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                currentCoroutineContext().ensureActive()
                _immersiveCatalog.value = current.copy(loading = false, error = failure.userMessage())
            }
        }
    }

    internal fun setImmersiveHomeNavigationVisible(show: Boolean) {
        _state.update { it.copy(immersiveHomeNavigationVisible = show) }
    }

    fun updateShowShortcutKeyHints(show: Boolean) {
        val current = _state.value
        if (!current.appSettingsLoaded || current.appSettings.showShortcutKeyHints == show) return
        val settings = current.appSettings.copy(showShortcutKeyHints = show)
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    fun updateFontScale(fontScale: TvFontScale) {
        if (_state.value.appSettings.fontScale == fontScale) return
        val settings = _state.value.appSettings.copy(fontScale = fontScale)
        saveSettings(settings)
        _state.update { it.copy(appSettings = settings) }
    }

    fun playNextLiveChannel() = moveLiveChannel(1)

    fun playPreviousLiveChannel() = moveLiveChannel(-1)

    private fun moveLiveChannel(offset: Int) {
        _state.update { state ->
            val channels = state.liveChannels
            if (channels.isEmpty()) return@update state
            val index = if (state.liveChannelIndex < 0) {
                if (offset > 0) 0 else channels.lastIndex
            } else (state.liveChannelIndex + offset).mod(channels.size)
            state.selectLiveChannel(state.liveSourceId, channels, index)
        }
    }

    private fun TvBoxUiState.selectLiveChannel(sourceId: String?, channels: List<LiveChannel>, index: Int): TvBoxUiState =
        copy(
            liveSourceId = sourceId,
            liveChannelIndex = index,
            livePlaybackOverride = null,
            liveLineIndex = liveLinePreferences.preferredIndex(sourceId, channels[index]) ?: 0,
            liveSelectionId = liveSelectionId + 1,
        )

    fun playNextLiveLine(): Boolean {
        val state = _state.value
        val lines = state.livePlayingChannel?.lines.orEmpty()
        if (lines.size <= 1) return false
        _state.update {
            it.copy(liveLineIndex = (it.liveLineIndex + 1) % lines.size, liveSelectionId = it.liveSelectionId + 1)
        }
        return true
    }

    fun playPreviousLiveLine(): Boolean {
        val state = _state.value
        val lines = state.livePlayingChannel?.lines.orEmpty()
        if (lines.size <= 1) return false
        _state.update {
            val previousIndex = if (it.liveLineIndex <= 0) lines.lastIndex else it.liveLineIndex - 1
            it.copy(liveLineIndex = previousIndex, liveSelectionId = it.liveSelectionId + 1)
        }
        return true
    }

    internal fun updateRecoveredLiveLine(selectionId: Long, index: Int) {
        _state.update { state ->
            if (state.screen != TvScreen.Live || state.liveSelectionId != selectionId || state.liveLoading) state
            else state.copy(liveLineIndex = index)
        }
    }

    internal fun rememberStableLiveLine(selectionId: Long, index: Int) {
        val state = _state.value
        if (state.screen != TvScreen.Live || state.liveLoading || state.liveSelectionId != selectionId ||
            state.liveLineIndex != index
        ) return
        val channel = state.livePlayingChannel ?: return
        liveLinePreferences.recordStableLine(state.liveSourceId, channel, index)
    }

    private fun switchPlatformLiveSite(site: PlatformLiveSite) {
        _state.update {
            it.copy(
                screen = TvScreen.PlatformLive,
                platformLiveDestination = PlatformLiveDestination.ParentCategories,
                platformLiveSelectedSite = site,
                platformLiveParentCategories = emptyList(),
                platformLiveSelectedParentCategory = null,
                platformLiveSelectedCategory = null,
                platformLiveCategories = emptyList(),
                platformLiveRooms = emptyList(),
                platformLiveRoomIndex = 0,
                platformLiveRoomQuery = "",
                platformLiveRoomPage = 1,
                platformLiveRoomPageCount = 1,
                platformLiveLoading = true,
                platformLiveLoadingMore = false,
                platformLiveLoadMoreFailed = false,
                platformLiveError = null,
                platformLiveStream = null,
            )
        }
        loadPlatformLiveCategories(site)
    }

    fun selectPlatformLiveSite(site: PlatformLiveSite) {
        val current = _state.value
        if (current.platformLiveSelectedSite?.id == site.id) {
            when {
                current.platformLiveDestination == PlatformLiveDestination.Favorites -> returnToPlatformLiveBrowse()
                current.platformLiveError == null -> Unit
                else -> refreshPlatformLive()
            }
        } else {
            switchPlatformLiveSite(site)
        }
    }

    fun returnToPlatformLiveBrowse() {
        val current = _state.value
        val previousSite = current.platformLiveSites.firstOrNull { it.id == current.platformLiveSelectedSite?.id }
        val previousCategory = current.platformLiveSelectedCategory?.takeIf {
            previousSite != null && it in current.platformLiveCategories
        }
        val site = previousSite ?: current.platformLiveSites.firstOrNull()
        when {
            previousCategory != null -> selectPlatformLiveCategory(previousCategory)
            site != null -> switchPlatformLiveSite(site)
            else -> openPlatformLive()
        }
    }

    fun openPlatformLiveFavorites() {
        platformLiveJob?.cancel()
        _state.update {
            it.copy(
                screen = TvScreen.PlatformLive,
                platformLiveDestination = PlatformLiveDestination.Favorites,
                platformLiveRooms = it.platformLiveFavorites,
                platformLiveRoomQuery = "",
                platformLiveRoomIndex = 0,
                platformLiveLoading = false,
                platformLiveLoadingMore = false,
                platformLiveError = null,
                platformLiveStream = null,
            )
        }
    }

    fun togglePlatformLiveFavorite(room: PlatformLiveRoom) {
        viewModelScope.launch {
            platformLiveFavoritesMutex.withLock {
                runCatching { platformLiveFavoritesRepository.toggleFavorite(room) }
                    .onSuccess { favorites ->
                        _state.update { current ->
                            if (current.platformLiveDestination == PlatformLiveDestination.Favorites) {
                                current.copy(
                                    platformLiveFavorites = favorites,
                                    platformLiveRooms = favorites,
                                    platformLiveRoomIndex = current.platformLiveRoomIndex.coerceAtMost(favorites.lastIndex.coerceAtLeast(0)),
                                    platformLiveFavoriteError = null,
                                )
                            } else {
                                current.copy(platformLiveFavorites = favorites, platformLiveFavoriteError = null)
                            }
                        }
                    }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        _state.update { it.copy(platformLiveFavoriteError = error.userMessage()) }
                    }
            }
        }
    }

    fun selectPlatformLiveParentCategory(parentCategory: PlatformLiveParentCategory) {
        val current = _state.value
        if (current.platformLiveSelectedParentCategory?.id == parentCategory.id &&
            current.platformLiveDestination == PlatformLiveDestination.Rooms) return
        val firstCategory = current.platformLiveCategories.firstOrNull { it.parentId == parentCategory.id }
        platformLiveJob?.cancel()
        _state.update {
            it.copy(
                screen = TvScreen.PlatformLive,
                platformLiveDestination = PlatformLiveDestination.Categories,
                platformLiveSelectedParentCategory = parentCategory,
                platformLiveSelectedCategory = null,
                platformLiveRooms = emptyList(),
                platformLiveRoomIndex = 0,
                platformLiveRoomQuery = "",
                platformLiveLoading = false,
                platformLiveLoadingMore = false,
                platformLiveLoadMoreFailed = false,
                platformLiveError = if (firstCategory == null) "这个大分类暂时没有可用的二级分类" else null,
                platformLiveStream = null,
            )
        }
        firstCategory?.let(::selectPlatformLiveCategory)
    }

    fun selectPlatformLiveCategory(category: PlatformLiveCategory) {
        _state.update {
            it.copy(
                screen = TvScreen.PlatformLive,
                platformLiveDestination = PlatformLiveDestination.Rooms,
                platformLiveSelectedCategory = category,
                platformLiveRooms = emptyList(),
                platformLiveRoomQuery = "",
                platformLiveRoomIndex = 0,
                platformLiveRoomPage = 1,
                platformLiveRoomPageCount = 1,
                platformLiveLoading = true,
                platformLiveLoadingMore = false,
                platformLiveError = null,
                platformLiveLoadMoreFailed = false,
                platformLiveStream = null,
            )
        }
        loadPlatformLiveRooms(category, reset = true)
    }

    fun loadMorePlatformLiveRooms() {
        val state = _state.value
        val category = state.platformLiveSelectedCategory ?: return
        if (state.screen != TvScreen.PlatformLive || state.platformLiveDestination != PlatformLiveDestination.Rooms ||
            state.platformLiveLoading || state.platformLiveLoadingMore ||
            state.platformLiveRoomPage >= state.platformLiveRoomPageCount
        ) {
            return
        }
        val pages = if (state.platformLiveRoomQuery.isBlank()) 1 else PLATFORM_LIVE_SEARCH_PAGES_PER_BATCH
        loadPlatformLiveRooms(category, reset = false, maxPages = pages)
    }

    fun searchPlatformLiveRooms(query: String) {
        val state = _state.value
        if (state.screen != TvScreen.PlatformLive || state.platformLiveDestination != PlatformLiveDestination.Rooms ||
            state.platformLiveLoading
        ) return
        val normalized = query.trim()
        if (normalized != state.platformLiveRoomQuery) {
            if (state.platformLiveLoadingMore) platformLiveJob?.cancel()
            _state.update {
                it.copy(
                    platformLiveRoomQuery = normalized,
                    platformLiveLoadingMore = false,
                    platformLiveLoadMoreFailed = false,
                )
            }
        }
        if (normalized.isNotBlank()) loadMorePlatformLiveRooms()
    }

    fun openPlatformLiveRoom(room: PlatformLiveRoom) {
        val current = _state.value
        val index = current.platformLiveRooms.indexOfFirst { it.id == room.id }
        if (index < 0) return
        val stopSearch = current.platformLiveRoomQuery.isNotBlank() && current.platformLiveLoadingMore
        if (stopSearch) platformLiveJob?.cancel()
        _state.update {
            it.copy(
                screen = TvScreen.PlatformLive,
                platformLiveDestination = PlatformLiveDestination.Player,
                platformLivePlayerReturnDestination = it.platformLiveDestination,
                platformLiveRoomIndex = index,
                platformLiveLoadingMore = !stopSearch && it.platformLiveLoadingMore,
                platformLiveError = null,
                platformLiveStream = null,
            )
        }
        resolvePlatformLiveRoom()
    }

    fun playNextPlatformLiveRoom() {
        movePlatformLiveRoom(1)
    }

    fun playPreviousPlatformLiveRoom() {
        movePlatformLiveRoom(-1)
    }

    private fun movePlatformLiveRoom(offset: Int) {
        val state = _state.value
        val rooms = state.visiblePlatformLiveRooms
        if (rooms.isEmpty()) return
        val currentRoomId = state.platformLiveRooms.getOrNull(state.platformLiveRoomIndex)?.id
        val index = rooms.indexOfFirst { it.id == currentRoomId }.coerceAtLeast(0)
        val nextRoom = rooms[(index + offset + rooms.size) % rooms.size]
        if (nextRoom.id == currentRoomId && state.platformLiveRoomQuery.isNotBlank()) return
        _state.update {
            it.copy(
                platformLiveRoomIndex = state.platformLiveRooms.indexOfFirst { room -> room.id == nextRoom.id },
                platformLiveError = null,
                platformLiveStream = null,
            )
        }
        resolvePlatformLiveRoom()
    }

    fun selectLiveChannelNumber(number: Int, sourceId: String? = _state.value.liveSourceId): Boolean {
        val channels = _state.value.liveCatalog.channelsFor(sourceId)
        val index = channels.indexOfFirst { it.number == number }
        if (index < 0) return false
        _state.update { it.selectLiveChannel(sourceId, channels, index) }
        return true
    }

    fun retryPlatformLiveChannel() {
        refreshPlatformLive()
    }

    fun reconnectPlatformLiveChannel() {
        resolvePlatformLiveRoom(forceRefresh = true)
    }

    internal fun stopStalledKuaishou(expected: ResolvedPlatformLiveStream) {
        _state.update { state ->
            if (state.screen != TvScreen.PlatformLive || state.platformLiveDestination != PlatformLiveDestination.Player ||
                state.platformLiveStream !== expected || state.platformLiveRooms.getOrNull(state.platformLiveRoomIndex)?.site != "kuaishou"
            ) state else state.copy(
                platformLiveStream = null,
                platformLiveError = "快手直播画面未能持续播放，平台可能需要安全验证。按确认重试",
            )
        }
    }

    fun recoverPlatformLiveChannel() {
        val state = _state.value
        if (state.screen != TvScreen.PlatformLive || state.platformLiveDestination != PlatformLiveDestination.Player ||
            platformLiveRecoveryInProgress || state.platformLiveResolving
        ) return
        val stream = state.platformLiveStream ?: run {
            if (state.platformLiveError == null) reconnectPlatformLiveChannel()
            return
        }

        when (com.tvbox.app.domain.nextDeviceLiveRecovery(
            stream.activeCandidateIndex, stream.candidates.size, deviceLiveRefreshedDuringRecovery,
        )) {
            com.tvbox.app.domain.DeviceLiveRecovery.NextCandidate -> _state.update {
                it.copy(platformLiveError = null, platformLiveStream = stream.withActiveCandidate(stream.activeCandidateIndex + 1))
            }
            com.tvbox.app.domain.DeviceLiveRecovery.RefreshOnce -> {
                deviceLiveRefreshedDuringRecovery = true
                platformLiveRecoveryInProgress = true
                resolvePlatformLiveRoom(forceRefresh = true, isRecovery = true)
            }
            com.tvbox.app.domain.DeviceLiveRecovery.Stop -> _state.update {
                it.copy(platformLiveError = "本机取流：平台返回的线路均播放失败，按确认重试", platformLiveStream = null)
            }
        }
    }

    fun switchPlayerSource(index: Int, positionMs: Long, playWhenReady: Boolean): Boolean {
        val current = _state.value
        val movie = current.detailMovie ?: return false
        val target = com.tvbox.app.domain.resolvePlaybackSourceSwitch(
            movie, current.playerSourceIndex, current.playerEpisodeIndex, index, positionMs, playWhenReady,
        ) ?: return false
        if (index != current.playerSourceIndex) stopHistoryRecovery()
        _state.update {
            it.copy(
                playerSourceIndex = target.sourceIndex,
                selectedSourceIndex = target.sourceIndex,
                playerEpisodeIndex = target.episodeIndex,
                selectedEpisodeIndex = target.episodeIndex,
                playerStartPositionMs = target.positionMs,
                playerPlayWhenReady = target.playWhenReady,
            )
        }
        return true
    }

    fun updatePlaybackSpeed(speed: Float) {
        if (speed <= 0f || _state.value.playerSpeed == speed) return
        _state.update { it.copy(playerSpeed = speed) }
    }

    fun updatePlayerPlayIntent(playWhenReady: Boolean) {
        _state.update { it.copy(playerPlayWhenReady = playWhenReady) }
    }

    fun savePlaybackProgress(positionMs: Long, durationMs: Long, snapshot: TvBoxUiState = _state.value) {
        val current = snapshot
        val movie = current.detailMovie ?: return
        val source = movie.playSources.getOrNull(current.playerSourceIndex) ?: return
        val episode = source.episodes.getOrNull(current.playerEpisodeIndex) ?: return
        if (episode.url.isBlank()) return

        val history = current.historyResume?.item
        val item = WatchHistoryItem(
            movieId = history?.movieId ?: movie.id,
            apiLineId = history?.apiLineId ?: movie.apiLineId,
            apiLineName = history?.apiLineName ?: movie.apiLineName,
            movieName = movie.name,
            posterUrl = movie.posterUrl,
            typeName = movie.typeName,
            remarks = movie.remarks,
            sourceIndex = current.playerSourceIndex,
            sourceName = source.sourceName,
            episodeIndex = current.playerEpisodeIndex,
            episodeTitle = episode.title,
            episodeUrl = episode.url,
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L),
            updatedAtEpochMs = System.currentTimeMillis(),
            playedApiLineId = source.lineId.ifBlank { movie.apiLineId },
            playedMovieId = source.movieId ?: movie.id,
            movieYear = movie.year.ifBlank { history?.movieYear.orEmpty() },
        )
        viewModelScope.launch {
            historyWriteMutex.withLock {
                runCatching { historyRepository.saveProgress(item) }
                    .onSuccess { history ->
                        _state.update { it.copy(historyItems = history) }
                    }
            }
        }
    }

    fun retryCurrent() {
        when (_state.value.screen) {
            TvScreen.Home -> refreshHome(forceRefresh = true)
            TvScreen.ImmersiveCatalog -> loadImmersiveCatalog()
            TvScreen.History -> loadHistory()
            TvScreen.Search -> retrySearch()
            TvScreen.Detail -> if (_state.value.detailError != null) retryDetailRequest?.invoke()
            TvScreen.Player -> Unit
            TvScreen.Live -> refreshLive()
            TvScreen.PlatformLive -> retryPlatformLiveChannel()
            TvScreen.Settings -> checkForAppUpdate(showError = true)
            TvScreen.AiRecommend -> submitAiRecommendation()
        }
    }

    fun goBack(): Boolean {
        val current = _state.value
        if (current.bilibiliLoginDialogVisible) {
            closeBilibiliLoginDialog()
            return true
        }
        if (current.phoneSearchDialogVisible) {
            closePhoneSearchDialog()
            return true
        }
        val handled = when (current.screen) {
            TvScreen.Player -> {
                stopHistoryRecovery()
                _state.update {
                    it.copy(
                        screen = TvScreen.Detail,
                        selectedSourceIndex = it.playerSourceIndex,
                        selectedEpisodeIndex = it.playerEpisodeIndex,
                    )
                }
                true
            }
            TvScreen.Detail -> {
                historyResumeJob?.cancel()
                detailJob?.cancel()
                retryDetailRequest = null
                _state.update { it.copy(screen = it.detailReturnScreen) }
                true
            }
            TvScreen.ImmersiveCatalog -> {
                immersiveCatalogJob?.cancel()
                _immersiveCatalog.value = null
                _state.update { it.copy(screen = TvScreen.Home) }
                true
            }
            TvScreen.Settings -> {
                if (current.tvSourceEditor != null) backTvSourceEditor()
                else if (current.settingsReturnScreen == TvScreen.Live) {
                    _state.update { it.copy(settingsReturnScreen = TvScreen.Home) }
                    openLive()
                } else _state.update { it.copy(screen = current.settingsReturnScreen, settingsReturnScreen = TvScreen.Home) }
                true
            }
            TvScreen.Search, TvScreen.History, TvScreen.AiRecommend -> {
                if (current.screen == TvScreen.AiRecommend) cancelAiLookup()
                _state.update { it.copy(screen = TvScreen.Home) }
                true
            }
            TvScreen.Live -> {
                liveJob?.cancel()
                _state.update { it.copy(screen = TvScreen.Home, liveLoading = false, livePlaybackOverride = null) }
                true
            }
            TvScreen.PlatformLive -> {
                when (current.platformLiveDestination) {
                    PlatformLiveDestination.Player -> {
                        platformLiveResolveJob?.cancel()
                        _state.update {
                            it.copy(
                                platformLiveDestination = it.platformLivePlayerReturnDestination,
                                platformLiveResolving = false,
                                platformLiveError = null,
                                platformLiveStream = null,
                            )
                        }
                    }
                    PlatformLiveDestination.Favorites -> returnToPlatformLiveBrowse()
                    else -> {
                        platformLiveJob?.cancel()
                        openHome()
                    }
                }
                true
            }
            TvScreen.Home -> false
        }
        if (handled && _state.value.screen == TvScreen.Home && applyPendingVideoSources()) refreshHome()
        return handled
    }

    private fun loadHomePage(reset: Boolean, forceRefresh: Boolean = false) {
        homeJob?.cancel()
        val current = _state.value
        if (current.apiLines.isEmpty()) {
            _state.update {
                it.copy(homeLoading = false, loadingMore = false, homeLoadMoreFailed = false, homeError = NO_VIDEO_SOURCES)
            }
            return
        }
        val nextPage = if (reset) 1 else current.page + 1
        homeJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    homeLoading = reset,
                    loadingMore = !reset,
                    homeError = null,
                    homeLoadMoreFailed = false,
                    page = if (reset) 1 else it.page,
                    pageCount = if (reset) 1 else it.pageCount,
                    total = if (reset) 0 else it.total,
                    homeNotice = if (reset) null else it.homeNotice,
                    movies = if (reset) emptyList() else it.movies,
                    doubanHotMovies = if (reset && current.isShowingDoubanHot) emptyList() else it.doubanHotMovies,
                )
            }
            if (current.isShowingDoubanHot) {
                loadDoubanHotPage(current, nextPage, reset, forceRefresh)
            } else {
                loadCatalogHomePage(current, nextPage, reset, forceRefresh = forceRefresh)
            }
        }
    }

    fun syncPlayerEpisode(episodeIndex: Int) {
        val current = _state.value
        if (episodeIndex != current.playerEpisodeIndex &&
            current.detailMovie?.playSources?.getOrNull(current.playerSourceIndex)?.episodes?.getOrNull(episodeIndex) != null
        ) stopHistoryRecovery()
        _state.update { state ->
            val episodes = state.detailMovie
                ?.playSources
                ?.getOrNull(state.playerSourceIndex)
                ?.episodes
                .orEmpty()
            if (episodeIndex !in episodes.indices) {
                state
            } else {
                state.copy(
                    selectedSourceIndex = state.playerSourceIndex,
                    selectedEpisodeIndex = episodeIndex,
                    playerEpisodeIndex = episodeIndex,
                    playerStartPositionMs = 0L,
                )
            }
        }
    }

    private suspend fun loadDoubanHotPage(
        current: TvBoxUiState,
        nextPage: Int,
        reset: Boolean,
        forceRefresh: Boolean,
    ): Unit = coroutineScope {
        val categoryRequest = if (reset) {
            async {
                repository.getHomeCategoriesOrNull(current.selectedApiLineId, forceRefresh)
                    ?.takeIf { it.isNotEmpty() }
                    ?: current.categories.takeIf { it.isNotEmpty() }
                    ?: repository.getCachedHomePage(current.selectedApiLineId)?.categories
            }
        } else {
            null
        }
        val result = try {
            doubanHotRepository.getRecentHot(page = nextPage, forceRefresh = forceRefresh)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
        currentCoroutineContext().ensureActive()
        val doubanUnavailable = result?.items.isNullOrEmpty()
        val categories = if (doubanUnavailable) {
            categoryRequest?.cancel()
            null
        } else {
            categoryRequest?.await()
        }
        currentCoroutineContext().ensureActive()
        if (reset && (doubanUnavailable || categories.isNullOrEmpty())) {
            loadCatalogHomePage(
                current = current,
                nextPage = 1,
                reset = true,
                fromDouban = true,
                doubanUnavailable = doubanUnavailable,
                forceRefresh = forceRefresh,
            )
        } else if (result == null) {
            _state.update {
                it.copy(loadingMore = false, homeLoadMoreFailed = true)
            }
        } else {
            _state.update {
                it.copy(
                    categories = categories ?: it.categories,
                    doubanHotMovies = if (reset) {
                        result.items
                    } else {
                        (it.doubanHotMovies + result.items)
                            .distinctBy { item -> item.doubanId.ifBlank { item.title } }
                    },
                    page = result.page,
                    pageCount = result.pageCount,
                    total = result.total,
                    homeLoading = false,
                    loadingMore = false,
                    homeNotice = null,
                )
            }
        }
    }

    private suspend fun loadCatalogHomePage(
        current: TvBoxUiState,
        nextPage: Int,
        reset: Boolean,
        fromDouban: Boolean = false,
        doubanUnavailable: Boolean = false,
        forceRefresh: Boolean = false,
    ) {
        val useHomeSnapshot = reset && current.selectedCategoryId == null &&
            current.selectedParentCategoryId == null && !current.homeCatalogFilters.isActive
        val snapshot = if (useHomeSnapshot) repository.getCachedHomePage(current.selectedApiLineId) else null
        currentCoroutineContext().ensureActive()
        if (snapshot != null) {
            _state.update {
                it.copy(
                    categories = snapshot.categories.ifEmpty { it.categories },
                    movies = snapshot.movies,
                    total = snapshot.total,
                    homeLoading = false,
                    doubanHotFallbackActive = fromDouban || it.doubanHotFallbackActive,
                )
            }
        }
        val result = try {
            val selectedTypeId = current.selectedCategoryId
            val parentTypeIds = current.childCategoryIdsForSelectedParent()
            when {
                current.homeCatalogFilters.isActive -> repository.getMoviesByTypeIds(
                    apiLineId = current.selectedApiLineId,
                    page = nextPage,
                    typeIds = selectedTypeId?.let(::listOf) ?: parentTypeIds.ifEmpty {
                        listOfNotNull(current.selectedParentCategoryId)
                    },
                    filters = current.homeCatalogFilters,
                )
                selectedTypeId != null -> repository.getMovies(
                    apiLineId = current.selectedApiLineId,
                    page = nextPage,
                    typeId = selectedTypeId,
                )
                parentTypeIds.isNotEmpty() -> repository.getMoviesByTypeIds(
                    apiLineId = current.selectedApiLineId,
                    page = nextPage,
                    typeIds = parentTypeIds,
                )
                current.selectedParentCategoryId != null -> repository.getMovies(
                    apiLineId = current.selectedApiLineId,
                    page = nextPage,
                    typeId = current.selectedParentCategoryId,
                )
                reset -> repository.loadAvailableHomeCatalog(
                    current.selectedApiLineId, forceRefresh = forceRefresh || snapshot != null,
                )
                else -> repository.getHomeCatalogMovies(current.selectedApiLineId, nextPage)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            currentCoroutineContext().ensureActive()
            _state.update {
                if (snapshot != null) it.copy(homeNotice = "暂时无法更新，已显示上次加载的影片")
                else if (reset) it.copy(homeLoading = false, homeError = error.userMessage())
                else it.copy(loadingMore = false, homeLoadMoreFailed = true)
            }
            return
        }
        currentCoroutineContext().ensureActive()
        if (result == null) {
            _state.update {
                if (snapshot != null) it.copy(homeNotice = "暂时无法更新，已显示上次加载的影片")
                else it.copy(
                    homeLoading = false,
                    loadingMore = false,
                    doubanHotFallbackActive = fromDouban || it.doubanHotFallbackActive,
                    homeError = "暂时无法从任何视频源加载影片，请重试",
                )
            }
            return
        }

        val lineChanged = result.apiLine.id != current.selectedApiLineId
        val categories = result.categories.ifEmpty {
            val existing = if (lineChanged) emptyList() else snapshot?.categories.orEmpty().ifEmpty { current.categories }
            if (reset && (existing.isEmpty() || forceRefresh)) {
                repository.getHomeCategoriesOrNull(result.apiLine.id, forceRefresh).orEmpty().ifEmpty { existing }
            } else {
                existing
            }
        }
        currentCoroutineContext().ensureActive()
        val kind = categories.firstOrNull { it.id == current.selectedParentCategoryId }?.homeCatalogKind()
        val facets = when {
            lineChanged || kind == null -> HomeCatalogFacets()
            current.homeCatalogFilters.isActive -> current.homeCatalogFacets
            else -> current.homeCatalogFacets.observe(result.movies, kind, result.apiLine.homeFilterSupport())
        }
        val notice = when {
            doubanUnavailable -> "豆瓣热播暂时不可用，已显示${result.apiLine.name}最近更新"
            lineChanged -> "已切换到${result.apiLine.name}"
            else -> null
        }
        _state.update {
            it.copy(
                selectedApiLineId = result.apiLine.id,
                categories = categories,
                homeCatalogFacets = facets,
                homeCatalogFilters = if (lineChanged) HomeCatalogFilters() else it.homeCatalogFilters,
                movies = if (reset) {
                    result.movies
                } else {
                    (it.movies + result.movies).distinctBy { movie -> "${movie.apiLineId}-${movie.id}" }
                },
                page = result.page,
                pageCount = result.pageCount,
                total = result.total,
                homeLoading = false,
                loadingMore = false,
                doubanHotFallbackActive = fromDouban || it.doubanHotFallbackActive,
                homeNotice = if (reset) notice else it.homeNotice,
                homeError = when {
                    result.movies.isNotEmpty() || !reset -> null
                    current.homeCatalogFilters.isActive -> "没有符合筛选条件的影片"
                    else -> "当前没有影片"
                },
            )
        }
    }

    private suspend fun findPlayableMovie(item: AiRecommendationItem): Movie? {
        val keyword = item.searchKeyword.ifBlank { item.name }.trim()
        if (keyword.isBlank()) return null
        val movies = repository.getMovies(
            apiLineId = _state.value.let { it.preferredHomeApiLine?.id ?: it.selectedApiLineId },
            page = 1,
            keyword = keyword,
        ).movies
        if (movies.isEmpty()) return null

        val normalizedKeyword = keyword.normalizeAiMatchText()
        val normalizedName = item.name.normalizeAiMatchText()
        return movies.firstOrNull { movie ->
            val candidate = movie.name.normalizeAiMatchText()
            candidate == normalizedKeyword || candidate == normalizedName
        } ?: movies.firstOrNull { movie ->
            val candidate = movie.name.normalizeAiMatchText()
            candidate.isNotBlank() &&
                (candidate.contains(normalizedKeyword) || normalizedKeyword.contains(candidate))
        } ?: movies.first()
    }

    private suspend fun findPlayableDoubanMovie(title: String, apiLineId: String): Movie? {
        val keyword = title.trim()
        if (keyword.isBlank()) return null
        val movies = repository.getMovies(
            apiLineId = apiLineId,
            page = 1,
            keyword = keyword,
        ).movies
        val matchedIndex = findBestTitleMatchIndex(keyword, movies.map { it.name }) ?: return null
        return movies.getOrNull(matchedIndex)
    }

    private fun buildAiRecommendationRequest(query: String, excludedNames: List<String>): String {
        val distinctNames = excludedNames
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(12)
        if (distinctNames.isEmpty()) return query
        return buildString {
            append(query)
            append("\n请换一批推荐，不要重复这些作品：")
            append(distinctNames.joinToString("、"))
            append("。")
        }
    }

    private fun loadHistory() {
        viewModelScope.launch {
            runCatching { historyRepository.getHistory() }
                .onSuccess { history ->
                    _state.update { it.copy(historyItems = history) }
                }
        }
    }

    private fun refreshPlaybackHealth() {
        viewModelScope.launch {
            runCatching { playbackHealthRepository.getSnapshot() }
                .onSuccess { snapshot ->
                    _state.update { it.copy(playbackHealth = snapshot) }
                }
        }
    }

    private fun saveSettings(settings: AppSettings) {
        val previous = settingsWriteJob
        settingsWriteJob = viewModelScope.launch {
            previous?.join()
            runCatching { appSettingsRepository.saveSettings(settings) }
        }
    }

    private fun recordPlaybackIssue(state: TvBoxUiState, issueType: PlaybackIssueType) {
        val key = state.playbackHealthKeyOrNull() ?: return
        viewModelScope.launch {
            runCatching {
                playbackHealthRepository.recordIssue(
                    key = key,
                    issueType = issueType,
                    nowMs = System.currentTimeMillis(),
                )
            }.onSuccess { snapshot ->
                _state.update { it.copy(playbackHealth = snapshot) }
            }
        }
    }

    private fun TvBoxUiState.withLiveCatalog(catalog: LiveChannelCatalog, preservePlayback: Boolean): TvBoxUiState {
        val previousChannel = livePlayingChannel
        val sourceId = liveSourceId?.takeIf { catalog.channelsFor(it).isNotEmpty() }
        val channels = catalog.channelsFor(sourceId)
        val match = if (previousChannel == null) -1 else channels.indexOfFirst { channel ->
            channel.name == previousChannel.name && channel.groupName == previousChannel.groupName
        }
        if (preservePlayback && previousChannel != null) {
            // Keep the player's existing route snapshot, even if the refreshed list removes this channel.
            // Selecting a channel again (or reopening TV) takes the new list.
            return copy(
                liveCatalog = catalog,
                liveSourceId = sourceId,
                liveChannelIndex = match,
                livePlaybackOverride = previousChannel,
            )
        }
        val index = if (match >= 0) match
            else if (sourceId == liveSourceId) liveChannelIndex.coerceIn(0, channels.lastIndex.coerceAtLeast(0))
            else 0
        val previousLine = previousChannel?.lines?.getOrNull(liveLineIndex)?.requestKey
        val previousLineIndex = channels.getOrNull(match)?.lines
            ?.indexOfFirst { it.requestKey == previousLine }?.takeIf { it >= 0 }
        val remembered = channels.getOrNull(index)?.let { liveLinePreferences.preferredIndex(sourceId, it) }
        return copy(
            liveCatalog = catalog,
            liveSourceId = sourceId,
            liveChannelIndex = index,
            livePlaybackOverride = null,
            liveLineIndex = remembered ?: previousLineIndex ?: 0,
            liveLoading = false,
            liveError = null,
        )
    }

    private fun loadLiveChannels(force: Boolean = false) {
        val current = _state.value
        if (current.screen != TvScreen.Live) return
        liveJob?.cancel()
        _state.update { it.copy(liveLoading = true, liveError = null, liveSelectionId = it.liveSelectionId + 1) }
        if (!current.appSettingsLoaded) return
        val sources = current.appSettings.tvSources
        liveJob = viewModelScope.launch {
            try {
                val catalog = if (force) liveRepository.refreshCatalog(sources) else liveRepository.getCatalog(sources)
                currentCoroutineContext().ensureActive()
                _state.update { it.withLiveCatalog(catalog, preservePlayback = false) }
                if (force) scheduleTvSubscriptionRefresh()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        liveCatalog = LiveChannelCatalog(),
                        liveSourceId = null,
                        liveChannelIndex = 0,
                        livePlaybackOverride = null,
                        liveLineIndex = 0,
                        liveLoading = false,
                        liveError = error.userMessage(),
                    )
                }
            }
        }
    }

    private fun loadPlatformLiveSites() {
        platformLiveJob?.cancel()
        platformLiveResolveJob?.cancel()
        platformLiveJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    screen = TvScreen.PlatformLive,
                    platformLiveDestination = PlatformLiveDestination.Sites,
                    platformLiveLoading = true,
                    platformLiveLoadingMore = false,
                    platformLiveResolving = false,
                    platformLiveError = null,
                    platformLiveStream = null,
                )
            }
            runCatching { platformLiveRepository.getSites() }
                .onSuccess { sites ->
                    currentCoroutineContext().ensureActive()
                    if (_state.value.screen != TvScreen.PlatformLive ||
                        _state.value.platformLiveDestination != PlatformLiveDestination.Sites) return@onSuccess
                    _state.update {
                        if (it.platformLiveDestination != PlatformLiveDestination.Sites) it else it.copy(
                            platformLiveSites = sites,
                            platformLiveLoading = false,
                            platformLiveError = if (sites.isEmpty()) "没有可用平台直播服务" else null,
                        )
                    }
                    if (sites.isNotEmpty()) returnToPlatformLiveBrowse()
                }
                .onFailure { error ->
                    if (error is CancellationException) return@onFailure
                    _state.update {
                        if (it.platformLiveDestination != PlatformLiveDestination.Sites) it else it.copy(
                            platformLiveLoading = false,
                            platformLiveError = error.userMessage(),
                        )
                    }
                }
        }
    }

    private fun loadPlatformLiveFavorites() {
        viewModelScope.launch {
            platformLiveFavoritesMutex.withLock {
                runCatching { platformLiveFavoritesRepository.getFavorites() }
                    .onSuccess { favorites ->
                        _state.update { current ->
                            if (current.platformLiveDestination == PlatformLiveDestination.Favorites) {
                                current.copy(platformLiveFavorites = favorites, platformLiveRooms = favorites, platformLiveFavoriteError = null)
                            } else {
                                current.copy(platformLiveFavorites = favorites, platformLiveFavoriteError = null)
                            }
                        }
                    }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        _state.update { it.copy(platformLiveFavoriteError = error.userMessage()) }
                    }
            }
        }
    }

    private fun loadPlatformLiveCategories(site: PlatformLiveSite) {
        platformLiveJob?.cancel()
        platformLiveJob = viewModelScope.launch {
            _state.update {
                if (it.platformLiveSelectedSite?.id != site.id) it else {
                    it.copy(platformLiveLoading = true, platformLiveError = null)
                }
            }
            runCatching { platformLiveRepository.getCategoryTree(site.id) }
                .onSuccess { tree ->
                    currentCoroutineContext().ensureActive()
                    val current = _state.value
                    if (current.screen != TvScreen.PlatformLive || current.platformLiveSelectedSite?.id != site.id ||
                        current.platformLiveDestination == PlatformLiveDestination.Favorites) return@onSuccess
                    _state.update {
                        if (it.platformLiveSelectedSite?.id != site.id) it else {
                            it.copy(
                                platformLiveDestination = PlatformLiveDestination.ParentCategories,
                                platformLiveParentCategories = tree.parentCategories,
                                platformLiveSelectedParentCategory = null,
                                platformLiveCategories = tree.categories,
                                platformLiveLoading = false,
                                platformLiveError = if (tree.parentCategories.isEmpty()) "没有可用直播大分类" else null,
                            )
                        }
                    }
                    val group = tree.parentCategories.firstOrNull { parent ->
                        tree.categories.any { it.parentId == parent.id }
                    }
                    group?.let(::selectPlatformLiveParentCategory)
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    currentCoroutineContext().ensureActive()
                    _state.update {
                        if (it.platformLiveSelectedSite?.id != site.id) it else {
                            it.copy(platformLiveLoading = false, platformLiveError = error.userMessage())
                        }
                    }
                }
        }
    }

    private fun loadPlatformLiveRooms(category: PlatformLiveCategory, reset: Boolean, maxPages: Int = 1) {
        val state = _state.value
        val site = state.platformLiveSelectedSite ?: return
        val startPage = if (reset) 1 else state.platformLiveRoomPage + 1
        fun TvBoxUiState.isCurrentCategory() = screen == TvScreen.PlatformLive &&
            (platformLiveDestination == PlatformLiveDestination.Rooms ||
                platformLiveDestination == PlatformLiveDestination.Player) &&
            platformLiveSelectedSite?.id == site.id && platformLiveSelectedCategory?.id == category.id

        platformLiveJob?.cancel()
        platformLiveJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    platformLiveLoading = reset,
                    platformLiveLoadingMore = !reset,
                    platformLiveError = if (reset) null else it.platformLiveError,
                    platformLiveLoadMoreFailed = false,
                )
            }
            for (page in startPage until (startPage + maxPages)) {
                val result = try {
                    platformLiveRepository.getRooms(site.id, category.id, page)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    currentCoroutineContext().ensureActive()
                    _state.update {
                        when {
                            !it.isCurrentCategory() -> it
                            reset -> it.copy(
                                platformLiveLoading = false,
                                platformLiveError = error.userMessage(),
                            )
                            else -> it.copy(platformLiveLoadingMore = false, platformLiveLoadMoreFailed = true)
                        }
                    }
                    return@launch
                }
                currentCoroutineContext().ensureActive()
                if (!_state.value.isCurrentCategory()) return@launch
                val hasNextPage = result.page == page && page < result.pageCount
                val continueBatch = hasNextPage && page + 1 < startPage + maxPages &&
                    _state.value.platformLiveDestination == PlatformLiveDestination.Rooms
                _state.update {
                    val rooms = if (reset) result.rooms else
                        (it.platformLiveRooms + result.rooms).distinctBy(PlatformLiveRoom::id)
                    it.copy(
                        platformLiveRooms = rooms,
                        platformLiveRoomPage = maxOf(page, result.page),
                        platformLiveRoomPageCount = result.pageCount,
                        platformLiveLoading = false,
                        platformLiveLoadingMore = continueBatch,
                        platformLiveError = if (reset && rooms.isEmpty() && !hasNextPage) {
                            "这个分类暂时没有正在直播的房间"
                        } else {
                            it.platformLiveError
                        },
                    )
                }
                if (!continueBatch) break
            }
        }
    }

    private fun resolvePlatformLiveRoom(
        forceRefresh: Boolean = false,
        candidateIndex: Int = 0,
        isRecovery: Boolean = false,
    ) {
        val state = _state.value
        val room = state.platformLiveRooms.getOrNull(state.platformLiveRoomIndex) ?: return
        if (!isRecovery) {
            platformLiveRecoveryInProgress = false
            deviceLiveRefreshedDuringRecovery = false
        }
        platformLiveResolveJob?.cancel()
        platformLiveResolveJob = viewModelScope.launch {
            _state.update {
                if (it.platformLiveDestination != PlatformLiveDestination.Player ||
                    it.platformLiveRooms.getOrNull(it.platformLiveRoomIndex)?.id != room.id
                ) {
                    it
                } else {
                    it.copy(platformLiveResolving = true, platformLiveError = null, platformLiveStream = null)
                }
            }
            runCatching { platformLiveRepository.resolve(room, forceRefresh) }
                .onSuccess { stream ->
                    currentCoroutineContext().ensureActive()
                    _state.update {
                        if (it.platformLiveDestination != PlatformLiveDestination.Player ||
                            it.platformLiveRooms.getOrNull(it.platformLiveRoomIndex)?.id != room.id
                        ) {
                            it
                        } else {
                            it.copy(
                                platformLiveResolving = false,
                                platformLiveError = null,
                                platformLiveStream = stream.withActiveCandidate(candidateIndex),
                            )
                        }
                    }
                    platformLiveRecoveryInProgress = false
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    currentCoroutineContext().ensureActive()
                    _state.update {
                        if (it.platformLiveDestination != PlatformLiveDestination.Player ||
                            it.platformLiveRooms.getOrNull(it.platformLiveRoomIndex)?.id != room.id
                        ) {
                            it
                        } else {
                            it.copy(
                                platformLiveResolving = false,
                                platformLiveStream = null,
                                platformLiveError = error.userMessage(),
                            )
                        }
                    }
                    platformLiveRecoveryInProgress = false
                }
        }
    }

    private fun resolveBestPlaybackSourceIndex(
        state: TvBoxUiState,
        movie: Movie,
        requestedSourceIndex: Int,
        episodeIndex: Int,
    ): Int {
        val safeRequestedSourceIndex = requestedSourceIndex.coerceIn(
            0,
            movie.playSources.lastIndex.coerceAtLeast(0),
        )
        if (!state.appSettings.playbackAgentAutoSwitchEnabled) {
            return safeRequestedSourceIndex
        }
        return playbackAgent.selectBestSource(
            movie = movie,
            requestedSourceIndex = safeRequestedSourceIndex,
            episodeIndex = episodeIndex,
            healthSnapshot = state.playbackHealth,
        )?.sourceIndex ?: safeRequestedSourceIndex
    }

    override fun onCleared() {
        closePhoneSearchDialog()
        activeAiConfigServer?.stop()
        activeAiConfigServer = null
        activeVideoConfigServer?.stop()
        activeVideoConfigServer = null
        closeTvSourceQr()
        super.onCleared()
    }
}

internal fun TvBoxUiState.historyPlaybackTarget(): Pair<Int, Int>? {
    val resume = historyResume ?: return null
    return detailMovie?.playSources.orEmpty().withIndex().firstNotNullOfOrNull { (index, source) ->
        val episodeIndex = source.resumeEpisodeIndex(resume.item)
        if (index != playerSourceIndex && episodeIndex != null &&
            source.episodes[episodeIndex].url !in resume.failedUrls
        ) index to episodeIndex else null
    }
}

private fun TvBoxUiState.applyResumeCandidate(item: WatchHistoryItem, candidate: Movie): TvBoxUiState {
    val resume = historyResume ?: return this
    if (!resume.recoveryEnabled || (screen != TvScreen.Detail && screen != TvScreen.Player)) return this
    val active = detailMovie
    val knownUrls = active?.playSources.orEmpty().mapNotNull { source ->
        source.resumeEpisodeIndex(item)?.let { source.episodes[it].url }
    }.toMutableSet()
    val matches = candidate.playSources.filter { source ->
        source.resumeEpisodeIndex(item)?.let { knownUrls.add(source.episodes[it].url) } == true
    }
    if (matches.isEmpty()) return this
    if (active != null) return copy(detailMovie = active.copy(playSources = active.playSources + matches))

    val episodeIndex = matches.first().resumeEpisodeIndex(item) ?: return this
    return copy(
        detailMovie = candidate.copy(playSources = matches),
        detailLoading = false, detailError = null,
        selectedSourceIndex = 0, playerSourceIndex = 0,
        selectedEpisodeIndex = episodeIndex, playerEpisodeIndex = episodeIndex,
        playerStartPositionMs = item.positionMs.coerceAtLeast(0L),
        playerCanSkipIntro = false, playerPlayWhenReady = true,
        screen = TvScreen.Player,
    )
}

private fun TvBoxUiState.appendDetailSources(update: MovieDetailUpdate): TvBoxUiState {
    val active = detailMovie ?: return this
    if (active.id != update.movie.id || active.apiLineId != update.movie.apiLineId ||
        (screen != TvScreen.Player && screen != TvScreen.Detail)
    ) return this

    // Keep every existing playlist at its original index so the player never reloads it.
    val knownPlaylists = active.playSources.mapTo(mutableSetOf()) { source -> source.episodes.map { it.url } }
    val newSources = update.movie.playSources.filter { source ->
        knownPlaylists.add(source.episodes.map { it.url })
    }
    return copy(
        detailMovie = if (newSources.isEmpty()) active else active.copy(playSources = active.playSources + newSources),
        detailCompletedSources = update.completedSources,
        detailTotalSources = update.totalSources,
    )
}

private fun Throwable.userMessage(): String {
    return localizedMessage?.takeIf { it.isNotBlank() } ?: "网络请求失败，请稍后重试"
}

private fun TvBoxUiState.childCategoryIdsForSelectedParent(): List<Int> {
    val parentId = selectedParentCategoryId ?: return emptyList()
    return categories
        .filter { it.parentId == parentId }
        .map { it.id }
}

private fun TvBoxUiState.playbackHealthKeyOrNull(): String? {
    val movie = detailMovie ?: return null
    val source = movie.playSources.getOrNull(playerSourceIndex) ?: return null
    if (source.episodes.getOrNull(playerEpisodeIndex)?.url.isNullOrBlank()) return null
    return playbackHealthKey(
        movieId = movie.id,
        episodeIndex = playerEpisodeIndex,
        source = source,
    )
}

private fun String.normalizeAiMatchText(): String {
    return lowercase().filter { it.isLetterOrDigit() }
}

private fun normalizeMacCmsApiUrl(rawUrl: String): String? {
    val trimmed = rawUrl.trim()
    if (!trimmed.startsWith("http://", ignoreCase = true) &&
        !trimmed.startsWith("https://", ignoreCase = true)
    ) {
        return null
    }
    val withoutQuery = trimmed.substringBefore('?').substringBefore('#').trimEnd('/')
    if (withoutQuery.toHttpUrlOrNull() == null) return null
    return "$withoutQuery/"
}

private fun customVideoApiLineId(baseUrl: String): String {
    return "custom_" + Integer.toUnsignedString(baseUrl.lowercase().hashCode(), 36)
}

private const val NO_VIDEO_SOURCES = "没有启用的影视源，请前往「设置 → 视频接口」添加接口或开启默认影视源"
private const val PLATFORM_LIVE_SEARCH_PAGES_PER_BATCH = 5

private class DefaultAppUpdateRepositoryPlaceholder : AppUpdateRepository {
    override suspend fun checkForUpdate(currentVersionCode: Long): AppUpdate? = null
    override suspend fun downloadUpdate(update: AppUpdate, onProgress: (Int) -> Unit): java.io.File {
        error("AppUpdateRepository is not configured")
    }
}

private class DefaultAppSettingsRepositoryPlaceholder : AppSettingsRepository {
    override suspend fun getSettings(): AppSettings = AppSettings()
    override suspend fun saveSettings(settings: AppSettings): AppSettings = settings
}

private class DefaultPlaybackHealthRepositoryPlaceholder : PlaybackHealthRepository {
    override suspend fun getSnapshot(): PlaybackHealthSnapshot = PlaybackHealthSnapshot()
    override suspend fun recordIssue(
        key: String,
        issueType: PlaybackIssueType,
        nowMs: Long,
    ): PlaybackHealthSnapshot = PlaybackHealthSnapshot()

    override suspend fun recordSuccess(key: String, nowMs: Long): PlaybackHealthSnapshot = PlaybackHealthSnapshot()

    override suspend fun clear(): PlaybackHealthSnapshot = PlaybackHealthSnapshot()
}
