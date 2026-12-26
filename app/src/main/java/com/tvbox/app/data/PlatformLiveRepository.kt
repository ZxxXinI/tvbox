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
) : PlatformLiveRepository {
    constructor() : this(DevicePlatformLiveResolver())
    constructor(context: android.content.Context) : this(
        DevicePlatformLiveResolver(publicPlayer = PublicRoomPlayer(context.applicationContext)::lookup),
    )

    override suspend fun getSites() = builtinLiveSites
    override suspend fun getCategoryTree(site: String) = directory.categories(site)
    override suspend fun getRooms(site: String, categoryId: String, page: Int) = directory.rooms(site, categoryId, page)
    // Signed URLs are not persisted; reconnect always requests fresh public metadata.
    override suspend fun resolve(room: PlatformLiveRoom, forceRefresh: Boolean) = resolver.resolve(room)
}
