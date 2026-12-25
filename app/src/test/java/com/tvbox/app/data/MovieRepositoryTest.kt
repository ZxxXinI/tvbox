package com.tvbox.app.data

import com.tvbox.app.domain.ApiLine
import com.tvbox.app.domain.Category
import com.tvbox.app.domain.HomeCatalogFilters
import com.tvbox.app.domain.WatchHistoryItem
import com.tvbox.app.domain.resumeEpisodeIndex
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MovieRepositoryTest {
    @Test
    fun movieListsSearchesAndCategoriesReuseResultsUntilTheirLongCacheExpires() = runBlocking {
        val source = line("primary")
        val requests = AtomicInteger()
        var now = 1_000L
        val repo = DefaultMovieRepository(
            builtInApiLines = listOf(source),
            apiFactory = {
                fakeApi { _, _, _, _, _, _ ->
                    requests.incrementAndGet()
                    response(vod(1, "影片")).copy(categories = listOf(CategoryDto(typeId = 21, typeName = "电影")))
                }
            },
            nowMs = { now },
            cacheRandom = Random(12),
        )
        suspend fun load() {
            repo.getCategories(source.id)
            repo.getMovies(source.id, page = 1, typeId = 1)
            assertEquals("影片", repo.searchProgressively(source.id, 1, "影片").toList().last().movies.single().name)
        }

        load()
        now += 20 * 60 * 60_000L + 2 * 60_000L
        load()
        assertEquals(3, requests.get())
        repo.searchProgressively(source.id, 1, "影片", retryUnavailableSources = true).toList()
        assertEquals(4, requests.get())

        now += 29 * 60_000L
        load()
        assertEquals(6, requests.get())
    }

    @Test
    fun homeFirstPageAndImmersivePreviewSurviveRestartWithoutStoringPlaybackUrls() = runBlocking {
        val source = line("home")
        val other = line("probe")
        val started = 500L
        var now = started
        var disk: String? = null
        var movieName = "上次成功的影片"
        var empty = false
        fun newRepository(homeSource: ApiLine = source) = DefaultMovieRepository(
            builtInApiLines = listOf(homeSource, other),
            apiFactory = {
                fakeApi { _, _, _, _, _, _ ->
                    if (empty) response() else response(vod(1, movieName, sourceName = "m3u8", episodeUrl = "https://cdn.test/old.m3u8"))
                }
            },
            nowMs = { now },
            homePageCache = HomePageCache(read = { disk }, write = { disk = it; true }),
            cacheRandom = Random(22),
        )
        val original = newRepository()
        original.getHomeCatalogMovies(source.id, 1)
        original.getHomePreview(source.id, listOf(10, 11))
        original.probeHomeCatalog(other.id)
        assertTrue(checkNotNull(disk).contains("上次成功的影片"))
        assertFalse(checkNotNull(disk).contains("old.m3u8"))
        val expiries = Json.parseToJsonElement(checkNotNull(disk)).jsonObject.values.map {
            it.jsonObject.getValue("expiresAtMs").jsonPrimitive.content.toLong()
        }
        assertEquals(2, expiries.size)
        assertTrue(expiries.all { it - started in (20 * 60 + 3) * 60_000L..(20 * 60 + 30) * 60_000L })

        val restored = newRepository()
        assertEquals(movieName, restored.getCachedHomePage(source.id)?.movies?.single()?.name)
        assertEquals(movieName, restored.getCachedHomePage(source.id, listOf(10, 11))?.movies?.single()?.name)
        assertNull(restored.getCachedHomePage(other.id))
        assertNull(newRepository(source.copy(baseUrls = listOf("https://changed.test/"))).getCachedHomePage(source.id))

        empty = true
        assertTrue(restored.refreshHomeCatalog(source.id).movies.isEmpty())
        assertEquals(movieName, restored.getCachedHomePage(source.id)?.movies?.single()?.name)
        now = expiries.max()
        assertNull(newRepository().getCachedHomePage(source.id))
        assertNull(newRepository().getCachedHomePage(source.id, listOf(10, 11)))
    }

    @Test
    fun longLivedDetailShowsMetadataBeforeRefreshingItsPlaybackAddresses() = runBlocking {
        val source = line("primary")
        var now = 1_000L
        val requests = AtomicInteger()
        val repo = DefaultMovieRepository(
            builtInApiLines = listOf(source),
            apiFactory = {
                fakeApi { _, _, _, _, _, _ ->
                    val version = requests.incrementAndGet()
                    response(vod(1, "影片 $version", sourceName = "m3u8", episodeUrl = "https://cdn.test/$version.m3u8"))
                }
            },
            nowMs = { now },
        )

        repo.getDetailProgressively(source.id, 1).toList()
        now += 19 * 60 * 60_000L
        val updates = repo.getDetailProgressively(source.id, 1).toList()
        assertEquals(2, updates.size)
        assertTrue(updates.first().cachedPreview)
        assertEquals("影片 1", updates.first().movie.name)
        assertTrue(updates.first().movie.playSources.isEmpty())
        assertFalse(updates.last().cachedPreview)
        assertEquals("https://cdn.test/2.m3u8", updates.last().movie.playSources.single().episodes.single().url)
        assertEquals(2, requests.get())

        now += (20 * 60 + 31) * 60_000L
        assertFalse(repo.getDetailProgressively(source.id, 1).toList().single().cachedPreview)
        assertEquals(3, requests.get())
    }

    @Test
    fun homeCatalogCombinesTypeAreaYearAndGenreAndKeepsThemOnNextPage() = runBlocking {
        val source = ApiLine("filtered", "筛选源", listOf("https://api.ffzyapi.com/api.php/provide/vod/"))
        val filters = HomeCatalogFilters(area = "香港", year = 2025, genre = "喜剧")
        val calls = mutableListOf<Triple<Int?, Int?, HomeCatalogFilters>>()
        val api = fakeApi(onFilters = { page, type, selection -> calls += Triple(page, type, selection) }) {
                _, page, _, _, _, _ ->
            response(vod(requireNotNull(page), "香港喜剧", year = "2025").copy(vodArea = "中国香港", vodClass = "喜剧,爱情"))
        }
        val repo = repository(listOf(source), mapOf(source.baseUrls.single() to api))

        repo.getMoviesByTypeIds(source.id, page = 1, typeIds = listOf(7))
        val first = repo.getMoviesByTypeIds(source.id, page = 1, typeIds = listOf(7), filters = filters)
        val second = repo.getMoviesByTypeIds(source.id, page = 2, typeIds = listOf(7), filters = filters)
        repo.getMoviesByTypeIds(source.id, page = 1, typeIds = listOf(7), filters = filters)

        assertEquals(listOf("喜剧", "爱情"), first.movies.single().genres)
        assertEquals(2, second.movies.single().id)
        assertEquals(listOf(Triple(1, 7, HomeCatalogFilters()), Triple(1, 7, filters), Triple(2, 7, filters)), calls)
    }

    @Test
    fun homeCatalogRejectsUnverifiedFallbacksAndResponsesIgnoringTheFilter() = runBlocking {
        val supported = ApiLine("supported", "支持年份", listOf("https://360zy.com/api.php/provide/vod/"))
        val withUnknownFallback = supported.copy(id = "mixed", baseUrls = supported.baseUrls + "https://unknown.test/")
        val api = fakeApi { _, _, _, _, _, _ -> response(vod(1, "未筛选", year = "2026")) }
        val repo = repository(listOf(supported, withUnknownFallback), mapOf(supported.baseUrls.single() to api))
        val filters = HomeCatalogFilters(year = 2025)

        val unsupported = runCatching { repo.getMoviesByTypeIds(withUnknownFallback.id, 1, listOf(7), filters) }
        assertTrue(unsupported.exceptionOrNull()?.message.orEmpty().contains("不支持"))
        val ignored = runCatching { repo.getMoviesByTypeIds(supported.id, 1, listOf(7), filters) }
        assertTrue(ignored.exceptionOrNull()?.message.orEmpty().contains("不符"))
    }

    @Test
    fun searchCountsEmptyResponsesAsSuccessfulAndRetriesSourcesInCooldown() = runBlocking {
        val primary = line("primary")
        val backup = line("backup")
        var backupOffline = true
        val repo = repository(listOf(primary, backup), mapOf(
            primary.baseUrls.single() to fakeApi { _, _, _, _, _, _ -> response() },
            backup.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                if (backupOffline) throw IOException("Offline")
                response(vod(2, "恢复的结果"))
            },
        ))

        val firstSearch = repo.searchProgressively(primary.id, 1, "影片").toList().last()
        assertEquals(2, firstSearch.completedSources)
        assertEquals(1, firstSearch.successfulSources)
        assertTrue(firstSearch.movies.isEmpty())

        backupOffline = false
        val regularSearch = repo.searchProgressively(primary.id, 1, "影片").toList().last()
        assertEquals(1, regularSearch.totalSources)
        val retry = repo.searchProgressively(primary.id, 1, "影片", retryUnavailableSources = true).toList().last()
        assertEquals(2, retry.successfulSources)
        assertEquals("恢复的结果", retry.movies.single().name)
    }

    @Test
    fun homeCatalogKeepsWorkingPreferredSource() = runBlocking {
        val preferred = line("liangzi")
        val backup = line("backup")
        val repo = repository(listOf(preferred, backup), mapOf(
            preferred.baseUrls.single() to fakeApi { _, page, typeId, _, _, _ ->
                assertEquals(1, page)
                assertEquals(13, typeId)
                response(vod(1, "首选影片"))
            },
            backup.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                throw AssertionError("Working preferred source should be sufficient")
            },
        ))

        val result = repo.loadAvailableHomeCatalog(preferred.id)

        assertEquals(preferred.id, result?.apiLine?.id)
        assertEquals("首选影片", result?.movies?.single()?.name)
    }

    @Test
    fun homeCatalogUsesNextSourceAndPaginatesWithItsOwnQuery() = runBlocking {
        val earlier = line("earlier")
        val preferred = line("liangzi")
        val backup = line("backup")
        val requests = mutableListOf<String>()
        val repo = repository(listOf(earlier, preferred, backup), mapOf(
            earlier.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                throw AssertionError("Fallback should start at the source after the preferred one")
            },
            preferred.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                requests += preferred.id
                throw IOException("Offline")
            },
            backup.baseUrls.single() to fakeApi { _, page, typeId, _, _, _ ->
                assertNull(typeId)
                requests += "${backup.id}:$page"
                response(vod(page ?: 0, "备用影片 $page")).copy(
                    categories = listOf(CategoryDto(typeId = 21, typeName = "电影")),
                )
            },
        ))

        val firstPage = checkNotNull(repo.loadAvailableHomeCatalog(preferred.id))
        val secondPage = repo.getHomeCatalogMovies(firstPage.apiLine.id, page = 2)

        assertEquals(listOf("liangzi", "backup:1", "backup:2"), requests)
        assertEquals(listOf(Category(id = 21, parentId = 0, name = "电影")), firstPage.categories)
        assertEquals(backup.id, firstPage.movies.single().apiLineId)
        assertEquals(backup.id, secondPage.movies.single().apiLineId)
    }

    @Test
    fun homeCatalogSkipsTimeoutAndEmptyResultThenWrapsAround() = runBlocking {
        val working = line("working")
        val preferred = line("slow")
        val empty = line("empty")
        val requests = mutableListOf<String>()
        val repo = repository(listOf(working, preferred, empty), mapOf(
            working.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                requests += working.id
                response(vod(1, "可用影片"))
            },
            preferred.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                requests += preferred.id
                awaitCancellation()
            },
            empty.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                requests += empty.id
                response()
            },
        ))

        val result = repo.loadAvailableHomeCatalog(preferred.id, sourceTimeoutMs = 300)

        assertEquals(listOf("slow", "empty", "working"), requests)
        assertEquals(working.id, result?.apiLine?.id)
    }

    @Test
    fun homeCatalogReportsExhaustionAndCanRetryPreferredSource() = runBlocking {
        val preferred = line("preferred")
        val backup = line("backup")
        val requests = mutableListOf<String>()
        var preferredOffline = true
        val repo = repository(listOf(preferred), mapOf(
            preferred.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                requests += preferred.id
                if (preferredOffline) response() else response(vod(1, "恢复的影片"))
            },
            backup.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                requests += backup.id
                throw IOException("Offline")
            },
        ))
        repo.updateCustomApiLines(listOf(backup))

        assertNull(repo.loadAvailableHomeCatalog(preferred.id))
        assertEquals(listOf("preferred", "backup"), requests)

        preferredOffline = false
        assertEquals(preferred.id, repo.loadAvailableHomeCatalog(preferred.id)?.apiLine?.id)
        assertEquals(listOf("preferred", "backup", "preferred"), requests)
    }

    @Test
    fun cancellingHomeCatalogStopsBeforeTryingAnotherSource() = runBlocking {
        val preferred = line("preferred")
        val backup = line("backup")
        val started = CompletableDeferred<Unit>()
        val repo = repository(listOf(preferred, backup), mapOf(
            preferred.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                started.complete(Unit)
                awaitCancellation()
            },
            backup.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                throw AssertionError("Cancelled request must not continue to another source")
            },
        ))
        val request = launch { repo.loadAvailableHomeCatalog(preferred.id) }

        withTimeout(1_500) { started.await() }
        request.cancelAndJoin()
        assertTrue(request.isCancelled)
    }

    @Test
    fun resumeOnlyRequestsOriginalSourceWithoutWaitingForSlowAlternatives() = runBlocking {
        val primary = line("primary")
        val backup = line("backup")
        var backupRequests = 0
        val repo = repository(listOf(primary, backup), mapOf(
            primary.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                response(vod(1, "续播测试", sourceName = "m3u8", episodeUrl = "https://primary.test/play.m3u8"))
            },
            backup.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                backupRequests++
                delay(60_000)
                response()
            },
        ))
        val movie = withTimeout(1_500) { repo.getResumeDetail("primary", 1) }
        assertEquals("续播测试", movie?.name)
        assertEquals(0, backupRequests)
    }

    @Test
    fun slowAlternativeTimeoutDoesNotCancelSuccessfulPrimaryDetail() = runBlocking {
        val primary = line("primary")
        val backup = line("backup")
        val repo = repository(listOf(primary, backup), mapOf(
            primary.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                response(vod(1, "慢源测试", sourceName = "m3u8", episodeUrl = "https://primary.test/play.m3u8"))
            },
            backup.baseUrls.single() to fakeApi { _, _, _, _, _, _ -> delay(60_000); response() },
        ))
        val updates = withTimeout(7_000) { repo.getDetailProgressively("primary", 1).toList() }
        assertEquals(2, updates.last().completedSources)
        assertEquals("慢源测试", updates.last().movie.name)
        assertEquals(1, updates.last().movie.playSources.size)
    }

    @Test
    fun callerCancellationStillCancelsSourceWork() = runBlocking {
        val primary = line("primary")
        val repo = repository(listOf(primary), mapOf(
            primary.baseUrls.single() to fakeApi { _, _, _, _, _, _ -> delay(60_000); response() },
        ))
        var cancelled = false
        try { withTimeout(50) { repo.getResumeDetail("primary", 1) } }
        catch (_: CancellationException) { cancelled = true }
        assertTrue(cancelled)
    }

    @Test
    fun progressiveSearchDeduplicatesMoviesAndKeepsPrimarySourceFirst() = runBlocking {
        val primary = line("primary")
        val backup = line("backup")
        val slow = line("slow")
        val repository = repository(
            lines = listOf(primary, backup, slow),
            apiByBaseUrl = mapOf(
                primary.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                    response(
                        vod(id = 1, name = "同名影片", year = "2026"),
                        vod(id = 2, name = "主来源独有", year = "2026"),
                    )
                },
                backup.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                    response(
                        vod(id = 3, name = "同名影片", year = "2026"),
                        vod(id = 4, name = "备用来源独有", year = "2025"),
                    )
                },
                slow.baseUrls.single() to fakeApi { _, _, _, _, _, _ -> response() },
            ),
        )

        val updates = repository.searchProgressively("primary", page = 1, keyword = "影片").toList()
        val finalUpdate = updates.last()

        assertEquals(3, finalUpdate.completedSources)
        assertEquals(3, finalUpdate.totalSources)
        assertEquals(3, finalUpdate.movies.size)
        assertEquals("primary", finalUpdate.movies.first().apiLineId)
        assertEquals(
            setOf("同名影片", "主来源独有", "备用来源独有"),
            finalUpdate.movies.map { it.name }.toSet(),
        )
    }

    @Test
    fun repeatedMovieRequestUsesMemoryCache() = runBlocking {
        val primary = line("primary")
        var requestCount = 0
        val repository = repository(
            lines = listOf(primary),
            apiByBaseUrl = mapOf(
                primary.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                    requestCount += 1
                    response(vod(id = 1, name = "缓存影片"))
                },
            ),
        )

        repository.getMovies("primary", page = 1, keyword = "缓存影片")
        repository.getMovies("primary", page = 1, keyword = "缓存影片")

        assertEquals(1, requestCount)
    }

    @Test
    fun repeatedCategoryRequestUsesMemoryCache() = runBlocking {
        val primary = line("primary")
        var requestCount = 0
        val repository = repository(
            lines = listOf(primary),
            apiByBaseUrl = mapOf(
                primary.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                    requestCount += 1
                    response()
                },
            ),
        )

        repository.getCategories("primary")
        repository.getCategories("primary")

        assertEquals(1, requestCount)
    }

    @Test
    fun progressiveSearchLimitsConcurrentSourceRequestsToThree() = runBlocking {
        val activeRequests = AtomicInteger(0)
        val maximumConcurrentRequests = AtomicInteger(0)
        val lines = (1..5).map { line("source-$it") }
        val apiByBaseUrl = lines.associate { line ->
            line.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                val active = activeRequests.incrementAndGet()
                maximumConcurrentRequests.updateAndGet { current -> maxOf(current, active) }
                try {
                    delay(40)
                    response()
                } finally {
                    activeRequests.decrementAndGet()
                }
            }
        }
        val repository = repository(lines, apiByBaseUrl)

        repository.searchProgressively("source-1", page = 1, keyword = "并发").toList()

        assertTrue(maximumConcurrentRequests.get() in 2..3)
    }

    @Test
    fun progressiveDetailEmitsPrimaryBeforeAlternativeSourcesFinish() = runBlocking {
        val primary = line("primary")
        val backup = line("backup")
        val extra = line("extra")
        val repository = repository(
            lines = listOf(primary, backup, extra),
            apiByBaseUrl = mapOf(
                primary.baseUrls.single() to fakeApi { _, _, _, _, _, ids ->
                    if (ids == "1") {
                        response(vod(id = 1, name = "测试电影", sourceName = "m3u8", episodeUrl = "https://primary.test/1.m3u8"))
                    } else {
                        response()
                    }
                },
                backup.baseUrls.single() to fakeApi { _, _, _, keyword, _, ids ->
                    when {
                        ids == "2" -> response(vod(id = 2, name = "测试电影", sourceName = "m3u8", episodeUrl = "https://backup.test/1.m3u8"))
                        keyword == "测试电影" -> response(vod(id = 2, name = "测试电影"))
                        else -> response()
                    }
                },
                extra.baseUrls.single() to fakeApi { _, _, _, keyword, _, ids ->
                    when {
                        ids == "3" -> response(vod(id = 3, name = "测试电影", sourceName = "m3u8", episodeUrl = "https://extra.test/1.m3u8"))
                        keyword == "测试电影" -> response(vod(id = 3, name = "测试电影"))
                        else -> response()
                    }
                },
            ),
        )

        val updates = repository.getDetailProgressively("primary", id = 1).toList()

        assertEquals(1, updates.first().movie.playSources.size)
        assertEquals(1, updates.first().completedSources)
        assertEquals(3, updates.last().completedSources)
        assertEquals(listOf("primary", "backup", "extra"), updates.last().movie.playSources.map { it.lineId })
    }

    @Test
    fun scanBypassesCachedHomePageAndKeepsDistinctFailureStatuses() = runBlocking {
        val cached = line("liangzi")
        val empty = line("empty")
        val slow = line("slow")
        val failed = line("failed")
        val lines = listOf(cached, empty, slow, failed)
        val calls = AtomicInteger()
        val repo = repository(lines, mapOf(
            cached.baseUrls.single() to fakeApi { _, page, typeId, _, _, _ ->
                assertEquals(1, page)
                assertEquals(13, typeId)
                response(vod(calls.incrementAndGet(), "首页数据"))
            },
            empty.baseUrls.single() to fakeApi { _, _, _, _, _, _ -> response() },
            slow.baseUrls.single() to fakeApi { _, _, _, _, _, _ -> delay(1_000); response() },
            failed.baseUrls.single() to fakeApi { _, _, _, _, _, _ -> throw IOException("unavailable") },
        ))
        assertEquals(1, repo.getHomeCatalogMovies(cached.id, 1).movies.single().id)
        val statuses = repo.probeHomeSources(lines, sourceTimeoutMs = 120).toList().associateBy { it.apiLineId }
        assertEquals(HomeSourceProbeStatus.Available, statuses[cached.id]?.status)
        assertEquals(HomeSourceProbeStatus.Empty, statuses[empty.id]?.status)
        assertEquals(HomeSourceProbeStatus.Timeout, statuses[slow.id]?.status)
        assertEquals(HomeSourceProbeStatus.Failed, statuses[failed.id]?.status)
        assertEquals(2, repo.getHomeCatalogMovies(cached.id, 1).movies.single().id)
    }

    @Test
    fun scanLimitsRequestsToSixAndStopsActiveRequestsOnCancellation() = runBlocking {
        val lines = (1..12).map { line("latency-$it") }
        val active = AtomicInteger()
        val started = AtomicInteger()
        val saturated = CompletableDeferred<Unit>()
        val repo = repository(lines, lines.associate { source ->
            source.baseUrls.single() to fakeApi { _, _, _, _, _, _ ->
                active.incrementAndGet()
                if (started.incrementAndGet() == 6) saturated.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    active.decrementAndGet()
                }
            }
        })
        val scan = launch { repo.probeHomeSources(lines).toList() }
        withTimeout(2_000) { saturated.await() }
        assertEquals(6, active.get())
        scan.cancelAndJoin()
        assertEquals(0, active.get())
        assertEquals(6, started.get())
    }

    @Test
    fun resumeFindsExactMovieAcrossSourcesWhenOriginalFailsAndRejectsOtherYearsAndMissingEpisodes() = runBlocking {
        val original = line("primary")
        val wrongYear = line("other-year")
        val missing = line("missing")
        val backup = line("backup")
        val item = resumeRecord()
        val repo = repository(listOf(original, wrongYear, missing, backup), mapOf(
            original.baseUrls.single() to fakeApi { _, _, _, _, _, _ -> throw IOException("unavailable") },
            wrongYear.baseUrls.single() to fakeApi { _, _, _, _, _, _ -> response(vod(2, item.movieName, year = "2023")) },
            missing.baseUrls.single() to fakeApi { _, _, _, _, _, ids ->
                response(vod(3, item.movieName, sourceName = "m3u8",
                    episodeUrl = if (ids == "3") "https://missing.test/1" else ""))
            },
            backup.baseUrls.single() to fakeApi { _, _, _, _, _, ids ->
                response(vod(8, item.movieName, sourceName = "m3u8").let {
                    if (ids == "8") it.copy(vodPlayUrl = "EP 03\$https://backup.test/3") else it
                })
            },
        ))
        val result = repo.findResumeSources(item).toList().single()
        assertEquals("backup", result.apiLineId)
        val playlist = result.playSources.single()
        assertEquals(8, playlist.movieId)
        assertEquals(0, playlist.resumeEpisodeIndex(item))
    }

    @Test
    fun resumeTriesTheActualLastPlayedMovieIdBeforeTheOriginalInterface() = runBlocking {
        val original = line("primary")
        val actual = line("actual")
        val calls = mutableListOf<Pair<String, String?>>()
        val item = resumeRecord().copy(playedApiLineId = actual.id, playedMovieId = 17)
        val repo = repository(listOf(original, actual), mapOf(
            actual.baseUrls.single() to fakeApi { _, _, _, _, _, ids ->
                calls += actual.id to ids
                response(vod(17, item.movieName, sourceName = "m3u8")
                    .copy(vodPlayUrl = "第03集\$https://actual.test/3"))
            },
            original.baseUrls.single() to fakeApi { _, _, _, _, _, ids ->
                calls += original.id to ids
                response()
            },
        ))
        assertEquals("actual", repo.findResumeSources(item).toList().first().apiLineId)
        assertEquals(actual.id to "17", calls.first())
    }

    private fun resumeRecord() = WatchHistoryItem(
        movieId = 1, apiLineId = "primary", apiLineName = "Primary",
        movieName = "续播剧集", posterUrl = "", typeName = "", remarks = "",
        sourceIndex = 0, sourceName = "m3u8", episodeIndex = 2, episodeTitle = "第03集",
        episodeUrl = "https://primary.test/3", positionMs = 5_000, durationMs = 10_000,
        updatedAtEpochMs = 1, movieYear = "2026",
    )

    @Test
    fun disablingDefaultsRemovesThemFromSearchAndResumeUntilReenabled() = runBlocking {
        val builtIn = line("built_in")
        val user = line("user_only")
        val item = resumeRecord().copy(apiLineId = builtIn.id, apiLineName = builtIn.name)
        val searched = ConcurrentLinkedQueue<String>()
        val repo = repository(listOf(builtIn), mapOf(
            builtIn.baseUrls.single() to fakeApi { _, _, _, keyword, _, _ ->
                if (keyword == null) response(vod(1, "默认影片"))
                else {
                    searched += "default"
                    response(vod(2, "默认结果"))
                }
            },
            user.baseUrls.single() to fakeApi { _, _, _, keyword, _, _ ->
                if (keyword == null) response(vod(3, "用户影片"))
                else {
                    searched += "custom"
                    response(vod(4, "用户结果"))
                }
            },
        ))
        repo.updateCustomApiLines(listOf(user))
        repo.setDefaultApiLinesEnabled(false)
        assertEquals(listOf(user), repo.apiLines)
        assertEquals("用户影片", repo.probeHomeCatalog(user.id).movies.single().name)
        assertTrue(runCatching { repo.getMovies(builtIn.id, 1) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals("用户结果", repo.searchProgressively(user.id, 1, "影片", false).last().movies.single().name)
        assertEquals(listOf("custom"), searched.toList())
        assertTrue(repo.findResumeSources(item).toList().isEmpty())
        repo.setDefaultApiLinesEnabled(true)
        assertEquals(listOf(builtIn, user), repo.apiLines)
        assertEquals("默认结果", repo.searchProgressively(builtIn.id, 1, "影片", false).last().movies.first().name)
        assertEquals("默认影片", repo.probeHomeCatalog(builtIn.id).movies.single().name)
    }

    @Test
    fun replacingDefaultsKeepsCustomSourcesAndDoesNotReuseOldCatalogCache() = runBlocking {
        val old = line("primary")
        val fresh = old.copy(baseUrls = listOf("https://replacement.test/api/"))
        val user = line("custom_keep")
        val repo = repository(listOf(old), mapOf(
            old.baseUrls.single() to fakeApi { _, _, _, _, _, _ -> response(vod(1, "Old movie")) },
            fresh.baseUrls.single() to fakeApi { _, _, _, _, _, _ -> response(vod(2, "New movie")) },
            user.baseUrls.single() to fakeApi { _, _, _, _, _, _ -> response(vod(3, "Custom movie")) },
        ))
        repo.updateCustomApiLines(listOf(user))
        assertEquals(1, repo.getHomeCatalogMovies(old.id, 1).movies.single().id)
        repo.replaceDefaultApiLines(listOf(fresh))
        assertEquals(listOf(fresh, user), repo.apiLines)
        assertEquals(2, repo.getHomeCatalogMovies(old.id, 1).movies.single().id)
        assertEquals(3, repo.getHomeCatalogMovies(user.id, 1).movies.single().id)
    }

    private fun repository(
        lines: List<ApiLine>,
        apiByBaseUrl: Map<String, MacCmsApi>,
    ): DefaultMovieRepository {
        return DefaultMovieRepository(
            builtInApiLines = lines,
            apiFactory = { baseUrl -> checkNotNull(apiByBaseUrl[baseUrl]) },
            nowMs = { 1_000L },
        )
    }

    private fun line(id: String): ApiLine {
        return ApiLine(
            id = id,
            name = id,
            baseUrls = listOf("https://$id.test/api.php/provide/vod/"),
        )
    }

    private fun fakeApi(
        onFilters: (Int?, Int?, HomeCatalogFilters) -> Unit = { _, _, _ -> },
        handler: suspend (
            action: String,
            page: Int?,
            typeId: Int?,
            keyword: String?,
            hours: Int?,
            ids: String?,
        ) -> MacCmsResponse,
    ): MacCmsApi {
        return object : MacCmsApi {
            override suspend fun getVod(
                action: String,
                page: Int?,
                typeId: Int?,
                keyword: String?,
                hours: Int?,
                ids: String?,
                area: String?,
                year: Int?,
                genre: String?,
            ): MacCmsResponse {
                onFilters(page, typeId, HomeCatalogFilters(area, year, genre))
                return handler(action, page, typeId, keyword, hours, ids)
            }
        }
    }

    private fun response(vararg items: VodDto): MacCmsResponse = MacCmsResponse(list = items.toList())

    private fun vod(
        id: Int,
        name: String,
        year: String = "2026",
        sourceName: String = "",
        episodeUrl: String = "",
    ): VodDto {
        return VodDto(
            vodId = id,
            vodName = name,
            vodYear = year,
            typeName = "剧情",
            vodPlayFrom = sourceName,
            vodPlayUrl = episodeUrl.takeIf { it.isNotBlank() }?.let { "第01集\$$it" }.orEmpty(),
        )
    }
}
