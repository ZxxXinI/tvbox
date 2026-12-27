package com.tvbox.app.data

import com.tvbox.app.domain.PlatformLiveCategory
import com.tvbox.app.domain.PlatformLiveParentCategory
import com.tvbox.app.domain.PlatformLiveRoom
import com.tvbox.app.domain.PlatformLiveSite
import com.tvbox.app.domain.ResolvedPlatformLiveStream

interface PlatformLiveRepository {
    suspend fun getSites(): List<PlatformLiveSite>
    suspend fun getCategoryTree(site: String): PlatformLiveCategoryTree
    suspend fun getRooms(
        site: String,
        categoryId: String,
        page: Int,
    ): PlatformLiveRoomsPage
    suspend fun resolve(
        room: PlatformLiveRoom,
        forceRefresh: Boolean = false,
    ): ResolvedPlatformLiveStream
}

data class PlatformLiveRoomsPage(
    val page: Int,
    val pageCount: Int,
    val rooms: List<PlatformLiveRoom>,
)

data class PlatformLiveCategoryTree(
    val parentCategories: List<PlatformLiveParentCategory>,
    val categories: List<PlatformLiveCategory>,
)

class DefaultPlatformLiveRepository internal constructor(
    private val resolver: DevicePlatformLiveResolver,
    private val directory: DevicePlatformLiveDirectory = DevicePlatformLiveDirectory(),
    private val huyaMpResolver: DeviceHuyaMpResolver? = null,
    private val kuaishouListResolver: DeviceKuaishouListResolver? = null,
) : PlatformLiveRepository {
    constructor() : this(DevicePlatformLiveResolver())
    constructor(context: android.content.Context) : this(
        resolver = DevicePlatformLiveResolver(publicPlayer = PublicRoomPlayer(context.applicationContext)::lookup),
        huyaMpResolver = DeviceHuyaMpResolver(),
        kuaishouListResolver = DeviceKuaishouListResolver(),
    )

    override suspend fun getSites() = builtinLiveSites
    override suspend fun getCategoryTree(site: String) = directory.categories(site)
    override suspend fun getRooms(site: String, categoryId: String, page: Int): PlatformLiveRoomsPage {
        val ks = kuaishouListResolver
        if (site.equals("kuaishou", ignoreCase = true) && ks != null) {
            return ks.getRooms(categoryId, page)
        }
        return directory.rooms(site, categoryId, page)
    }
    // Signed URLs are not persisted; reconnect always requests fresh public metadata.
    override suspend fun resolve(room: PlatformLiveRoom, forceRefresh: Boolean): ResolvedPlatformLiveStream {
        val mp = huyaMpResolver
        if (room.site.equals("huya", ignoreCase = true) && mp != null) {
            val mpResult = runCatching { mp.resolve(room) }
            if (mpResult.isSuccess) return mpResult.getOrThrow()
            if (mpResult.exceptionOrNull()?.message?.contains("未开播") == true) {
                throw mpResult.exceptionOrNull()!!
            }
        }
        val ks = kuaishouListResolver
        if (room.site.equals("kuaishou", ignoreCase = true) && ks != null) {
            ks.resolve(room, forceRefresh)?.let { return it }
        }
        return resolver.resolve(room)
    }
}
