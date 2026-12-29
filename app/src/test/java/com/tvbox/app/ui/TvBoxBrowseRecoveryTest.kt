package com.tvbox.app.ui

import android.view.KeyEvent
import com.tvbox.app.data.DefaultPlatformLiveRepository
import com.tvbox.app.data.DoubanHotCategory
import com.tvbox.app.data.DoubanHotRepository
import com.tvbox.app.data.HistoryRepository
import com.tvbox.app.data.DefaultLiveRepository
import com.tvbox.app.data.CustomTvRefresh
import com.tvbox.app.data.LiveLinePreferences
import com.tvbox.app.data.LiveRepository
import com.tvbox.app.data.LOCAL_TV_SOURCE_PATH_EXAMPLE
import com.tvbox.app.data.LocalTvPathPermissionRequired
import com.tvbox.app.data.MovieDetailUpdate
import com.tvbox.app.data.MovieRepository
import com.tvbox.app.data.AppSettingsRepository
import com.tvbox.app.data.AiRecommendationRepository
import com.tvbox.app.data.AiRequestConfig
import com.tvbox.app.data.DefaultAiRecommendationRepository
import com.tvbox.app.data.MultiSourceSearchUpdate
import com.tvbox.app.data.PlatformLiveCategoryTree
import com.tvbox.app.data.PlatformLiveFavoritesRepository
import com.tvbox.app.data.PlatformLiveRepository
import com.tvbox.app.data.PlatformLiveRoomsPage
import com.tvbox.app.data.TitleSuggestionRepository
import com.tvbox.app.data.PhoneSearchMode
import com.tvbox.app.domain.ApiLine
import com.tvbox.app.domain.AppSettings
import com.tvbox.app.domain.AiModelConfig
import com.tvbox.app.domain.AiProviders
import com.tvbox.app.domain.AiRecommendationItem
import com.tvbox.app.domain.AiRecommendationResult
import com.tvbox.app.domain.Category
import com.tvbox.app.domain.CustomVideoApiLine
import com.tvbox.app.domain.CustomAiConfig
import com.tvbox.app.domain.DeviceMode
import com.tvbox.app.domain.CustomTvSource
import com.tvbox.app.domain.DoubanHotItem
import com.tvbox.app.domain.HomeCatalogFacets
import com.tvbox.app.domain.HomeCatalogFilters
import com.tvbox.app.domain.LiveChannel
import com.tvbox.app.domain.LiveChannelCatalog
import com.tvbox.app.domain.LiveChannelLine
import com.tvbox.app.domain.LiveChannelSource
import com.tvbox.app.domain.TvSourceSettings
import com.tvbox.app.domain.Movie
import com.tvbox.app.domain.PagedDoubanHotMovies
import com.tvbox.app.domain.PagedMovies
import com.tvbox.app.domain.PlaybackBufferSettings
import com.tvbox.app.domain.PlayEpisode
import com.tvbox.app.domain.PlaySource
import com.tvbox.app.domain.PlatformLiveCategory
import com.tvbox.app.domain.PlatformLiveParentCategory
import com.tvbox.app.domain.PlatformLiveRoom
import com.tvbox.app.domain.PlatformLiveSite
import com.tvbox.app.domain.ResolvedPlatformLiveStream
import com.tvbox.app.domain.TvTheme
import com.tvbox.app.domain.WatchHistoryItem
import com.tvbox.app.domain.introSkipSeconds
import com.tvbox.app.domain.outroSkipSeconds
import com.tvbox.app.domain.playbackSkipTitle
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TvBoxBrowseRecoveryTest {
    @Test
    fun watchNextColdStartWaitsForSourcePickerThenRestoresMatchingEpisode() = runBlocking {
        withViewModel(settings = Settings(AppSettings(homeSourcePromptHandled = false))) { vm ->
            vm.resumeFromWatchNext(history.apiLineId, history.movieId)
            val setup = vm.await { it.homeSourcePicker != null }
            assertEquals(TvScreen.Home, setup.screen)
            vm.dismissHomeSourcePicker()
            val resumed = vm.await { it.historyResume != null }
            assertEquals(history, resumed.historyResume?.item)
            assertEquals(history.episodeIndex, resumed.selectedEpisodeIndex)
            assertEquals(TvScreen.History, resumed.detailReturnScreen)
        }
    }

    @Test
    fun watchNextMissingItemFallsBackToHistory() = runBlocking {
        withViewModel { vm ->
            vm.resumeFromWatchNext("missing", history.movieId)
            val current = vm.await { it.screen == TvScreen.History }
            assertNull(current.historyResume)
        }
    }

    @Test
    fun selectingTitleSuggestionFillsSearchBoxAndImmediatelySearchesOnce() = runBlocking {
        val typed = mutableListOf<String>()
        val searched = mutableListOf<String>()
        val movies = Movies().apply {
            search = { query, _ ->
                searched += query
                flowOf(MultiSourceSearchUpdate(listOf(movie()), 1, 1, 1))
            }
        }
        withViewModel(movies = movies, titleSuggestions = TitleSuggestionRepository { query ->
            typed += query
            listOf("阿甘正传")
        }) { vm ->
            vm.openSearch()
            vm.editSearchQuery("A")
            vm.editSearchQuery("AGZZ")
            vm.await { it.searchTitleSuggestions.isNotEmpty() }
            assertEquals(listOf("AGZZ"), typed)
            assertTrue(searched.isEmpty())
            assertTrue(vm.selectSearchTitleSuggestion("阿甘正传"))
            assertEquals("阿甘正传", vm.state.value.searchQuery)
            assertTrue(vm.state.value.searchTitleSuggestions.isEmpty())
            assertFalse(vm.selectSearchTitleSuggestion("阿甘正传"))
            vm.await { it.searchResults.isNotEmpty() }
            assertEquals(listOf("阿甘正传"), searched)
            assertEquals(listOf("AGZZ"), typed)
        }
    }

    @Test
    fun staleOrFailedSuggestionsDoNotBreakNormalSearch() = runBlocking {
        val firstStarted = CompletableDeferred<Unit>()
        val secondStarted = CompletableDeferred<Unit>()
        val movies = Movies().apply {
            search = { _, _ -> flowOf(MultiSourceSearchUpdate(listOf(movie()), 1, 1, 1)) }
        }
        withViewModel(movies = movies, titleSuggestions = TitleSuggestionRepository { query ->
            if (query == "A") {
                firstStarted.complete(Unit)
                try {
                    awaitCancellation()
                } catch (_: kotlinx.coroutines.CancellationException) {
                    listOf("过期候选")
                }
            } else {
                secondStarted.complete(Unit)
                throw IOException("offline")
            }
        }) { vm ->
            vm.openSearch()
            vm.editSearchQuery("A")
            withTimeout(2_000) { firstStarted.await() }
            vm.editSearchQuery("AGZZ")
            withTimeout(2_000) { secondStarted.await() }
            assertTrue(vm.state.value.searchTitleSuggestions.isEmpty())
            assertFalse(vm.selectSearchTitleSuggestion("过期候选"))
            assertNull(vm.state.value.searchError)
            vm.submitSearch()
            vm.await { it.searchResults.isNotEmpty() }
            assertEquals("AGZZ", vm.state.value.searchQuery)
        }
    }

    @Test
    fun phoneAddsVideoApiWithoutOpeningAScannerOrChangingTheCurrentHome() = runBlocking {
        val settings = Settings(AppSettings(deviceMode = DeviceMode.Mobile, homeSourcePromptHandled = true, showDoubanHot = false))
        withViewModel(settings = settings) { vm ->
            vm.await { it.appSettingsLoaded && it.movies.isNotEmpty() && !it.homeLoading }
            vm.selectParentCategory(category.id)
            val before = vm.await { it.selectedParentCategoryId == category.id && it.movies.isNotEmpty() && !it.homeLoading }
            assertTrue(vm.addVideoApiFromDevice("No page", "https://example.invalid/vod/") != null)
            vm.openSettings()
            assertTrue(vm.addVideoApiFromDevice("Malformed", "https://") != null)
            assertTrue(vm.addVideoApiFromDevice(" ", "https://example.invalid/vod/") != null)
            assertTrue(vm.state.value.appSettings.customVideoApiLines.isEmpty())
            assertNull(vm.addVideoApiFromDevice(" Source 1 ", "https://example.invalid/vod/?ac=list"))
            assertNull(vm.addVideoApiFromDevice("Updated source", "https://example.invalid/vod/"))
            val source = vm.state.value.appSettings.customVideoApiLines.single()
            assertEquals("Updated source", source.name)
            assertEquals("https://example.invalid/vod/", source.baseUrl)
            assertTrue(vm.state.value.apiLines.any { it.id == source.id })
            assertEquals(before.appSettings.homeApiLineId, vm.state.value.preferredHomeApiLine?.id)
            assertEquals(before.selectedApiLineId, vm.state.value.selectedApiLineId)
            assertEquals(before.selectedParentCategoryId, vm.state.value.selectedParentCategoryId)
            assertEquals(before.movies, vm.state.value.movies)
            assertFalse(vm.state.value.videoApiConfigDialogVisible)
            assertNull(vm.state.value.videoApiConfigServerUrl)
            withTimeout(2_000L) {
                while (settings.value.customVideoApiLines != listOf(source)) yield()
            }
            assertEquals(before.appSettings.homeApiLineId, settings.value.homeApiLineId)
            vm.setCustomVideoSourceAsHome(source.id)
            assertEquals(source.id, vm.state.value.preferredHomeApiLine?.id)
            withTimeout(2_000L) { while (settings.value.homeApiLineId != source.id) yield() }
        }
    }

    @Test
    fun addingFirstCustomVideoSourceFillsAnEmptyHome() = runBlocking {
        val settings = Settings(AppSettings(
            deviceMode = DeviceMode.Mobile, homeSourcePromptHandled = true,
            useDefaultVideoSources = false, showDoubanHot = false,
        ))
        withViewModel(settings = settings) { vm ->
            vm.await { it.appSettingsLoaded && it.apiLines.isEmpty() }
            vm.openSettings()
            assertNull(vm.addVideoApiFromDevice("First", "https://first.invalid/vod/"))
            val source = vm.state.value.appSettings.customVideoApiLines.single()
            assertEquals(source.id, vm.state.value.selectedApiLineId)
            assertEquals(source.id, vm.state.value.preferredHomeApiLine?.id)
            assertFalse(vm.state.value.appSettings.useDefaultVideoSources)
        }
    }

    @Test
    fun addingACustomSourceDoesNotOverwriteAPreferredSourceWhileUsingAFallback() = runBlocking {
        val settings = Settings(AppSettings(
            deviceMode = DeviceMode.Mobile, homeSourcePromptHandled = true, showDoubanHot = false, homeApiLineId = "offline",
        ))
        withViewModel(settings = settings) { vm ->
            val before = vm.await { it.appSettingsLoaded && it.movies.isNotEmpty() && !it.homeLoading }
            assertEquals(apiLine.id, before.selectedApiLineId)
            vm.openSettings()
            assertNull(vm.addVideoApiFromDevice("Another", "https://example.invalid/vod/"))
            assertEquals("offline", vm.state.value.appSettings.homeApiLineId)
            assertEquals(before.selectedApiLineId, vm.state.value.selectedApiLineId)
            assertEquals(before.movies, vm.state.value.movies)
        }
    }

    @Test
    fun phoneAiFormsValidateModelsAndOnlyReuseTheKeyForTheSameEndpoint() = runBlocking {
        val provider = AiProviders.default
        val custom = AiProviders.custom
        val settings = Settings(AppSettings(deviceMode = DeviceMode.Mobile, homeSourcePromptHandled = true))
        withViewModel(settings = settings) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openSettings()
            assertTrue(vm.saveAiConfigurationFromDevice(provider.id, "", "fixture-model", "") != null)
            assertNull(vm.saveAiConfigurationFromDevice(provider.id, "", "fixture-model", "fixture-key"))
            assertNull(vm.saveAiConfigurationFromDevice(provider.id, "", "updated-model", ""))
            assertEquals(AiModelConfig("updated-model", "fixture-key"), vm.state.value.appSettings.aiModelConfigs[provider.id])
            vm.updateAiProvider(custom.id)
            val api = "https://example.invalid/v1"
            assertTrue(vm.saveAiConfigurationFromDevice(provider.id, "", "stale", "wrong") != null)
            assertNull(vm.saveAiConfigurationFromDevice(custom.id, "$api/chat/completions/", "manual/model", "custom-key"))
            assertNull(vm.saveAiConfigurationFromDevice(custom.id, "$api/models", "other/model", ""))
            assertTrue(vm.saveAiConfigurationFromDevice(custom.id, "$api/other", "different/model", "") != null)
            assertTrue(vm.loadCustomAiModelsFromDevice("$api/other", "").error?.contains("API Key") == true)
            assertTrue(vm.loadCustomAiModelsFromDevice("file:///tmp/v1", "custom-key").error?.contains("HTTP") == true)
            val saved = CustomAiConfig(api, "other/model", "custom-key")
            assertEquals(saved, vm.state.value.appSettings.customAiConfig)
            assertTrue(vm.state.value.aiConfigured)
            assertFalse(vm.state.value.aiConfigDialogVisible)
            assertNull(vm.state.value.aiConfigServerUrl)
            withTimeout(2_000L) {
                while (settings.value.customAiConfig != saved) yield()
            }
        }
    }

    @Test
    fun televisionDoesNotUseThePhoneDirectConfigurationEntryPoints() = runBlocking {
        withViewModel { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openSettings()
            assertTrue(vm.addVideoApiFromDevice("TV", "https://example.invalid/vod/") != null)
            assertTrue(vm.saveAiConfigurationFromDevice(AiProviders.default.id, "", "model", "fixture-key") != null)
            assertTrue(vm.state.value.appSettings.customVideoApiLines.isEmpty())
            assertTrue(vm.state.value.appSettings.aiModelConfigs.isEmpty())
        }
    }

    @Test
    fun managingVideoSourcesReselectsHomeAndDoesNotRestoreDisabledDefaultsOnRestart() = runBlocking {
        val one = CustomVideoApiLine("custom_one", "Custom 1", "https://one.invalid/")
        val two = CustomVideoApiLine("custom_two", "Custom 2", "https://two.invalid/")
        val settings = Settings(AppSettings(
            homeApiLineId = apiLine.id,
            customVideoApiLines = listOf(one, two),
            showDoubanHot = false,
            homeSourcePromptHandled = true,
        ))
        withViewModel(movies = Movies(), settings = settings) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.setDefaultVideoSources(false)
            assertEquals(listOf(one.toApiLine(), two.toApiLine()), vm.state.value.apiLines)
            assertEquals(one.id, vm.state.value.preferredHomeApiLine?.id)
            vm.removeCustomVideoSource(one.id)
            assertEquals(two.id, vm.state.value.preferredHomeApiLine?.id)
            vm.removeCustomVideoSource(two.id)
            val empty = vm.await { it.apiLines.isEmpty() && it.homeError?.contains("没有启用的影视源") == true }
            assertTrue(empty.movies.isEmpty())
            vm.openHomeSourcePicker()
            assertNull(vm.state.value.homeSourcePicker)
            vm.openSearch()
            vm.updateSearchQuery("影片")
            vm.submitSearch()
            val search = vm.await { it.searchError != null }
            assertFalse(search.searchLoading)
            assertEquals(empty.homeError, search.searchError)
            withTimeout(2_000) {
                while (settings.value.customVideoApiLines.isNotEmpty() || settings.value.useDefaultVideoSources) yield()
            }
        }
        withViewModel(movies = Movies(), settings = settings) { vm ->
            val restarted = vm.await { it.appSettingsLoaded && it.homeError != null }
            assertTrue(restarted.apiLines.isEmpty())
            assertFalse(restarted.appSettings.useDefaultVideoSources)
            vm.setDefaultVideoSources(true)
            assertEquals(apiLine.id, vm.state.value.preferredHomeApiLine?.id)
            assertEquals(listOf(apiLine), vm.state.value.apiLines)
        }
    }

    @Test
    fun coldHomeShowsSavedFirstPageAndKeepsItWhenRefreshFails() = runBlocking {
        val cached = PagedMovies(1, 3, 20, apiLine, listOf(category), listOf(movie(10)))
        val firstRefreshStarted = CompletableDeferred<Unit>()
        val failRefresh = CompletableDeferred<Unit>()
        val freshPage = CompletableDeferred<PagedMovies>()
        val repository = Movies().apply {
            cachedHomePage = cached
            catalog = {
                if (!firstRefreshStarted.isCompleted) {
                    firstRefreshStarted.complete(Unit)
                    failRefresh.await()
                    throw IOException("Source temporarily unavailable")
                }
                freshPage.await()
            }
        }

        withViewModel(movies = repository, settings = Settings(AppSettings(
            homeSourcePromptHandled = true, showDoubanHot = false,
        ))) { vm ->
            withTimeout(2_000L) { firstRefreshStarted.await() }
            val shown = vm.await { !it.homeLoading && it.movies == cached.movies }
            assertFalse(shown.canLoadMore)

            failRefresh.complete(Unit)
            val fallback = vm.await { it.homeNotice?.contains("上次加载") == true }
            assertEquals(cached.movies, fallback.movies)
            assertNull(fallback.homeError)

            vm.refreshHome(forceRefresh = true)
            freshPage.complete(cached.copy(movies = listOf(movie(11))))
            val refreshed = vm.await { it.movies.singleOrNull()?.id == 11 }
            assertNull(refreshed.homeNotice)
            assertTrue(refreshed.canLoadMore)
        }
    }

    @Test
    fun liveChannelStartsFromItsLastStableLineAfterSwitchingAndReloading() = runBlocking {
        val news = LiveChannel(1, "Local", "News", (1..4).map { LiveChannelLine("Line $it", "https://test.invalid/$it") })
        val sports = news.copy(number = 2, name = "Sports")
        var newsInCatalog = news
        val live = object : LiveRepository {
            override suspend fun getCatalog(settings: TvSourceSettings) =
                LiveChannelCatalog(listOf(LiveChannelSource("source", "Source", listOf(newsInCatalog, sports))))
            override suspend fun getSubscription(url: String) = emptyList<LiveChannel>()
        }
        val preferences = LiveLinePreferences.inMemory()
        withViewModel(live = live, liveLinePreferences = preferences) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openLive()
            vm.await { !it.liveLoading && it.liveChannels.isNotEmpty() }
            assertTrue(vm.playPreviousLiveLine())
            val oldSelection = vm.state.value.liveSelectionId
            assertEquals(3, vm.state.value.liveLineIndex)
            vm.playNextLiveChannel()
            assertEquals(0, vm.state.value.liveLineIndex)
            assertTrue(vm.playPreviousLiveLine())
            vm.rememberStableLiveLine(oldSelection, 3)
            vm.playPreviousLiveChannel()
            assertEquals(0, vm.state.value.liveLineIndex)

            val selection = vm.state.value.liveSelectionId
            vm.updateRecoveredLiveLine(selection, 3)
            vm.rememberStableLiveLine(selection, 3)
            vm.playNextLiveChannel()
            assertEquals(0, vm.state.value.liveLineIndex)
            vm.playPreviousLiveChannel()
            assertEquals(3, vm.state.value.liveLineIndex)
            assertTrue(vm.selectLiveChannelNumber(1))
            assertEquals(3, vm.state.value.liveLineIndex)

            assertTrue(vm.playPreviousLiveLine())
            assertTrue(vm.goBack())
            vm.openLive()
            assertEquals(3, vm.state.value.liveLineIndex)

            newsInCatalog = news.copy(lines = listOf(news.lines[0], news.lines[3], news.lines[1], news.lines[2]))
            vm.refreshLive()
            assertEquals(1, vm.await { !it.liveLoading }.liveLineIndex)
        }
        withViewModel(live = live, liveLinePreferences = preferences) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openLive()
            assertEquals(1, vm.await { !it.liveLoading && it.liveChannels.isNotEmpty() }.liveLineIndex)

            assertTrue(vm.playNextLiveLine())
            vm.rememberStableLiveLine(vm.state.value.liveSelectionId, 2)
            vm.playNextLiveChannel()
            vm.playPreviousLiveChannel()
            assertEquals(2, vm.state.value.liveLineIndex)

            newsInCatalog = news.copy(lines = listOf(news.lines[0], news.lines[2]))
            vm.refreshLive()
            assertEquals(0, vm.await { !it.liveLoading }.liveLineIndex)
        }
    }

    @Test
    fun switchingSourcesScopesChannelNumbersAndRefreshRetainsThePlayingChannel() = runBlocking {
        val shared = LiveChannel(1, "央视", "新闻", listOf(LiveChannelLine("线路1", "https://example.test/a")))
        val local = shared.copy(lines = listOf(LiveChannelLine("线路1", "https://example.test/b")))
        val sports = local.copy(number = 2, groupName = "体育", name = "赛事")
        val defaultSource = LiveChannelSource("default", "默认源", listOf(shared))
        val localSource = LiveChannelSource("local", "本地源", listOf(local, sports))
        var catalog = LiveChannelCatalog(listOf(defaultSource, localSource))
        val live = object : LiveRepository {
            override suspend fun getCatalog(settings: TvSourceSettings) = catalog
            override suspend fun getSubscription(url: String) = emptyList<LiveChannel>()
        }
        withViewModel(live = live) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openLive()
            val all = vm.await { it.liveChannels.isNotEmpty() && !it.liveLoading }
            assertNull(all.liveSourceId)
            assertEquals(2, all.liveChannels.first().lines.size)

            assertTrue(vm.selectLiveChannelNumber(2, "local"))
            assertEquals("local", vm.state.value.liveSourceId)
            assertEquals("赛事", vm.state.value.liveChannels[vm.state.value.liveChannelIndex].name)
            assertTrue(vm.selectLiveChannelNumber(1))
            assertEquals(local.lines, vm.state.value.liveChannels[vm.state.value.liveChannelIndex].lines)
            vm.playPreviousLiveChannel()
            assertEquals("赛事", vm.state.value.liveChannels[vm.state.value.liveChannelIndex].name)

            catalog = LiveChannelCatalog(listOf(defaultSource, localSource.copy(channels = listOf(
                sports.copy(number = 1), local.copy(number = 2),
            ))))
            vm.refreshLive()
            val refreshed = vm.await { !it.liveLoading && it.liveChannelIndex == 0 }
            assertEquals("赛事", refreshed.liveChannels[refreshed.liveChannelIndex].name)
            catalog = LiveChannelCatalog(listOf(defaultSource))
            vm.refreshLive()
            val recovered = vm.await { !it.liveLoading && it.liveSourceId == null }
            assertEquals(listOf(shared), recovered.liveChannels)
        }
    }

    @Test
    fun scheduledTvRefreshKeepsPlayingChannelEvenIfTheSubscriptionRemovesIt() = runBlocking {
        val online = CustomTvSource("online", "订阅", "https://example.test/list", setOf("新闻"), 1)
        val current = LiveChannel(1, "新闻", "当前台", listOf(LiveChannelLine("线路1", "https://example.test/old")))
        val next = current.copy(name = "新频道", lines = listOf(LiveChannelLine("线路1", "https://example.test/new")))
        val before = LiveChannelSource(online.id, online.name, listOf(current))
        val after = before.copy(channels = listOf(next))
        val refreshStarted = CompletableDeferred<Unit>()
        val due = CompletableDeferred<Unit>()
        val secondCheck = CompletableDeferred<Unit>()
        val live = object : LiveRepository {
            var checks = 0
            override suspend fun getSubscription(url: String) = emptyList<LiveChannel>()
            override suspend fun getCatalog(settings: TvSourceSettings) = LiveChannelCatalog(listOf(before))
            override suspend fun refreshCustomSubscriptions(sources: List<CustomTvSource>): CustomTvRefresh {
                assertEquals(listOf(online), sources)
                if (++checks == 1) {
                    refreshStarted.complete(Unit)
                    due.await()
                } else secondCheck.complete(Unit)
                return CustomTvRefresh(listOf(after), if (checks == 1) 10 else 21_600_000L)
            }
        }
        val settings = Settings(AppSettings(homeSourcePromptHandled = true, tvSources = TvSourceSettings(false, listOf(online))))
        withViewModel(live = live, settings = settings) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openLive()
            val playing = vm.await { !it.liveLoading && it.livePlayingChannel != null }
            assertEquals(current, playing.livePlayingChannel)
            assertFalse(refreshStarted.isCompleted)
            vm.setTvSubscriptionRefreshForeground(true)
            withTimeout(2_000) { refreshStarted.await() }
            due.complete(Unit)
            val updated = vm.await { it.liveChannels == listOf(next) }
            assertEquals(current, updated.livePlayingChannel)
            assertEquals(playing.liveSelectionId, updated.liveSelectionId)
            assertFalse(updated.liveLoading)
            vm.playNextLiveChannel()
            assertEquals(next, vm.state.value.livePlayingChannel)
            withTimeout(2_000) { secondCheck.await() }
            vm.setTvSubscriptionRefreshForeground(false)
        }
    }

    @Test
    fun backgroundingCancelsSubscriptionRefreshAndResumeChecksAgain() = runBlocking {
        val online = CustomTvSource("online", "订阅", "https://example.test/list", setOf("新闻"), 1)
        val firstStarted = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val resumed = CompletableDeferred<Unit>()
        val live = object : LiveRepository {
            var checks = 0
            override suspend fun getSubscription(url: String) = emptyList<LiveChannel>()
            override suspend fun getCatalog(settings: TvSourceSettings) = LiveChannelCatalog()
            override suspend fun refreshCustomSubscriptions(sources: List<CustomTvSource>): CustomTvRefresh? {
                if (++checks == 1) {
                    firstStarted.complete(Unit)
                    try {
                        awaitCancellation()
                    } finally {
                        cancelled.complete(Unit)
                    }
                }
                resumed.complete(Unit)
                return null
            }
        }
        val settings = Settings(AppSettings(homeSourcePromptHandled = true, tvSources = TvSourceSettings(false, listOf(online))))
        withViewModel(live = live, settings = settings) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.setTvSubscriptionRefreshForeground(true)
            withTimeout(2_000) { firstStarted.await() }
            vm.setTvSubscriptionRefreshForeground(false)
            withTimeout(2_000) { cancelled.await() }
            assertFalse(resumed.isCompleted)
            vm.setTvSubscriptionRefreshForeground(true)
            withTimeout(2_000) { resumed.await() }
        }
    }

    @Test
    fun localTvFilePickerOffersThePathFallbackAndRetriesItAfterPermission() = runBlocking {
        var allowed = false
        val attempted = mutableListOf<String>()
        val channel = LiveChannel(1, "央视", "测试频道", listOf(LiveChannelLine("线路1", "https://example.test/live.m3u8")))
        withViewModel(localTvFileReader = { path ->
            attempted += path
            if (!allowed) throw LocalTvPathPermissionRequired()
            "iptv.m3u" to listOf(channel)
        }) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openSettings()
            vm.openTvSourceManager()
            vm.openTvLocalImport()
            assertTrue(vm.state.value.tvSourceEditor?.pickerRequested == true)
            vm.onTvLocalPickerOpened()
            assertFalse(vm.state.value.tvSourceEditor?.pickerRequested == true)
            assertEquals(TvSourceInputMode.LocalFile, vm.state.value.tvSourceEditor?.inputMode)

            vm.updateTvLocalFilePath(LOCAL_TV_SOURCE_PATH_EXAMPLE)
            vm.previewTvLocalFilePath()
            val blocked = vm.await { it.tvSourceEditor?.pathPermissionRequired == true }
            assertEquals(LOCAL_TV_SOURCE_PATH_EXAMPLE, blocked.tvSourceEditor?.filePath)
            allowed = true
            vm.previewTvLocalFilePath()
            val preview = vm.await { it.tvSourceEditor?.preview != null }
            assertEquals(listOf(channel), preview.tvSourceEditor?.preview?.channels)
            assertFalse(preview.tvSourceEditor?.pathPermissionRequired == true)
            assertEquals(List(2) { "/storage/emulated/0/Download/iptv.m3u" }, attempted)
            vm.saveTvSource()
            val source = vm.state.value.appSettings.tvSources.customSources.single()
            assertEquals("iptv.m3u", source.name)
            assertEquals(listOf(channel), source.localChannels)
        }
    }

    @Test
    fun homeCatalogOptionsFollowTheParentAndFiltersStayActiveAcrossCategoryAndPageChanges() = runBlocking {
        val line = apiLine.copy(baseUrls = listOf("https://api.dyttcj.com/api.php/provide/vod/at/json/"))
        val categories = listOf(Category(1, 0, "电影片"), Category(7, 1, "喜剧片"), Category(2, 0, "连续剧"))
        val filterCalls = mutableListOf<Triple<Int, List<Int>, HomeCatalogFilters>>()
        val source = Movies(listOf(line)).apply {
            catalog = { page ->
                PagedMovies(page, 3, 30, line, categories, listOf(
                    movie(page).copy(year = "2025", area = "中国香港 / 香港", genres = listOf("喜剧")),
                ))
            }
            filteredCatalog = { page, types, filters ->
                filterCalls += Triple(page, types, filters)
                catalog(page)
            }
        }

        withViewModel(movies = source) { vm ->
            vm.await { !it.homeLoading && it.categories == categories }
            assertEquals(HomeCatalogFacets(), vm.state.value.homeCatalogFacets)
            vm.selectParentCategory(1)
            val film = vm.await { !it.homeLoading && it.homeCatalogFacets.years.isNotEmpty() }
            assertEquals(listOf(2025), film.homeCatalogFacets.years)
            assertEquals("中国香港", film.homeCatalogFacets.areas.single().label)
            vm.selectChildCategory(7)
            val applied = HomeCatalogFilters(area = "香港", year = 2025)
            vm.selectHomeCatalogFilters(applied)
            vm.await { !it.homeLoading && it.movies.isNotEmpty() }
            vm.loadNextPage()
            vm.await { !it.loadingMore && it.page == 2 }
            assertTrue(Triple(2, listOf(7), applied) in filterCalls)
            vm.selectChildCategory(null)
            assertEquals(applied, vm.state.value.homeCatalogFilters)

            vm.selectParentCategory(2)
            val series = vm.await { !it.homeLoading && it.homeCatalogFacets.genres.isNotEmpty() }
            assertEquals(HomeCatalogFilters(), series.homeCatalogFilters)
            assertTrue(series.homeCatalogFacets.areas.isEmpty())
            assertEquals(listOf("喜剧"), series.homeCatalogFacets.genres)
            vm.selectDoubanHot()
            assertEquals(HomeCatalogFacets(), vm.state.value.homeCatalogFacets)
        }
    }

    @Test
    fun aiWithoutConfigurationOpensSetupAndDoesNotSendRequests() = runBlocking {
        val requests = mutableListOf<String>()
        val ai = object : AiRecommendationRepository {
            override suspend fun getRecommendations(query: String, userConfig: AiRequestConfig): AiRecommendationResult {
                requests += query
                return AiRecommendationResult("Test", emptyList())
            }
        }
        withViewModel(ai = ai) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openAiRecommend()
            assertEquals(TvScreen.AiRecommend, vm.state.value.screen)
            assertFalse(vm.state.value.aiConfigured)
            vm.openPhoneSearchDialog()
            assertFalse(vm.state.value.phoneSearchDialogVisible)

            vm.submitAiRecommendation("悬疑电影")
            vm.refreshAiRecommendationBatch()
            yield()
            assertTrue(requests.isEmpty())
            assertFalse(vm.state.value.aiLoading)

            vm.openAiSettings()
            assertEquals(TvScreen.Settings, vm.state.value.screen)
            assertEquals(TvScreen.AiRecommend, vm.state.value.settingsReturnScreen)
            assertTrue(vm.goBack())
            assertEquals(TvScreen.AiRecommend, vm.state.value.screen)
            vm.openSettings()
            assertTrue(vm.goBack())
            assertEquals(TvScreen.Home, vm.state.value.screen)
        }
    }

    @Test
    fun phoneInputStartsAiRecommendationOnTvAndClosesTheSession() = runBlocking {
        val provider = AiProviders.default
        val settings = Settings(AppSettings(
            homeSourcePromptHandled = true,
            aiModelConfigs = mapOf(provider.id to AiModelConfig("chosen-model", "fixture-key")),
        ))
        val prompt = "适合全家看的喜剧电影"
        val ai = object : AiRecommendationRepository {
            override suspend fun getRecommendations(query: String, userConfig: AiRequestConfig): AiRecommendationResult {
                assertTrue(query.contains(prompt))
                assertEquals("chosen-model", userConfig.model)
                return AiRecommendationResult("扫码推荐结果", emptyList())
            }
        }
        withViewModel(settings = settings, ai = ai) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openAiRecommend()
            vm.openPhoneSearchDialog()
            val dialog = vm.await { it.phoneSearchUrl != null }
            assertEquals(PhoneSearchMode.AiRecommend, dialog.phoneSearchSessionMode)
            val url = requireNotNull(dialog.phoneSearchUrl)
            val page = phoneInputRequest(url)
            assertEquals(200, page.first)
            assertTrue(page.second.contains("找片需求"))
            val body = "${URI(url).rawQuery}&query=${URLEncoder.encode(prompt, "UTF-8")}"
            val submitted = phoneInputRequest(url.substringBefore("/?") + "/search", body)
            assertEquals(200, submitted.first)
            assertTrue(submitted.second.contains("AI 推荐结果"))
            val result = vm.await { it.aiTitle == "扫码推荐结果" && !it.phoneSearchDialogVisible }
            assertEquals(prompt, result.aiQuery)
            assertTrue(result.searchQuery.isEmpty())
            assertEquals(0, result.phoneSearchCompletedNonce)
            assertNull(result.phoneSearchUrl)
        }
    }

    @Test
    fun aiWithConfigurationSubmitsUsingTheSelectedProvider() = runBlocking {
        val provider = AiProviders.default
        val settings = Settings(AppSettings(
            homeSourcePromptHandled = true,
            aiModelConfigs = mapOf(provider.id to AiModelConfig("chosen-model", "fixture-key")),
        ))
        val ai = object : AiRecommendationRepository {
            override suspend fun getRecommendations(query: String, userConfig: AiRequestConfig): AiRecommendationResult {
                assertEquals(AiRequestConfig(provider.chatCompletionsUrl, "chosen-model", "fixture-key"), userConfig)
                assertTrue(query.contains("悬疑电影"))
                return AiRecommendationResult("测试结果", emptyList())
            }
        }
        withViewModel(settings = settings, ai = ai) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openAiRecommend()
            assertTrue(vm.state.value.aiConfigured)
            vm.submitAiRecommendation("悬疑电影")
            vm.await { it.aiTitle == "测试结果" }
        }
    }

    @Test
    fun sharedSearchKeepsBothQueriesAndResultsAndReturnsToAiFromDetails() = runBlocking {
        val modelCalls = mutableListOf<String>()
        val matchedMovie = movie()
        val item = AiRecommendationItem(matchedMovie.name, "", "", "", "Test reason", "", matchedMovie.name)
        val provider = AiProviders.default
        val settings = Settings(AppSettings(
            homeSourcePromptHandled = true,
            aiModelConfigs = mapOf(provider.id to AiModelConfig("chosen-model", "fixture-key")),
        ))
        val ai = object : AiRecommendationRepository {
            override suspend fun getRecommendations(query: String, userConfig: AiRequestConfig): AiRecommendationResult {
                modelCalls += query
                return AiRecommendationResult("Test AI", listOf(item))
            }
        }
        val movies = Movies().apply {
            search = { _, _ -> flowOf(MultiSourceSearchUpdate(listOf(matchedMovie), 1, 1, 1)) }
            detail = { _, _ -> flowOf(MovieDetailUpdate(matchedMovie, 1, 1)) }
        }
        withViewModel(movies = movies, ai = ai, settings = settings) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openSearchMode(SearchMode.Title)
            vm.editSearchQuery("Show 7")
            vm.submitSearch()
            vm.await { it.searchResults.isNotEmpty() && !it.searchLoading }
            assertTrue(modelCalls.isEmpty())

            vm.openSearchMode(SearchMode.Ai)
            assertEquals(PhoneSearchMode.AiRecommend, vm.state.value.phoneSearchMode)
            vm.submitAiRecommendation("Fast mystery")
            vm.await { it.aiResults.isNotEmpty() && !it.aiLoading }
            vm.openSearchMode(SearchMode.Title)
            assertEquals(PhoneSearchMode.Search, vm.state.value.phoneSearchMode)
            assertEquals("Show 7", vm.state.value.searchQuery)
            assertEquals(listOf(matchedMovie), vm.state.value.searchResults)
            vm.openSearchMode(SearchMode.Ai)
            assertEquals("Fast mystery", vm.state.value.aiQuery)
            assertEquals(item, vm.state.value.aiResults.single().recommendation)
            assertEquals(listOf("Fast mystery"), modelCalls)

            vm.openAiRecommendation(item)
            val detail = vm.await { it.screen == TvScreen.Detail && it.detailMovie != null }
            assertEquals(TvScreen.AiRecommend, detail.detailReturnScreen)
            assertTrue(vm.goBack())
            assertEquals(SearchMode.Ai, vm.state.value.screen.searchMode)
            assertEquals(item, vm.state.value.aiResults.single().recommendation)
        }
    }

    @Test
    fun changingSearchTabsClosesQrAndLateAiLookupCannotOpenDetails() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val allowLookupToFinish = CompletableDeferred<Unit>()
        val lookupFinished = CompletableDeferred<Unit>()
        val movies = Movies().apply {
            keywordLookup = { page ->
                started.complete(Unit)
                withContext(NonCancellable) {
                    allowLookupToFinish.await()
                    lookupFinished.complete(Unit)
                    catalog(page)
                }
            }
        }
        withViewModel(movies = movies) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openSearchMode(SearchMode.Title)
            vm.openPhoneSearchDialog()
            vm.await { it.phoneSearchUrl != null }
            vm.openSearchMode(SearchMode.Ai)
            assertNull(vm.state.value.phoneSearchSessionMode)
            assertNull(vm.state.value.phoneSearchUrl)

            vm.openAiRecommendation(AiRecommendationItem("Show 7", "", "", "", "", "", "Show 7"))
            try {
                withTimeout(2_000) { started.await() }
                vm.openSearchMode(SearchMode.Title)
            } finally {
                allowLookupToFinish.complete(Unit)
            }
            withTimeout(2_000) { lookupFinished.await() }
            yield()
            assertEquals(TvScreen.Search, vm.state.value.screen)
            assertNull(vm.state.value.aiResolvingKeyword)
            assertNull(vm.state.value.detailMovie)
        }
    }

    @Test
    fun remoteNumberKeysReachSearchTabsWithoutReassigningOtherShortcuts() {
        assertEquals(SearchMode.Title, searchModeForKey(KeyEvent.KEYCODE_2))
        assertEquals(SearchMode.Title, searchModeForKey(KeyEvent.KEYCODE_NUMPAD_2))
        assertEquals(SearchMode.Ai, searchModeForKey(KeyEvent.KEYCODE_3))
        assertEquals(SearchMode.Ai, searchModeForKey(KeyEvent.KEYCODE_NUMPAD_3))
        assertNull(searchModeForKey(KeyEvent.KEYCODE_4))
        assertNull(TvScreen.Home.searchMode)
    }

    @Test
    fun cinemaPlatformLiveUsesItsOwnNavigationAndHomeKeepsTheAppRail() {
        val browsing = TvBoxUiState(
            screen = TvScreen.PlatformLive,
            platformLiveDestination = PlatformLiveDestination.Rooms,
            appSettings = AppSettings(theme = TvTheme.Cinema),
        )
        assertFalse(browsing.showCinemaNavigation)
        assertFalse(browsing.copy(platformLiveDestination = PlatformLiveDestination.Player).showCinemaNavigation)
        assertFalse(browsing.copy(platformLiveDestination = PlatformLiveDestination.Favorites).showCinemaNavigation)
        assertTrue(browsing.copy(screen = TvScreen.Home).showCinemaNavigation)
    }

    @Test
    fun searchDistinguishesUnavailableSourcesFromNoMatchesAndKeepsPartialResults() = runBlocking {
        val requests = mutableListOf<Pair<String, Boolean>>()
        val movies = Movies().apply {
            search = { keyword, retry ->
                requests += keyword to retry
                val found = if (retry) listOf(movie()) else emptyList()
                val successCount = if (retry || keyword == "no match") 1 else 0
                flowOf(MultiSourceSearchUpdate(found, completedSources = 2, totalSources = 2, successfulSources = successCount))
            }
        }

        withViewModel(movies = movies) { vm ->
            vm.openSearch()
            vm.updateSearchQuery("offline")
            vm.submitSearch()
            val unavailable = vm.await { it.searchError != null }
            assertEquals("暂时无法连接视频源，请重试", unavailable.searchError)
            assertEquals(2, unavailable.searchFailedSources)

            vm.retrySearch()
            val partial = vm.await { it.searchResults.isNotEmpty() }
            assertEquals(1, partial.searchFailedSources)
            assertNull(partial.searchError)

            vm.updateSearchQuery("no match")
            vm.submitSearch()
            val noMatch = vm.await { it.searchError != null }
            assertEquals("可用视频源未找到相关影片，部分视频源请求失败", noMatch.searchError)
            assertEquals(listOf("offline" to false, "offline" to true, "no match" to false), requests)
        }
    }

    @Test
    fun lateSourceUpdatesAppendWithoutChangingThePlayingPlaylistOrEpisode() = runBlocking {
        val primary = playlist("primary")
        val selected = playlist("selected")
        val late = playlist("late")
        val finish = CompletableDeferred<Unit>()
        val repository = Movies().apply {
            detail = { _, _ ->
                flow {
                    emit(MovieDetailUpdate(movie(sources = listOf(primary, selected)), 2, 3))
                    finish.await()
                    emit(MovieDetailUpdate(movie(sources = listOf(primary, late, selected)), 3, 3))
                }
            }
        }

        withViewModel(movies = repository) { vm ->
            vm.await { !it.homeLoading && it.movies.isNotEmpty() }
            vm.updatePlaybackAgentAutoSwitch(false)
            vm.openDetail(movieId = 7, apiLineId = apiLine.id)
            vm.await { it.detailMovie != null }
            vm.openPlayer(sourceIndex = 1, episodeIndex = 4, startPositionMs = 32_000L)
            finish.complete(Unit)

            val state = vm.await { it.detailCompletedSources == 3 }
            assertEquals(listOf(primary, selected, late), state.detailMovie?.playSources)
            assertSame(selected, state.detailMovie?.playSources?.get(state.playerSourceIndex))
            assertEquals(TvScreen.Player, state.screen)
            assertEquals(4, state.playerEpisodeIndex)
            assertEquals(4, state.selectedEpisodeIndex)
            assertEquals(32_000L, state.playerStartPositionMs)
            vm.goBack()
            assertEquals(1, vm.state.value.selectedSourceIndex)
            assertEquals(4, vm.state.value.selectedEpisodeIndex)
        }
    }

    @Test
    fun retryDetailsKeepsTheRequestedSourceAndTheReturnScreen() = runBlocking {
        val requests = mutableListOf<Pair<String, Int>>()
        val repository = Movies().apply {
            detail = { source, id ->
                flow {
                    requests += source to id
                    if (requests.size == 1) throw IOException("Detail failed")
                    emit(MovieDetailUpdate(movie(id), 1, 1))
                }
            }
        }

        withViewModel(movies = repository) { vm ->
            vm.openSearch()
            vm.openDetail(movieId = 7, apiLineId = apiLine.id)
            assertNull(vm.await { it.detailError != null }.detailMovie)
            vm.retryCurrent()

            val state = vm.await { it.detailMovie != null }
            assertEquals(listOf(apiLine.id to 7, apiLine.id to 7), requests)
            assertNull(state.detailError)
            vm.goBack()
            assertEquals(TvScreen.Search, vm.state.value.screen)
        }
    }

    @Test
    fun retryResumeUsesTheOriginalEpisodeAndProgress() = runBlocking {
        val requests = mutableListOf<Pair<String, Int>>()
        val repository = Movies().apply {
            resume = { source, id ->
                requests += source to id
                if (requests.size == 1) throw IOException("Resume failed")
                movie(id, listOf(playlist("resume")))
            }
        }

        withViewModel(movies = repository) { vm ->
            vm.resumeHistory(history, TvScreen.History)
            assertNull(vm.await { it.detailError != null }.detailMovie)
            vm.retryCurrent()

            val state = vm.await { it.screen == TvScreen.Player }
            assertEquals(listOf(apiLine.id to 7, apiLine.id to 7), requests)
            assertEquals(history.episodeIndex, state.playerEpisodeIndex)
            assertEquals(history.positionMs, state.playerStartPositionMs)
            assertFalse(state.playerCanSkipIntro)
            vm.goBack()
            vm.goBack()
            assertEquals(TvScreen.History, vm.state.value.screen)
        }
    }

    @Test
    fun localHistoryLoadsDuringAnOnlineRequestAndCatalogPaginationRetriesTheSamePage() = runBlocking {
        val firstPage = CompletableDeferred<Unit>()
        val requests = mutableListOf<Int>()
        val repository = Movies().apply {
            catalog = { page ->
                requests += page
                if (page == 1) firstPage.await()
                if (requests.size == 2) throw IOException("Page failed")
                PagedMovies(page, 2, 2, apiLine, listOf(category), listOf(movie(page)))
            }
        }

        withViewModel(movies = repository) { vm ->
            val loading = vm.await { it.homeLoading && it.historyItems.isNotEmpty() }
            assertEquals(listOf(history), loading.historyItems)
            firstPage.complete(Unit)
            vm.await { !it.homeLoading && it.movies.isNotEmpty() }
            vm.loadNextPage()

            val failed = vm.await { it.homeLoadMoreFailed }
            assertNull(failed.homeError)
            assertEquals(listOf(1), failed.movies.map { it.id })
            assertEquals(listOf(history), failed.historyItems)
            assertEquals(1, failed.page)
            assertTrue(failed.canLoadMore)
            vm.loadNextPage()

            val result = vm.await { it.page == 2 }
            assertEquals(listOf(1, 2, 2), requests)
            assertEquals(listOf(1, 2), result.movies.map { it.id })
            assertFalse(result.homeLoadMoreFailed)
        }
    }

    @Test
    fun disablingDoubanCancelsItsLoadAndKeepsItOffOnRestart() = runBlocking {
        val settings = Settings(AppSettings(homeSourcePromptHandled = true))
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val hotMovie = DoubanHotItem("hot", "Hot movie", "", 0.0, 0, "")
        var requests = 0
        val douban = Douban { page, _ ->
            if (++requests == 1) {
                started.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    cancelled.complete(Unit)
                }
            }
            PagedDoubanHotMovies(page, 1, 1, listOf(hotMovie))
        }

        withViewModel(douban = douban, settings = settings) { vm ->
            withTimeout(2_000L) { started.await() }
            vm.updateShowDoubanHot(false)
            withTimeout(2_000L) { cancelled.await() }
            val catalog = vm.await { !it.homeLoading && it.movies.isNotEmpty() }
            assertEquals(HomeFeedMode.Catalog, catalog.homeFeedMode)
            assertTrue(catalog.doubanHotMovies.isEmpty())
            withTimeout(2_000L) { settings.saved.await() }
            assertFalse(settings.value.showDoubanHot)
        }

        withViewModel(douban = douban, settings = settings) { vm ->
            val catalog = vm.await { !it.homeLoading && it.movies.isNotEmpty() }
            assertFalse(catalog.isShowingDoubanHot)
            vm.selectDoubanHot()
            yield()
            assertEquals(1, requests)
            vm.updateShowDoubanHot(true)
            val hot = vm.await { it.doubanHotMovies.isNotEmpty() }
            assertTrue(hot.isShowingDoubanHot)
            assertEquals(listOf(hotMovie), hot.doubanHotMovies)
            assertEquals(2, requests)
        }
    }

    @Test
    fun doubanPaginationKeepsResultsAndForcesAFreshRetry() = runBlocking {
        val requests = mutableListOf<Pair<Int, Boolean>>()
        val douban = Douban { page, refresh ->
            requests += page to refresh
            if (page == 2 && !refresh) throw IOException("Page failed")
            PagedDoubanHotMovies(page, 2, 2, listOf(DoubanHotItem("$page", "Show $page", "", 0.0, 0, "")))
        }

        withViewModel(douban = douban) { vm ->
            vm.await { it.doubanHotMovies.isNotEmpty() }
            vm.loadNextPage()

            val failed = vm.await { it.homeLoadMoreFailed }
            assertNull(failed.homeError)
            assertTrue(failed.isShowingDoubanHot)
            assertEquals(listOf("1"), failed.doubanHotMovies.map { it.doubanId })
            vm.loadNextPage()

            val result = vm.await { it.page == 2 }
            assertEquals(listOf(1 to false, 2 to false, 2 to true), requests)
            assertEquals(listOf("1", "2"), result.doubanHotMovies.map { it.doubanId })
            assertFalse(result.homeLoadMoreFailed)
        }
    }

    @Test
    fun liveRoomPaginationKeepsItsCategoryAndRetriesOnlyTheFailedPage() = runBlocking {
        val site = PlatformLiveSite("site", "Site", "")
        val parent = PlatformLiveParentCategory("parent", "Parent", "")
        val liveCategory = PlatformLiveCategory("category", "Category", parent.id, parent.name, "")
        val requests = mutableListOf<Int>()
        val live = object : PlatformLiveRepository by DefaultPlatformLiveRepository() {
            override suspend fun getCategoryTree(site: String) =
                PlatformLiveCategoryTree(listOf(parent), listOf(liveCategory))

            override suspend fun getRooms(site: String, categoryId: String, page: Int): PlatformLiveRoomsPage {
                requests += page
                if (requests.size == 2) throw IOException("Page failed")
                val room = PlatformLiveRoom("$page", site, "$page", "Room $page", "", "", 0, categoryId, "")
                return PlatformLiveRoomsPage(page, 2, listOf(room))
            }
        }

        withViewModel(platformLive = live) { vm ->
            vm.selectPlatformLiveSite(site)
            vm.await { it.platformLiveRooms.isNotEmpty() }
            vm.loadMorePlatformLiveRooms()

            val failed = vm.await { it.platformLiveLoadMoreFailed }
            assertEquals(PlatformLiveDestination.Rooms, failed.platformLiveDestination)
            assertEquals(liveCategory, failed.platformLiveSelectedCategory)
            assertNull(failed.platformLiveError)
            assertEquals(1, failed.platformLiveRoomPage)
            assertEquals(listOf("1"), failed.platformLiveRooms.map { it.roomId })
            vm.loadMorePlatformLiveRooms()

            val result = vm.await { it.platformLiveRoomPage == 2 }
            assertEquals(listOf(1, 2, 2), requests)
            assertEquals(listOf("1", "2"), result.platformLiveRooms.map { it.roomId })
            assertFalse(result.platformLiveLoadMoreFailed)
        }
    }

    @Test
    fun liveRoomSearchMatchesAnchorAndTitleAcrossPagesAndClearsInPlace() = runBlocking {
        val site = PlatformLiveSite("site", "Site", "")
        val parent = PlatformLiveParentCategory("parent", "Parent", "")
        val category = PlatformLiveCategory("arena", "Arena", parent.id, parent.name, "")
        val requests = mutableListOf<Int>()
        val live = object : PlatformLiveRepository by DefaultPlatformLiveRepository() {
            override suspend fun getCategoryTree(site: String) =
                PlatformLiveCategoryTree(listOf(parent), listOf(category))

            override suspend fun getRooms(site: String, categoryId: String, page: Int): PlatformLiveRoomsPage {
                requests += page
                assertEquals(category.id, categoryId)
                val anchor = if (page == 3) "VideoFox" else "Host $page"
                val title = if (page == 8) "Night FOX Show" else "Room $page"
                val room = PlatformLiveRoom("$page", site, "$page", title, anchor, "", 0, categoryId, "")
                return PlatformLiveRoomsPage(page, 8, listOf(room))
            }
        }

        withViewModel(platformLive = live) { vm ->
            vm.selectPlatformLiveSite(site)
            vm.await { !it.platformLiveLoading && it.platformLiveRooms.isNotEmpty() }
            vm.searchPlatformLiveRooms("  fox ")

            val firstBatch = vm.await { it.platformLiveRoomPage == 6 && !it.platformLiveLoadingMore }
            assertEquals("fox", firstBatch.platformLiveRoomQuery)
            assertEquals((1..6).toList(), requests)
            assertEquals(listOf("3"), firstBatch.visiblePlatformLiveRooms.map { it.id })
            vm.loadMorePlatformLiveRooms()

            val complete = vm.await { it.platformLiveRoomPage == 8 && !it.platformLiveLoadingMore }
            assertEquals(listOf("3", "8"), complete.visiblePlatformLiveRooms.map { it.id })
            vm.searchPlatformLiveRooms("")
            assertEquals((1..8).map(Int::toString), vm.state.value.visiblePlatformLiveRooms.map { it.id })
            assertEquals((1..8).toList(), requests)
        }
    }

    @Test
    fun bothLiveBrowsersRestoreTheCategoryAfterPlaybackAndFavorites() = runBlocking {
        val sites = listOf(PlatformLiveSite("first", "First", ""), PlatformLiveSite("second", "Second", ""))
        val empty = PlatformLiveParentCategory("empty", "Empty", "")
        val initial = PlatformLiveParentCategory("initial", "Initial", "")
        val another = PlatformLiveParentCategory("another", "Another", "")
        val start = PlatformLiveCategory("start", "Start", initial.id, initial.name, "")
        val firstChild = PlatformLiveCategory("child", "Child", another.id, another.name, "")
        val secondChild = PlatformLiveCategory("other-child", "Other child", another.id, another.name, "")
        val requests = mutableListOf<Pair<String, String>>()
        val live = object : PlatformLiveRepository by DefaultPlatformLiveRepository() {
            override suspend fun getSites() = sites

            override suspend fun getCategoryTree(site: String) =
                PlatformLiveCategoryTree(listOf(empty, initial, another), listOf(start, firstChild, secondChild))

            override suspend fun getRooms(site: String, categoryId: String, page: Int): PlatformLiveRoomsPage {
                requests += site to categoryId
                val room = PlatformLiveRoom("$site:$categoryId", site, "room", "Room", "Anchor", "", 0, categoryId, "")
                return PlatformLiveRoomsPage(page, page, listOf(room))
            }

            override suspend fun resolve(
                room: PlatformLiveRoom,
                forceRefresh: Boolean,
            ): ResolvedPlatformLiveStream = awaitCancellation()
        }

        for (theme in TvTheme.entries) {
            requests.clear()
            withViewModel(platformLive = live) { vm ->
                vm.await { !it.homeLoading && it.movies.isNotEmpty() }
                vm.updateTheme(theme)
                vm.openPlatformLive()
                val opened = vm.await {
                    it.platformLiveDestination == PlatformLiveDestination.Rooms && it.platformLiveRooms.isNotEmpty()
                }
                assertEquals(sites.first(), opened.platformLiveSelectedSite)
                assertEquals(initial, opened.platformLiveSelectedParentCategory)
                assertEquals(start, opened.platformLiveSelectedCategory)
                val openedRoom = opened.platformLiveRooms.single()
                vm.openPlatformLiveRoom(openedRoom)
                assertEquals(PlatformLiveDestination.Player, vm.state.value.platformLiveDestination)
                vm.goBack()
                val fromPlayer = vm.state.value
                assertEquals(PlatformLiveDestination.Rooms, fromPlayer.platformLiveDestination)
                assertEquals(openedRoom, fromPlayer.platformLiveRooms[fromPlayer.platformLiveRoomIndex])

                vm.selectPlatformLiveParentCategory(another)
                vm.await { it.platformLiveSelectedCategory == firstChild && !it.platformLiveLoading }
                vm.selectPlatformLiveCategory(secondChild)
                vm.await { it.platformLiveSelectedCategory == secondChild && !it.platformLiveLoading }
                vm.openPlatformLiveFavorites()
                assertEquals(PlatformLiveDestination.Favorites, vm.state.value.platformLiveDestination)
                vm.goBack()
                val restored = vm.await {
                    it.platformLiveDestination == PlatformLiveDestination.Rooms && it.platformLiveRooms.isNotEmpty()
                }
                assertEquals(another, restored.platformLiveSelectedParentCategory)
                assertEquals(secondChild, restored.platformLiveSelectedCategory)

                vm.selectPlatformLiveSite(sites.last())
                vm.await { it.platformLiveSelectedSite == sites.last() && it.platformLiveRooms.isNotEmpty() }
                vm.goBack()
                assertEquals(TvScreen.Home, vm.state.value.screen)
                vm.openPlatformLive()
                val reopened = vm.await { it.platformLiveDestination == PlatformLiveDestination.Rooms && !it.platformLiveLoading }
                assertEquals(sites.last(), reopened.platformLiveSelectedSite)
                assertEquals(start, reopened.platformLiveSelectedCategory)
                assertEquals(
                    listOf("first" to "start", "first" to "child", "first" to "other-child", "first" to "other-child",
                        "second" to "start", "second" to "start"),
                    requests,
                )
            }
        }
    }

    @Test
    fun onboardingRecommendsFastestWithoutSavingUntilConfirmedAndOnlyShowsOnce() = runBlocking {
        val fast = ApiLine("fast", "Fast", listOf("https://fast.test/"))
        val stored = Settings(AppSettings(homeApiLineId = apiLine.id))
        val repository = Movies(listOf(apiLine, fast)).apply {
            probe = { source ->
                if (source == apiLine.id) delay(70)
                catalog(1)
            }
        }
        withViewModel(movies = repository, settings = stored) { vm ->
            val completed = vm.await { it.homeSourcePicker?.tested == true }
            assertEquals(fast.id, completed.homeSourcePicker?.recommendation(completed.apiLines))
            assertEquals(apiLine.id, stored.value.homeApiLineId)
            vm.selectHomeSource(fast.id)
            vm.await { it.homeSourcePicker == null && it.preferredHomeApiLine == fast }
            withTimeout(2_000) { stored.saved.await() }
        }
        assertEquals(fast.id, stored.value.homeApiLineId)
        assertTrue(stored.value.homeSourcePromptHandled)
        withViewModel(movies = repository, settings = stored) { vm ->
            vm.await { it.homeItemCount > 0 }
            assertNull(vm.state.value.homeSourcePicker)
        }
    }

    @Test
    fun dismissingUpgradePickerCancelsTheScanAndRetainsPreviouslySelectedSource() = runBlocking {
        val old = ApiLine("old", "Previously selected", listOf("https://old.test/"))
        val stored = Settings(AppSettings(homeApiLineId = old.id))
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val repository = Movies(listOf(apiLine, old)).apply {
            probe = {
                started.complete(Unit)
                try {
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    cancelled.complete(Unit)
                }
            }
        }
        withViewModel(movies = repository, settings = stored) { vm ->
            withTimeout(2_000) { started.await() }
            vm.dismissHomeSourcePicker()
            withTimeout(2_000) { cancelled.await() }
            assertNull(vm.state.value.homeSourcePicker)
            assertEquals(old.id, vm.state.value.appSettings.homeApiLineId)
            withTimeout(2_000) { stored.saved.await() }
        }
        assertTrue(stored.value.homeSourcePromptHandled)
        assertEquals(old.id, stored.value.homeApiLineId)
    }

    @Test
    fun unsuccessfulSettingsScanDoesNotChangeTheSelectedSource() = runBlocking {
        val stored = Settings(AppSettings(homeSourcePromptHandled = true))
        val repository = Movies().apply { probe = { throw IOException("unavailable") } }
        withViewModel(movies = repository, settings = stored) { vm ->
            vm.await { it.homeItemCount > 0 }
            vm.openSettings()
            vm.openHomeSourcePicker()
            assertFalse(vm.state.value.homeSourcePicker?.onboarding ?: true)
            vm.startHomeSourceProbe()
            val completed = vm.await { it.homeSourcePicker?.tested == true }
            assertNull(completed.homeSourcePicker?.recommendation(completed.apiLines))
            vm.dismissHomeSourcePicker()
            assertEquals(TvScreen.Settings, vm.state.value.screen)
            assertEquals(apiLine.id, stored.value.homeApiLineId)
        }
    }

    @Test
    fun autoSwitchKeepsTheShowsSkipSettingsAndMapsTheSameEpisode() = runBlocking {
        val primary = playlist(apiLine.id)
        val backup = playlist("backup").copy(episodes = playlist("backup").episodes.reversed(), movieId = 42)
        val show = movie(sources = listOf(primary, backup)).copy(year = "2024")
        val repository = Movies().apply { detail = { _, _ -> flow { emit(MovieDetailUpdate(show, 2, 2)) } } }
        val stored = Settings(
            AppSettings(homeSourcePromptHandled = true, playbackAgentAutoSwitchEnabled = true),
        )
        withViewModel(movies = repository, settings = stored) { vm ->
            vm.await { it.appSettingsLoaded }
            vm.openDetail(show.id, show.apiLineId)
            vm.await { it.detailMovie != null }
            vm.openPlayer(0, 1)
            vm.updateMovieIntroSkipSeconds(30)
            vm.updateMovieOutroSkipSeconds(45)
            vm.consumeIntroStartRequest(vm.state.value.currentPlaybackKey())

            val decision = vm.switchToNextPlayableSource(setOf(0), 3_000L, true)
            assertTrue(decision.switched)
            val playing = vm.state.value
            assertEquals(1, playing.playerSourceIndex)
            assertEquals(4, playing.playerEpisodeIndex)
            assertEquals(3_000L, playing.playerStartPositionMs)
            assertFalse(playing.playerCanSkipIntro)
            val openedFromBackup = show.copy(id = 42, apiLineId = "backup").playbackSkipTitle()
            assertEquals(30, playing.appSettings.introSkipSeconds(openedFromBackup))
            assertEquals(45, playing.appSettings.outroSkipSeconds(openedFromBackup))
        }
    }

    @Test
    fun resumeWaitsForLateSourcesAndPreservesPositionAndHistoryIdentityWhilePaused() = runBlocking {
        val releaseBackup = CompletableDeferred<Unit>()
        val backup = playlist("backup").copy(episodes = playlist("backup").episodes.reversed(), movieId = 42)
        val repository = Movies().apply {
            resumeCandidates = {
                flow {
                    emit(movie(sources = listOf(playlist("resume"))))
                    releaseBackup.await()
                    emit(movie(42, listOf(backup)).copy(apiLineId = "backup"))
                }
            }
        }
        withViewModel(movies = repository) { vm ->
            vm.resumeHistory(history)
            vm.await { it.screen == TvScreen.Player }
            assertTrue(vm.reportHistoryPlaybackFailure(53_000L, null))
            assertFalse(vm.recoverHistoryPlayback())
            assertTrue(vm.state.value.historyResume?.searching == true)
            vm.updatePlayerPlayIntent(false)
            releaseBackup.complete(Unit)
            vm.await { it.historyResume?.searching == false }
            assertFalse(vm.recoverHistoryPlayback())
            vm.updatePlayerPlayIntent(true)
            assertTrue(vm.recoverHistoryPlayback())
            val playing = vm.state.value
            assertEquals(1, playing.playerSourceIndex)
            assertEquals(1, playing.playerEpisodeIndex)
            assertEquals(53_000L, playing.playerStartPositionMs)
            assertFalse(playing.playerCanSkipIntro)
            vm.savePlaybackProgress(54_000L, 100_000L)
            val recorded = vm.await { it.historyItems.firstOrNull()?.positionMs == 54_000L }.historyItems.single()
            assertEquals(history.movieId, recorded.movieId)
            assertEquals(history.apiLineId, recorded.apiLineId)
            assertEquals("backup", recorded.playedApiLineId)
            assertEquals(42, recorded.playedMovieId)
        }
    }

    @Test
    fun switchingEpisodeCancelsRecoveryAndLateSourceCannotMovePlayback() = runBlocking {
        val stopped = CompletableDeferred<Unit>()
        val repository = Movies().apply {
            resumeCandidates = {
                flow {
                    try {
                        emit(movie(sources = listOf(playlist("resume"))))
                        kotlinx.coroutines.awaitCancellation()
                    } finally {
                        stopped.complete(Unit)
                    }
                }
            }
        }
        withViewModel(movies = repository) { vm ->
            vm.resumeHistory(history)
            vm.await { it.screen == TvScreen.Player }
            assertTrue(vm.reportHistoryPlaybackFailure(50_000L, null))
            vm.syncPlayerEpisode(5)
            withTimeout(2_000) { stopped.await() }
            val current = vm.state.value
            assertNull(current.historyResume?.failurePositionMs)
            assertEquals(5, current.playerEpisodeIndex)
            assertFalse(vm.recoverHistoryPlayback())
        }
    }

    @Test
    fun experimentalAdSkipDefaultsOnAndPersistsSeparatelyFromAutoSwitch() = runBlocking {
        val settings = Settings(AppSettings(homeSourcePromptHandled = true, playbackAgentAutoSwitchEnabled = false))
        withViewModel(settings = settings) { vm ->
            val current = vm.await { it.homeItemCount > 0 }
            assertTrue(current.appSettings.experimentalAdSkipEnabled)
            assertFalse(current.appSettings.playbackAgentAutoSwitchEnabled)
            vm.updateExperimentalAdSkip(false)
            withTimeout(2_000) { settings.saved.await() }
            assertFalse(vm.state.value.appSettings.experimentalAdSkipEnabled)
            assertFalse(settings.value.experimentalAdSkipEnabled)
            assertFalse(settings.value.playbackAgentAutoSwitchEnabled)
        }
        withViewModel(settings = settings) { vm ->
            val current = vm.await { it.homeItemCount > 0 }
            assertFalse(current.appSettings.experimentalAdSkipEnabled)
        }
    }

    @Test
    fun customVodBufferTimesPersistSeparatelyFromAutoSwitch() = runBlocking {
        val settings = Settings(AppSettings(homeSourcePromptHandled = true, playbackAgentAutoSwitchEnabled = false))
        val custom = PlaybackBufferSettings(startupSeconds = 12, continuousSeconds = 20)
        withViewModel(settings = settings) { vm ->
            val current = vm.await { it.homeItemCount > 0 }
            assertEquals(PlaybackBufferSettings(10, 15), current.appSettings.playbackBufferSettings)
            vm.updatePlaybackBufferSettings(custom)
            withTimeout(2_000) { settings.saved.await() }
            assertEquals(custom, vm.state.value.appSettings.playbackBufferSettings)
            assertEquals(custom, settings.value.playbackBufferSettings)
            assertFalse(settings.value.playbackAgentAutoSwitchEnabled)
        }
        withViewModel(settings = settings) { vm ->
            val current = vm.await { it.homeItemCount > 0 }
            assertEquals(custom, current.appSettings.playbackBufferSettings)
        }
    }

    @Test
    fun exitingCancelsBackupLookupWhenAutoSwitchIsDisabled() = runBlocking {
        val stopped = CompletableDeferred<Unit>()
        val repository = Movies().apply {
            resumeCandidates = {
                flow {
                    try {
                        emit(movie(sources = listOf(playlist("resume"))))
                        kotlinx.coroutines.awaitCancellation()
                    } finally {
                        stopped.complete(Unit)
                    }
                }
            }
        }
        withViewModel(movies = repository) { vm ->
            vm.await { it.homeItemCount > 0 }
            vm.updatePlaybackAgentAutoSwitch(false)
            vm.resumeHistory(history)
            vm.await { it.screen == TvScreen.Player }
            assertFalse(vm.reportHistoryPlaybackFailure(50_000L, null))
            assertFalse(vm.recoverHistoryPlayback())
            assertTrue(vm.goBack())
            withTimeout(2_000) { stopped.await() }
            assertEquals(TvScreen.Detail, vm.state.value.screen)
            assertNull(vm.state.value.historyResume?.failurePositionMs)
        }
    }

    @Test
    fun exhaustedPlaybackRetryUsesTheSameHistoryAndLatestResumePosition() = runBlocking {
        val requests = mutableListOf<WatchHistoryItem>()
        val repository = Movies().apply {
            resumeCandidates = { item ->
                flow {
                    requests += item
                    emit(movie(sources = listOf(playlist("resume"))))
                }
            }
        }
        withViewModel(movies = repository) { vm ->
            vm.resumeHistory(history, TvScreen.History)
            vm.await { it.screen == TvScreen.Player && it.historyResume?.searching == false }
            assertTrue(vm.reportHistoryPlaybackFailure(55_000L, null))
            assertFalse(vm.recoverHistoryPlayback())
            vm.retryHistoryPlayback()
            val restarted = vm.await { it.screen == TvScreen.Player && it.playerStartPositionMs == 55_000L }
            assertEquals(listOf(history, history.copy(positionMs = 55_000L)), requests)
            assertEquals(TvScreen.History, restarted.detailReturnScreen)
            assertEquals(history.episodeIndex, restarted.playerEpisodeIndex)
        }
    }

    private suspend fun CoroutineScope.withViewModel(
        movies: Movies = Movies(),
        douban: DoubanHotRepository = Douban { _, _ -> throw IOException("Douban unavailable") },
        platformLive: PlatformLiveRepository = DefaultPlatformLiveRepository(),
        live: LiveRepository = DefaultLiveRepository(),
        liveLinePreferences: LiveLinePreferences = LiveLinePreferences.inMemory(),
        settings: Settings = Settings(AppSettings(homeSourcePromptHandled = true)),
        ai: AiRecommendationRepository = DefaultAiRecommendationRepository(),
        titleSuggestions: TitleSuggestionRepository = TitleSuggestionRepository { emptyList() },
        localTvFileReader: suspend (String) -> Pair<String, List<LiveChannel>> = { error("Unused test reader") },
        test: suspend (TvBoxViewModel) -> Unit,
    ) {
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        try {
            val vm = TvBoxViewModel(
                repository = movies,
                doubanHotRepository = douban,
                platformLiveRepository = platformLive,
                liveRepository = live,
                liveLinePreferences = liveLinePreferences,
                aiRecommendationRepository = ai,
                appSettingsRepository = settings,
                historyRepository = object : HistoryRepository {
                    override suspend fun getHistory() = listOf(history)
                    override suspend fun saveProgress(item: WatchHistoryItem) = listOf(item)
                    override suspend fun deleteItem(item: WatchHistoryItem) = emptyList<WatchHistoryItem>()
                    override suspend fun clearHistory() = emptyList<WatchHistoryItem>()
                },
                platformLiveFavoritesRepository = object : PlatformLiveFavoritesRepository {
                    override suspend fun getFavorites() = emptyList<PlatformLiveRoom>()
                    override suspend fun toggleFavorite(room: PlatformLiveRoom) = listOf(room)
                },
                localTvFileReader = localTvFileReader,
                phoneSearchHostProvider = { "127.0.0.1" },
                titleSuggestionRepository = titleSuggestions,
                scope = scope,
            )
            test(vm)
        } finally {
            scope.cancel()
        }
    }

    private suspend fun TvBoxViewModel.await(predicate: (TvBoxUiState) -> Boolean): TvBoxUiState =
        withTimeout(2_000L) { state.first { predicate(it) } }

    private suspend fun phoneInputRequest(url: String, body: String? = null): Pair<Int, String> =
        withContext(Dispatchers.IO) {
            val connection = URI(url).toURL().openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 2_000
                connection.readTimeout = 2_000
                if (body != null) {
                    connection.requestMethod = "POST"
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val code = connection.responseCode
                val stream = if (code >= 400) connection.errorStream else connection.inputStream
                code to stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            } finally {
                connection.disconnect()
            }
        }

    private class Douban(private val load: suspend (Int, Boolean) -> PagedDoubanHotMovies) : DoubanHotRepository {
        override suspend fun getRecentHot(page: Int, forceRefresh: Boolean, category: DoubanHotCategory) =
            load(page, forceRefresh)
    }

    private class Settings(var value: AppSettings) : AppSettingsRepository {
        val saved = CompletableDeferred<Unit>()
        override suspend fun getSettings() = value
        override suspend fun saveSettings(settings: AppSettings): AppSettings {
            value = settings
            saved.complete(Unit)
            return value
        }
    }

    private class Movies(private val defaultLines: List<ApiLine> = listOf(apiLine)) : MovieRepository {
        private var defaultsEnabled = true
        private var customLines = emptyList<ApiLine>()
        override val apiLines: List<ApiLine>
            get() = (if (defaultsEnabled) defaultLines else emptyList()) + customLines
        var catalog: suspend (Int) -> PagedMovies =
            { page -> PagedMovies(page, 1, 1, apiLine, listOf(category), listOf(movie())) }
        var filteredCatalog: (suspend (Int, List<Int>, HomeCatalogFilters) -> PagedMovies)? = null
        var cachedHomePage: PagedMovies? = null
        var probe: suspend (String) -> PagedMovies = { catalog(1) }
        var resumeCandidates: ((WatchHistoryItem) -> Flow<Movie>)? = null
        var detail: (String, Int) -> Flow<MovieDetailUpdate> = { _, _ -> emptyFlow() }
        var resume: suspend (String, Int) -> Movie? = { _, _ -> null }
        var search: (String, Boolean) -> Flow<MultiSourceSearchUpdate> = { _, _ -> emptyFlow() }
        var keywordLookup: (suspend (Int) -> PagedMovies)? = null

        override fun updateCustomApiLines(customApiLines: List<ApiLine>) {
            customLines = customApiLines
        }
        override fun setDefaultApiLinesEnabled(enabled: Boolean) {
            defaultsEnabled = enabled
        }
        override suspend fun getCategories(apiLineId: String) = listOf(category)
        override suspend fun getCachedHomePage(apiLineId: String, previewTypeIds: List<Int>?) =
            cachedHomePage?.takeIf { it.apiLine.id == apiLineId && previewTypeIds == null }
        override suspend fun getMovies(apiLineId: String, page: Int, typeId: Int?, keyword: String?) =
            if (!keyword.isNullOrBlank()) keywordLookup?.invoke(page) ?: catalog(page) else catalog(page)
        override suspend fun getMoviesByTypeIds(
            apiLineId: String,
            page: Int,
            typeIds: List<Int>,
            filters: HomeCatalogFilters,
        ): PagedMovies = filteredCatalog?.invoke(page, typeIds, filters) ?: catalog(page)
        override suspend fun getDetail(apiLineId: String, id: Int): Movie? = null
        override suspend fun getResumeDetail(apiLineId: String, id: Int) = resume(apiLineId, id)
        override suspend fun probeHomeCatalog(apiLineId: String) = probe(apiLineId)
        override fun findResumeSources(item: WatchHistoryItem) =
            resumeCandidates?.invoke(item) ?: super.findResumeSources(item)
        override fun getDetailProgressively(apiLineId: String, id: Int) = detail(apiLineId, id)
        override fun searchProgressively(apiLineId: String, page: Int, keyword: String, retryUnavailableSources: Boolean) =
            search(keyword, retryUnavailableSources)
    }

    private companion object {
        val apiLine = ApiLine("liangzi", "Primary", listOf("https://test.invalid/"))
        val category = Category(1, 0, "TV")

        fun playlist(id: String) = PlaySource(
            name = id,
            episodes = (1..6).map { PlayEpisode("Episode $it", "https://test.invalid/$id/$it") },
            lineId = id,
        )

        fun movie(id: Int = 7, sources: List<PlaySource> = listOf(playlist("primary"))) = Movie(
            id = id,
            apiLineId = apiLine.id,
            apiLineName = apiLine.name,
            name = "Show $id",
            typeId = category.id,
            typeName = category.name,
            posterUrl = "",
            remarks = "",
            year = "",
            area = "",
            language = "",
            actor = "",
            director = "",
            duration = "",
            description = "",
            playSources = sources,
        )

        val history = WatchHistoryItem(
            movieId = 7, apiLineId = apiLine.id, apiLineName = apiLine.name, movieName = "Show 7",
            posterUrl = "", typeName = category.name, remarks = "", sourceIndex = 0, sourceName = "resume",
            episodeIndex = 4, episodeTitle = "Episode 5", episodeUrl = "https://test.invalid/resume/5",
            positionMs = 50_000L, durationMs = 100_000L, updatedAtEpochMs = 1L,
        )
    }
}
