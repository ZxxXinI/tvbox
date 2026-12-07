package com.tvbox.app.domain

import com.tvbox.app.data.MacCmsResponse
import com.tvbox.app.data.ApiLines
import com.tvbox.app.data.parseAppUpdateManifest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackParserTest {
    private val testLine = ApiLine(
        id = "test",
        name = "测试线路",
        baseUrls = listOf("https://example.test/api.php/provide/vod/"),
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Test
    fun includesConfiguredPlaybackLines() {
        val lines = ApiLines.defaults
        assertEquals(listOf("量子", "如意", "360"), lines.take(3).map { it.name })
        assertTrue(lines.any { it.id == "dyttzy" && it.name == "电影天堂" })
        assertEquals(lines.size, lines.map { it.id }.distinct().size)
        assertEquals(22, lines.size)
        assertEquals(23, lines.sumOf { it.baseUrls.size })
        assertEquals(
            listOf("https://api.dyttcj.com/api.php/provide/vod/at/json/"),
            lines.single { it.id == "dyttzy" }.baseUrls,
        )
        assertEquals(
            listOf("https://tyyszy.com/api.php/provide/vod/", "https://tyyszyapi.com/api.php/provide/vod/"),
            lines.single { it.id == "tyyszy" }.baseUrls,
        )
        assertTrue(lines.none { it.id in setOf("wolong", "dbzy", "mozhua", "yinghua", "ikun", "ukuapi", "1080zyk", "p2100", "yzzy") })
    }

    @Test
    fun parsesMultipleSourcesAndEpisodes() {
        val sources = parsePlaySources(
            playFrom = "rym3u8\$\$\$ruyi",
            playUrl = "第01集\$https://a.test/1.m3u8#第02集\$https://a.test/2.m3u8\$\$\$云播\$https://b.test/play",
        )

        assertEquals(2, sources.size)
        assertEquals("rym3u8", sources[0].name)
        assertEquals("第02集", sources[0].episodes[1].title)
        assertEquals("https://a.test/2.m3u8", sources[0].episodes[1].url)
        assertEquals("ruyi", sources[1].name)
        assertEquals("https://b.test/play", sources[1].episodes.single().url)
    }

    @Test
    fun acceptsEpisodeUrlWithoutDollarDelimiter() {
        val sources = parsePlaySources(
            playFrom = "single",
            playUrl = "https://a.test/movie.m3u8",
        )

        assertEquals("播放", sources.single().episodes.single().title)
        assertEquals("https://a.test/movie.m3u8", sources.single().episodes.single().url)
    }

    @Test
    fun ignoresEmptyPlaybackData() {
        val sources = parsePlaySources(playFrom = "", playUrl = "")
        assertTrue(sources.isEmpty())
    }

    @Test
    fun cleansHtmlAndCommonEntities() {
        val cleaned = cleanHtml("<p>你好&nbsp;<b>TVBox</b>&amp;电影</p>")
        assertEquals("你好 TVBox &电影", cleaned)
    }

    @Test
    fun keepsUngroupedChannelsAndMergesDuplicatesWithinEachGroup() {
        val channels = parseLiveChannels(
            """
            CCTV9,http://legacy.test/ungrouped
            央视卫视,#genre#
            CCTV1,http://video.test/1/index.m3u8
            CCTV1,https://video.test/2/index.m3u8${'$'}LR•IPV4•29『线路2』${'$'}LR•IPV4•29『线路2』
            CCTV1,https://video.test/2/index.m3u8${'$'}LR•IPV4•29『线路2』
            少儿动画,#genre#
            CCTV1,http://video.test/kid/index.m3u8${'$'}LR•IPV4•29『线路1』
            """.trimIndent(),
        )

        assertEquals(3, channels.size)
        assertEquals(1, channels[0].number)
        assertEquals("其他", channels[0].groupName)
        assertEquals("CCTV9", channels[0].name)
        assertEquals("http://legacy.test/ungrouped", channels[0].lines.single().url)
        assertEquals("央视卫视", channels[1].groupName)
        assertEquals("CCTV1", channels[1].name)
        assertEquals(2, channels[1].lines.size)
        assertEquals("http://video.test/1/index.m3u8", channels[1].lines[0].url)
        assertEquals("https://video.test/2/index.m3u8", channels[1].lines[1].url)
        assertEquals("LR•IPV4•29『线路2』", channels[1].lines[1].name)
        assertEquals("少儿动画", channels[2].groupName)
        assertEquals("http://video.test/kid/index.m3u8", channels[2].lines.single().url)
    }

    @Test
    fun parsesAvailableAppUpdate() {
        val update = parseAppUpdateManifest(
            raw = """
            {
              "versionCode": 10200,
              "versionName": "1.2.0",
              "apkUrl": "https://github.com/example/TVBox-v1.2.0.apk",
              "apkSha256": "abc123",
              "apkSize": 4454653,
              "force": false,
              "changelog": ["新增 OTA 更新", "优化首页焦点"]
            }
            """.trimIndent(),
            currentVersionCode = 10100,
        )

        assertNotNull(update)
        val parsedUpdate = update!!
        assertEquals(10200, parsedUpdate.versionCode)
        assertEquals("1.2.0", parsedUpdate.versionName)
        assertEquals("https://github.com/example/TVBox-v1.2.0.apk", parsedUpdate.apkUrl)
        assertEquals("abc123", parsedUpdate.apkSha256)
        assertEquals(4454653, parsedUpdate.apkSize)
        assertEquals(listOf("新增 OTA 更新", "优化首页焦点"), parsedUpdate.changelog)
    }

    @Test
    fun ignoresCurrentAppUpdateVersion() {
        val update = parseAppUpdateManifest(
            raw = """
            {
              "versionCode": 10200,
              "versionName": "1.2.0",
              "apkUrl": "https://github.com/example/TVBox-v1.2.0.apk"
            }
            """.trimIndent(),
            currentVersionCode = 10200,
        )

        assertNull(update)
    }

    @Test
    fun parsesAppUpdateManifestWithUtf8Bom() {
        val update = parseAppUpdateManifest(
            raw = "\uFEFF" + """
            {
              "versionCode": 10201,
              "versionName": "1.2.1",
              "apkUrl": "https://github.com/example/TVBox-v1.2.1.apk"
            }
            """.trimIndent(),
            currentVersionCode = 10200,
        )

        assertNotNull(update)
        assertEquals(10201, update!!.versionCode)
    }

    @Test
    fun decodesMacCmsResponse() {
        val response = json.decodeFromString<MacCmsResponse>(
            """
            {
              "code": 1,
              "msg": "数据列表",
              "page": "1",
              "pagecount": "2",
              "total": 1,
              "class": [{"type_id": 1, "type_name": "电影片"}],
              "list": [{
                "vod_id": 12345,
                "vod_name": "测试影片",
                "type_id": 1,
                "type_name": "电影片",
                "vod_pic": "https://img.test/1.jpg",
                "vod_year": "2026",
                "vod_content": "<p>简介</p>",
                "vod_play_from": "rym3u8",
                "vod_play_url": "HD${'$'}https://video.test/index.m3u8"
              }]
            }
            """.trimIndent(),
        )

        val page = response.toPagedMovies(testLine)
        val movie = page.movies.singleOrNull()
        assertNotNull(movie)
        assertEquals(1, page.categories.size)
        val decodedMovie = movie!!
        assertEquals("test", decodedMovie.apiLineId)
        assertEquals("测试线路", decodedMovie.apiLineName)
        assertEquals("测试影片", decodedMovie.name)
        assertEquals("简介", decodedMovie.description)
        assertEquals("https://video.test/index.m3u8", decodedMovie.playSources.single().episodes.single().url)
    }

    @Test
    fun filtersBlockedCategoriesAndMovies() {
        val response = json.decodeFromString<MacCmsResponse>(
            """
            {
              "code": 1,
              "class": [
                {"type_id": 1, "type_pid": 0, "type_name": "电影片"},
                {"type_id": 7, "type_pid": 1, "type_name": "喜剧片"},
                {"type_id": 2, "type_pid": 1, "type_name": "伦理片"},
                {"type_id": 8, "type_pid": 2, "type_name": "其他影片"},
                {"type_id": 3, "type_pid": 0, "type_name": "电影解说"},
                {"type_id": 41, "type_pid": 0, "type_name": "演员"},
                {"type_id": 42, "type_pid": 0, "type_name": "新闻资讯"},
                {"type_id": 43, "type_pid": 42, "type_name": "电影资讯"},
                {"type_id": 44, "type_pid": 42, "type_name": "娱乐新闻"}
              ],
              "list": [
                {
                  "vod_id": 1,
                  "vod_name": "正常电影",
                  "type_id": 1,
                  "type_name": "电影片",
                  "vod_play_from": "rym3u8",
                  "vod_play_url": "HD${'$'}https://video.test/ok.m3u8"
                },
                {
                  "vod_id": 2,
                  "vod_name": "伦理故事",
                  "type_id": 2,
                  "type_name": "伦理片",
                  "vod_play_from": "rym3u8",
                  "vod_play_url": "HD${'$'}https://video.test/blocked.m3u8"
                },
                {
                  "vod_id": 3,
                  "vod_name": "热门电影解说",
                  "type_id": 3,
                  "type_name": "电影解说",
                  "vod_play_from": "rym3u8",
                  "vod_play_url": "HD${'$'}https://video.test/commentary.m3u8"
                },
                {
                  "vod_id": 4,
                  "vod_name": "未标注类型的资源",
                  "type_id": 8,
                  "type_name": "",
                  "vod_play_from": "rym3u8",
                  "vod_play_url": "HD${'$'}https://video.test/child.m3u8"
                }
              ]
            }
            """.trimIndent(),
        )

        val page = response.toPagedMovies(testLine)

        assertEquals(listOf("电影片", "喜剧片"), page.categories.map { it.name })
        assertEquals(listOf(0, 1), page.categories.map { it.parentId })
        assertEquals(listOf("正常电影"), page.movies.map { it.name })
    }

    @Test
    fun calculatesHistoryProgressPercent() {
        val item = WatchHistoryItem(
            movieId = 1,
            movieName = "测试",
            posterUrl = "",
            typeName = "电影",
            remarks = "",
            sourceIndex = 0,
            sourceName = "rym3u8",
            episodeIndex = 0,
            episodeTitle = "第01集",
            episodeUrl = "https://video.test/index.m3u8",
            positionMs = 30_000,
            durationMs = 120_000,
            updatedAtEpochMs = 1,
        )

        assertEquals(25, item.progressPercent)
    }
}
