package com.tvbox.app.data

import com.tvbox.app.domain.PlatformLiveCategory
import com.tvbox.app.domain.PlatformLiveParentCategory
import com.tvbox.app.domain.PlatformLiveRoom
import com.tvbox.app.domain.PlatformLiveSite
import com.tvbox.app.domain.ResolvedPlatformLiveStream
import kotlinx.coroutines.CancellationException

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

    suspend fun bilibiliLoginStatus(): BilibiliLoginStatus = BilibiliLoginStatus(loggedIn = false)
    suspend fun bilibiliLoginQrcode(): BilibiliLoginQrcode = throw UnsupportedOperationException()
    suspend fun bilibiliLoginPoll(qrcodeKey: String): BilibiliLoginPoll = throw UnsupportedOperationException()
    suspend fun bilibiliLogout(): Unit = Unit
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
    private val bilibiliSession: DeviceBilibiliSession? = null,
    private val huyaMpResolver: DeviceHuyaMpResolver? = null,
) : PlatformLiveRepository {
    constructor() : this(DevicePlatformLiveResolver())
    constructor(context: android.content.Context) : this(
        resolver = DevicePlatformLiveResolver(publicPlayer = PublicRoomPlayer(context.applicationContext)::lookup),
        bilibiliSession = DeviceBilibiliSession(SharedBilibiliCookieStore(context.applicationContext)),
        huyaMpResolver = DeviceHuyaMpResolver(),
    )

    override suspend fun getSites() = builtinLiveSites
    override suspend fun getCategoryTree(site: String) = directory.categories(site)
    override suspend fun getRooms(site: String, categoryId: String, page: Int) = directory.rooms(site, categoryId, page)
    // Playback URLs are not persisted; reconnect always requests fresh public metadata.
    override suspend fun resolve(room: PlatformLiveRoom, forceRefresh: Boolean): ResolvedPlatformLiveStream {
        val session = bilibiliSession
        if (room.site.equals("bilibili", ignoreCase = true) && session?.hasLoginCookie() == true) {
            try {
                return session.resolveRoom(room)
            } catch (error: CancellationException) {
                throw error
            } catch (_: java.io.IOException) {
                // The existing public route remains available if the authenticated request fails.
            }
        }
        val huya = huyaMpResolver
        if (room.site.equals("huya", ignoreCase = true) && huya != null) {
            if (!forceRefresh) {
                try {
                    return huya.resolve(room)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: java.io.IOException) {
                    if (error.message.orEmpty().contains("未开播")) throw error
                    // The official page/player path remains available if the public metadata path fails.
                }
            }
            // A refresh after failed fast-path candidates uses the existing WebView/player route.
        }
        return directory.kuaishouPlayback(room, forceRefresh) ?: resolver.resolve(room)
    }

    override suspend fun bilibiliLoginStatus(): BilibiliLoginStatus =
        bilibiliSession?.loginStatus() ?: BilibiliLoginStatus(loggedIn = false)

    override suspend fun bilibiliLoginQrcode(): BilibiliLoginQrcode =
        bilibiliSession?.generateQrcode() ?: throw UnsupportedOperationException()

    override suspend fun bilibiliLoginPoll(qrcodeKey: String): BilibiliLoginPoll =
        bilibiliSession?.pollQrcode(qrcodeKey) ?: throw UnsupportedOperationException()

    override suspend fun bilibiliLogout() {
        bilibiliSession?.logout()
    }
}
