package com.tvbox.app.data

import com.sun.net.httpserver.HttpServer
import com.tvbox.app.domain.CustomTvSource
import com.tvbox.app.domain.LiveChannel
import com.tvbox.app.domain.LiveChannelLine
import com.tvbox.app.domain.TvSourceSettings
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class LiveRepositoryTest {
    @Test
    fun defaultTvPlaylistUsesPrimaryFirstAndFallsBackOnHttpErrorOrEmptyPlaylist() = runBlocking {
        val primary = AtomicReference(200 to "\uFEFF测试,#genre#\n主源频道,https://example.test/primary")
        val backupRequests = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/primary") { exchange ->
            val (code, body) = primary.get()
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(code, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/backup") { exchange ->
            backupRequests.incrementAndGet()
            val bytes = "测试,#genre#\n备用频道,https://example.test/backup".toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            val repository = DefaultLiveRepository(listOf("$base/primary", "$base/backup"))
            assertEquals(listOf("主源频道"), repository.getChannels().map { it.name })
            assertEquals(0, backupRequests.get())
            for (response in listOf(503 to "unavailable", 200 to "测试,#genre#")) {
                primary.set(response)
                assertEquals(listOf("备用频道"), repository.getChannels().map { it.name })
            }
            assertEquals(2, backupRequests.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun catalogKeepsIndividualSourcesAndMergesTheirLinesOnlyInAllChannels() = runBlocking {
        val firstChannel = LiveChannel(7, "央视", "同名频道", listOf(LiveChannelLine("线路1", "https://example.test/a")))
        val alternate = firstChannel.copy(lines = listOf(LiveChannelLine("线路1", "https://example.test/b")))
        val uncategorized = alternate.copy(number = 8, name = "其他频道", groupName = "其他")
        val sources = listOf(
            CustomTvSource("first", "本地列表", null, setOf("央视"), 1, listOf(firstChannel)),
            CustomTvSource("second", "另一份列表", null, setOf("央视"), 1, listOf(alternate, uncategorized)),
        )
        val catalog = DefaultLiveRepository(emptyList()).getCatalog(TvSourceSettings(false, sources))
        assertEquals(listOf("first", "second"), catalog.sources.map { it.id })
        assertEquals(listOf("本地列表", "另一份列表"), catalog.sources.map { it.name })
        assertEquals(listOf(firstChannel.copy(number = 1)), catalog.channelsFor("first"))
        assertEquals(listOf(alternate.copy(number = 1)), catalog.channelsFor("second"))
        assertEquals(firstChannel.lines + alternate.lines, catalog.channelsFor(null).single().lines)
    }

    @Test
    fun localFilePathsHandleUrisRawPathsAndEncodedFileNames() {
        assertEquals("/storage/emulated/0/Download/iptv.m3u", normalizeLocalTvSourcePath(LOCAL_TV_SOURCE_PATH_EXAMPLE))
        assertEquals(
            "/storage/emulated/0/TV/我的 频道.M3U8",
            normalizeLocalTvSourcePath("file:///storage/emulated/0/TV/%E6%88%91%E7%9A%84%20%E9%A2%91%E9%81%93.M3U8"),
        )
        assertEquals("/storage/ABCD-0123/TV/list.m3u", normalizeLocalTvSourcePath("/storage/ABCD-0123/TV/list.m3u"))
        assertEquals("/storage/emulated/0/TV/list.m3u", normalizeLocalTvSourcePath("file://storage/emulated/0/TV/list.m3u"))
        assertEquals("/storage/emulated/0/TV/list.TXT", normalizeLocalTvSourcePath("file:///storage/emulated/0/TV/list.TXT"))
        assertEquals("/storage/emulated/0/TV/live.json", normalizeLocalTvSourcePath("file:///storage/emulated/0/TV/live.json"))
        for (path in listOf(
            "https://example.test/list.m3u", "file://example.test/list.m3u", "TV/list.m3u",
            "file:///storage/iptv.xml", "file:///storage/%00.m3u", "file:///storage/.m3u?token=sample",
        )) {
            assertNull(path, normalizeLocalTvSourcePath(path))
        }
    }

    @Test
    fun localFileResolutionStaysInsideMountedSharedRoots() {
        val root = File("/storage/emulated/0")
        val file = resolveLocalTvSourceFile(LOCAL_TV_SOURCE_PATH_EXAMPLE, listOf(root))
        assertEquals(File(root, "Download/iptv.m3u").canonicalFile, file)
        for (path in listOf(
            "/storage/emulated/01/Download/iptv.m3u",
            "/storage/emulated/0/../10/Download/iptv.m3u",
            "file:///data/user/0/app/files/iptv.m3u",
        )) {
            assertTrue(path, runCatching { resolveLocalTvSourceFile(path, listOf(root)) }.exceptionOrNull() is IOException)
        }
    }

    @Test
    fun resolvesLocalJsonReferencesWithinTheConfigFolder() {
        val folder = File("/storage/emulated/0/Download/tv").canonicalFile
        val config = File(folder, "live.json")
        assertEquals(File(folder, "channels/live list.txt").canonicalFile, resolveRelativeTvPlaylist(config, "./channels/live%20list.txt"))
        for (path in listOf("../other.m3u", "%2e%2e/other.m3u", "/storage/other.txt", "file:///storage/other.txt", "notes.pdf")) {
            assertNull(path, resolveRelativeTvPlaylist(config, path))
        }
    }

    @Test
    fun disablingDefaultsSkipsTheirRequestAndKeepsOnlySelectedGroups() = runBlocking {
        val defaultRequests = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/default") { exchange ->
            defaultRequests.incrementAndGet()
            val bytes = "本地,#genre#\n默认频道,https://example.test/default.m3u8".toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/playlist.txt") { exchange ->
            val bytes = MIXED_PLAYLIST.toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/missing") { exchange -> exchange.sendResponseHeaders(404, -1); exchange.close() }
        server.start()
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            val repository = DefaultLiveRepository(listOf("$base/default"))
            assertEquals(emptyList<String>(), repository.getChannels(TvSourceSettings(false)).map { it.name })
            val preferred = CustomTvSource("one", "订阅", "$base/playlist.txt?token=sample", setOf("央视"), 1)
            val missing = preferred.copy(id = "two", subscriptionUrl = "$base/missing")
            val onlyCustom = TvSourceSettings(false, listOf(preferred, missing))
            assertEquals(listOf("CCTV-6 电影"), repository.getChannels(onlyCustom).map { it.name })
            assertEquals(0, defaultRequests.get())
            assertEquals(
                listOf("默认频道", "CCTV-6 电影"),
                repository.getChannels(onlyCustom.copy(useDefaultSources = true)).map { it.name },
            )
            assertEquals(1, defaultRequests.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun localImportHandlesBomAndCanBeRestoredWithoutTheOriginalFile() = runBlocking {
        val channels = readLocalTvPlaylist { ("\uFEFF" + MIXED_PLAYLIST).toByteArray().inputStream() }
        assertEquals(listOf("央视", "电影"), channels.map { it.groupName })
        val source = CustomTvSource("local", "本地", null, setOf("央视"), 1, listOf(channels.first()))
        val original = TvSourceSettings(false, listOf(source))
        val restored = Json.decodeFromString<TvSourceSettings>(Json.encodeToString(original))
        assertEquals(original, restored)
        assertEquals(listOf("CCTV-6 电影"), DefaultLiveRepository().getChannels(restored).map { it.name })
        assertEquals(TvSourceSettings(), Json.decodeFromString<TvSourceSettings>("{}"))
    }

    @Test
    fun oldWebFieldsAreIgnoredWithoutLosingDefaultSwitchOrCustomSources() {
        val config = """{
            "useDefaultSources":false,"useWebSources":true,"webSource":{"id":"authorized-web"},
            "customSources":[{"id":"one","name":"订阅","subscriptionUrl":"https://example.test/list","selectedGroups":["央视"],"channelCount":1}]
        }"""
        val decoder = Json { ignoreUnknownKeys = true }
        val restored = decoder.decodeFromString<TvSourceSettings>(config)
        assertFalse(restored.useDefaultSources)
        assertEquals("https://example.test/list", restored.customSources.single().subscriptionUrl)
        assertFalse(decoder.encodeToString(restored).contains("webSource"))
    }

    @Test
    fun onlineSubscriptionsRefreshAtSixHoursAndKeepTheLastGoodListOnFailure() = runBlocking {
        val requests = AtomicInteger()
        val defaultRequests = AtomicInteger()
        val response = AtomicReference("央视,#genre#\n旧频道,https://example.test/old.m3u8")
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/custom") { exchange ->
            requests.incrementAndGet()
            val body = response.get()?.toByteArray()
            if (body == null) {
                exchange.sendResponseHeaders(503, -1)
                exchange.close()
            } else {
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }
        server.createContext("/default") { exchange ->
            defaultRequests.incrementAndGet()
            exchange.sendResponseHeaders(503, -1)
            exchange.close()
        }
        server.start()
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            val storage = mutableMapOf<String, String>()
            val cache = TvSubscriptionCache(storage::get, { id, text -> storage[id] = text }, { storage.remove(it) })
            var now = 10_000L
            fun repository() = DefaultLiveRepository(listOf("$base/default"), cache) { now }
            val source = CustomTvSource("one", "自定义", "$base/custom", setOf("央视"), 1)
            val local = CustomTvSource("local", "本地", null, setOf("央视"), 1)
            val settings = TvSourceSettings(false, listOf(source))
            val first = repository()
            assertEquals(listOf("旧频道"), first.getChannels(settings).map { it.name })
            assertEquals(1, requests.get())

            now += TV_SUBSCRIPTION_REFRESH_MS - 1
            val restarted = repository()
            val before = checkNotNull(restarted.refreshCustomSubscriptions(listOf(source, local)))
            assertEquals(listOf("one"), before.sources.map { it.id })
            assertEquals(1L, before.nextCheckInMs)
            assertEquals(1, requests.get())

            now += 1
            response.set(null)
            val failed = checkNotNull(restarted.refreshCustomSubscriptions(listOf(source)))
            assertEquals("旧频道", failed.sources.single().channels.single().name)
            assertEquals(2, requests.get())
            restarted.refreshCustomSubscriptions(listOf(source))
            assertEquals(2, requests.get())

            now += failed.nextCheckInMs
            response.set("其他,#genre#\n未选分组,https://example.test/not-selected.m3u8\n央视,#genre#\n新频道,https://example.test/new.m3u8")
            val updated = checkNotNull(restarted.refreshCustomSubscriptions(listOf(source)))
            assertEquals("新频道", updated.sources.single().channels.single().name)
            assertEquals(TV_SUBSCRIPTION_REFRESH_MS, updated.nextCheckInMs)
            assertEquals(3, requests.get())

            response.set("央视,#genre#\n手动更新,https://example.test/manual.m3u8")
            assertEquals("手动更新", restarted.refreshCatalog(settings).allChannels.single().name)
            assertEquals(4, requests.get())
            assertEquals(0, defaultRequests.get())
            restarted.forgetCustomSubscription(source.id)
            assertTrue(storage.isEmpty())
            assertNull(restarted.refreshCustomSubscriptions(listOf(local)))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun txtPlaylistHandlesUngroupedChannelsAndAlternatesInEveryImportPath() = runBlocking {
        val main = "https://example.test/main?v=a%23b#details"
        val backup = "https://example.test/backup"
        val playlist = """
            CCTV-6,$main# $backup${'$'}备用
            CCTV-6,$backup
            新闻,#genre#
            CCTV-13,rtsp://example.test/unsupported#http://example.test/news
        """.trimIndent()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/iptv.php") { exchange ->
            val bytes = playlist.toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/iptv.php"
            val repository = DefaultLiveRepository(listOf(url))
            val subscription = repository.getSubscription(url)
            assertEquals(listOf("其他", "新闻"), subscription.map { it.groupName })
            assertEquals(listOf("CCTV-6", "CCTV-13"), subscription.map { it.name })
            assertEquals(listOf(main, backup), subscription.first().lines.map { it.url })
            assertEquals("http://example.test/news", subscription.last().lines.single().url)
            assertEquals(subscription, readLocalTvPlaylist { ("\uFEFF" + playlist).byteInputStream() })
            assertEquals(subscription, repository.getChannels(TvSourceSettings()))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun importsM3uChannelsWithVideoUrlWrapperAndKeepsStreamQuery() = runBlocking {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 group-title="央视",CCTV-1
            video://https://example.test/channel.m3u8?token=a%23b
            #EXTINF:-1 group-title="央视",CCTV-1
            https://example.test/channel.m3u8?token=a%23b
        """.trimIndent()
        val channel = readLocalTvPlaylist { playlist.byteInputStream() }.single()
        assertEquals("CCTV-1", channel.name)
        assertEquals("https://example.test/channel.m3u8?token=a%23b", channel.lines.single().url)
    }

    @Test
    fun m3uKeepsExtendedGroupsAndHeadersPerRouteIncludingSameUrlAlternates() = runBlocking {
        val playlist = """
            #EXTM3U
            #EXTINF:-1,新闻频道
            #EXTGRP:新闻
            #EXTVLCOPT:http-referrer="https://example.test/vlc"
            #EXTHTTP:{"Referer":"https://example.test/json","X-Playlist":"hd","X-Invalid":"one\r\ntwo"}
            https://example.test/live.m3u8?v=a%23b|User-Agent=TV%20Box%2B&Origin=https%3A%2F%2Fexample.test
            #EXTINF:-1,新闻频道
            #EXTVLCOPT:http-user-agent=Backup Agent
            https://example.test/live.m3u8?v=a%23b
            #EXTINF:-1,普通频道
            https://example.test/regular
            #EXTINF:-1 group-title="体育",体育频道
            https://example.test/sport
            #EXTINF:-1,无分组频道
            https://example.test/other
        """.trimIndent()
        val channels = readLocalTvPlaylist { playlist.byteInputStream() }
        assertEquals(listOf("新闻", "新闻", "体育", "其他"), channels.map { it.groupName })
        val routes = channels.first().lines
        assertEquals(List(2) { "https://example.test/live.m3u8?v=a%23b" }, routes.map { it.url })
        assertEquals(
            mapOf("referer" to "https://example.test/json", "x-playlist" to "hd", "user-agent" to "TV Box+", "origin" to "https://example.test"),
            routes[0].headers,
        )
        assertEquals(mapOf("user-agent" to "Backup Agent"), routes[1].headers)
        assertTrue(channels.drop(1).all { it.lines.single().headers.isEmpty() })

        val source = CustomTvSource("local", "本地", null, setOf("新闻"), channels.size, channels)
        val settings = TvSourceSettings(false, listOf(source))
        val restored = Json.decodeFromString<TvSourceSettings>(Json.encodeToString(settings))
        assertEquals(routes, DefaultLiveRepository().getChannels(restored).first().lines)
    }

    @Test
    fun importsFongMiGroupArrayFromLocalFile() = runBlocking {
        val channels = readLocalTvPlaylist { FONGMI_GROUPS.byteInputStream() }
        assertEquals(listOf("新闻"), channels.map { it.groupName })
        val routes = channels.single().lines
        assertEquals(listOf("主线", "备用"), routes.map { it.name })
        assertEquals(listOf("https://example.test/main.m3u8", "https://example.test/backup.m3u8"), routes.map { it.url })
        assertTrue(routes.all { it.headers == mapOf("referer" to "https://example.test/watch") })
    }

    @Test
    fun fongMiFormatIsKeptForExtensionlessStreamsAndOldHistoryStillLoads() = runBlocking {
        val raw = """[{"name":"TV","channel":[{"name":"Demo","format":"application/vnd.apple.mpegurl","urls":["https://example.test/live"]}]}]"""
        val route = readLocalTvPlaylist { raw.byteInputStream() }.single().lines.single()
        assertEquals("application/x-mpegURL", route.mimeType)
        assertEquals(route, Json.decodeFromString<LiveChannelLine>(Json.encodeToString(route)))
        assertNull(Json.decodeFromString<LiveChannelLine>("""{"name":"Demo","url":"https://example.test/live"}""").mimeType)
    }

    @Test
    fun importsLivesConfigWithRelativeExternalListsAndLegacyEncoding() = runBlocking {
        val config = """
            {
                "sites": [{"name":"点播站"}],
                "lives": [
                    {"name":"内嵌", "groups":$FONGMI_GROUPS},
                    {"name":"本地电视", "url":"./live.txt", "ua":"TV Test"},
                    {"name":"不可用", "url":"./missing.txt"}
                ]
            }
        """.trimIndent()
        val legacyChannels = "[高清]地方台,https://example.test/local.m3u8"
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        mapOf(
            "/sources/config.json" to config.toByteArray(),
            "/sources/live.txt" to legacyChannels.toByteArray(charset("GB18030")),
        ).forEach { (path, body) ->
            server.createContext(path) { exchange ->
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }
        server.start()
        try {
            val base = "http://127.0.0.1:${server.address.port}/sources"
            val repository = DefaultLiveRepository(emptyList())
            val online = repository.getSubscription("$base/config.json")
            val localConfig = config.replace("./live.txt", "$base/live.txt")
            assertEquals(online, readLocalTvPlaylist { localConfig.byteInputStream() })
            val localFiles = readLocalTvPlaylist(
                openRelativeFile = { if (it == "./live.txt") legacyChannels.byteInputStream(charset("GB18030")) else null },
            ) { config.byteInputStream() }
            assertEquals(online, localFiles)
            assertEquals(listOf("新闻", "其他"), online.map { it.groupName })
            assertEquals("[高清]地方台", online.last().name)
            assertEquals(mapOf("user-agent" to "TV Test"), online.last().lines.single().headers)
            val legacy = readLocalTvPlaylist { legacyChannels.byteInputStream(charset("GB18030")) }
            assertEquals(legacy, readLocalTvPlaylist { legacyChannels.byteInputStream() })
            assertEquals("[高清]地方台", legacy.single().name)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun normalizesGithubFileLinksAndKeepsOtherSubscriptionAddresses() {
        assertEquals(
            "https://raw.githubusercontent.com/wujb1976/yingyue/main/live/andxzb.txt",
            normalizeTvSubscriptionUrl("https://github.com/wujb1976/yingyue/blob/main/live/andxzb.txt?plain=1#L2"),
        )
        assertEquals(
            "https://raw.githubusercontent.com/owner/repo/refs/heads/main/playlist%20file.m3u",
            normalizeTvSubscriptionUrl("https://github.com/owner/repo/blob/refs/heads/main/playlist%20file.m3u"),
        )
        assertEquals("https://github.com/owner/repo", normalizeTvSubscriptionUrl("https://github.com/owner/repo"))
        assertEquals("http://example.test/iptv.php?token=abc", normalizeTvSubscriptionUrl("http://example.test/iptv.php?token=abc"))
    }

    @Test
    fun rejectsSingleChannelHlsAndInvalidEncoding() = runBlocking {
        val hls = "#EXTM3U\n#EXT-X-TARGETDURATION:8\n#EXTINF:8.0,\nhttps://example.test/segment.ts"
        val failure = runCatching { readLocalTvPlaylist { hls.byteInputStream() } }.exceptionOrNull()
        assertTrue(failure is IOException && failure.message.orEmpty().contains("HLS"))
        val invalidUtf8 = byteArrayOf(0xc3.toByte(), 0x28)
        val encodingError = runCatching { readLocalTvPlaylist { invalidUtf8.inputStream() } }.exceptionOrNull()
        assertTrue(encodingError is IOException && encodingError.message.orEmpty().contains("UTF-8"))
    }

    private companion object {
        val FONGMI_GROUPS = """
            [{"name":"新闻","channel":[
                {"name":"新闻一台","header":{"Referer":"https://example.test/watch"},"urls":[
                    "https://example.test/main.m3u8${'$'}主线",
                    "https://example.test/backup.m3u8${'$'}备用",
                    "rtsp://example.test/unsupported"
                ]}
            ]}]
        """.trimIndent()
        val MIXED_PLAYLIST = """
            #EXTM3U
            #EXTINF:-1 group-title="央视",CCTV-6 电影
            https://example.test/channel.m3u8
            #EXTINF:-1 group-title="电影",示例电影
            https://example.test/movie.mp4
        """.trimIndent()
    }
}
