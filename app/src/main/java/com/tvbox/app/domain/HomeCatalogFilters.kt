package com.tvbox.app.domain

data class HomeCatalogFilters(
    val area: String? = null,
    val year: Int? = null,
    val genre: String? = null,
) {
    val isActive: Boolean
        get() = area != null || year != null || genre != null
}

data class HomeCatalogOption(val value: String, val label: String = value)

data class HomeCatalogFacets(
    val areas: List<HomeCatalogOption> = emptyList(),
    val years: List<Int> = emptyList(),
    val genres: List<String> = emptyList(),
)

internal enum class HomeCatalogKind { Movie, Series }

internal fun Category.homeCatalogKind(): HomeCatalogKind? = when (name) {
    "电影", "电影片", "影片" -> HomeCatalogKind.Movie
    "连续剧", "电视剧", "剧集", "电视剧集" -> HomeCatalogKind.Series
    else -> null
}

internal data class HomeFilterSupport(
    val year: Boolean = false,
    val area: Boolean = false,
    val genre: Boolean = false,
) {
    fun accepts(filters: HomeCatalogFilters): Boolean =
        (filters.year == null || year) && (filters.area == null || area) && (filters.genre == null || genre)
}

// Checked at the collection endpoint. An updated or unverified fallback URL must not silently ignore filters.
private val provenHomeFilters = mapOf(
    "https://lzzyapi.com/api.php/provide/vod/" to HomeFilterSupport(year = true, area = true),
    "https://api.dyttcj.com/api.php/provide/vod/at/json/" to HomeFilterSupport(year = true, area = true, genre = true),
    "https://apibfzy.com/api.php/provide/vod/" to HomeFilterSupport(year = true, area = true),
    "https://api.ffzyapi.com/api.php/provide/vod/" to HomeFilterSupport(year = true, area = true, genre = true),
    "https://360zy.com/api.php/provide/vod/" to HomeFilterSupport(year = true),
    "https://www.mdzyapi.com/api.php/provide/vod/" to HomeFilterSupport(year = true),
    "https://hhzyapi.com/api.php/provide/vod/" to HomeFilterSupport(year = true),
    "https://subocj.com/api.php/provide/vod/" to HomeFilterSupport(year = true),
    "https://api.maoyanapi.top/api.php/provide/vod/" to HomeFilterSupport(year = true),
    "https://caiji.maotaizy.cc/api.php/provide/vod/" to HomeFilterSupport(year = true),
    "https://iqiyizyapi.com/api.php/provide/vod/" to HomeFilterSupport(year = true),
    "https://ckzy.me/api.php/provide/vod/" to HomeFilterSupport(year = true),
)

internal fun ApiLine.homeFilterSupport(): HomeFilterSupport {
    if (baseUrls.isEmpty()) return HomeFilterSupport()
    val verified = baseUrls.map { provenHomeFilters[it.trimEnd('/') + "/"] ?: HomeFilterSupport() }
    return HomeFilterSupport(
        year = verified.all { it.year },
        area = verified.all { it.area },
        genre = verified.all { it.genre },
    )
}

internal fun HomeCatalogFacets.observe(
    movies: List<Movie>,
    kind: HomeCatalogKind,
    support: HomeFilterSupport,
): HomeCatalogFacets = copy(
    areas = if (kind == HomeCatalogKind.Movie && support.area) {
        (areas + movies.flatMap { it.area.metadataTokens().map(::regionOption) })
            .distinctBy(HomeCatalogOption::value)
            .sortedWith(compareBy<HomeCatalogOption> { commonRegions.indexOf(it.value).takeIf { rank -> rank >= 0 } ?: Int.MAX_VALUE }
                .thenBy(HomeCatalogOption::label))
    } else emptyList(),
    years = if (support.year) {
        (years + movies.mapNotNull { it.year.catalogYear() }).distinct().sortedDescending()
    } else emptyList(),
    genres = if (kind == HomeCatalogKind.Series && support.genre) {
        (genres + movies.flatMap { it.genres }).distinct()
    } else emptyList(),
)

internal fun String.catalogYear(): Int? = trim().take(4).toIntOrNull()?.takeIf { it in 1900..2100 }

internal fun String.metadataTokens(): List<String> = split(facetValueSeparators)
    .map(String::trim)
    .filter { value -> value.length in 2..24 && value.any(Char::isLetter) && value !in incompleteFacetValues }
    .distinct()

private fun regionOption(name: String): HomeCatalogOption = when (name) {
    "大陆", "中国大陆" -> HomeCatalogOption("大陆", "中国大陆")
    "香港", "中国香港" -> HomeCatalogOption("香港", "中国香港")
    "台湾", "中国台湾" -> HomeCatalogOption("台湾", "中国台湾")
    "澳门", "中国澳门" -> HomeCatalogOption("澳门", "中国澳门")
    else -> HomeCatalogOption(name)
}

private val commonRegions = listOf("大陆", "香港", "台湾", "澳门", "美国", "英国", "日本", "韩国")
private val facetValueSeparators = Regex("[/,、，;；|｜]|\\s{2,}")
private val incompleteFacetValues = setOf("未知", "暂无", "其他", "其它", "其他地区", "未知地区")
