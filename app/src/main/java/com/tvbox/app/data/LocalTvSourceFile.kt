package com.tvbox.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import androidx.core.content.ContextCompat
import com.tvbox.app.domain.LiveChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

internal const val LOCAL_TV_SOURCE_PATH_EXAMPLE = "file:///storage/emulated/0/Download/iptv.m3u"
internal const val LOCAL_TV_SOURCE_PATH_HINT = "请输入电视上的 .m3u、.m3u8、.txt 或 .json 文件完整路径。"

internal fun normalizeLocalTvSourcePath(value: String): String? {
    val raw = value.trim()
    if (raw.length > 2_048 || raw.any(Char::isISOControl)) return null
    val path = when {
        raw.startsWith('/') -> raw
        raw.startsWith("file:/", ignoreCase = true) -> {
            val uri = try {
                URI(raw.replace(" ", "%20"))
            } catch (_: URISyntaxException) {
                return null
            }
            val uriPath = uri.path ?: return null
            if (uri.rawQuery != null || uri.rawFragment != null) return null
            when (val authority = uri.rawAuthority) {
                null -> uriPath
                // Some TVBox lists are shared with file://storage/... rather than file:///storage/....
                "storage", "sdcard", "mnt" -> "/$authority$uriPath"
                else -> return null
            }
        }
        else -> return null
    }
    if (!path.startsWith('/') || path.startsWith("//") || path.any(Char::isISOControl)) return null
    return path.takeIf { File(it).isTvPlaylistPath() }
}

internal fun resolveLocalTvSourceFile(path: String, roots: List<File>): File {
    val normalized = normalizeLocalTvSourcePath(path) ?: throw IOException(LOCAL_TV_SOURCE_PATH_HINT)
    val file = File(normalized).canonicalFile
    if (!file.isTvPlaylistPath() || roots.none { file.toPath().startsWith(it.canonicalFile.toPath()) }) {
        throw IOException("请选择电视共享存储或 U 盘中的播放列表。")
    }
    return file
}

private fun File.isTvPlaylistPath(): Boolean = when (extension.lowercase(Locale.ROOT)) {
    "m3u", "m3u8", "txt", "json" -> true
    else -> false
}

internal fun resolveRelativeTvPlaylist(config: File, address: String): File? {
    val uri = try {
        URI(address.replace(" ", "%20"))
    } catch (_: URISyntaxException) {
        return null
    }
    if (uri.isAbsolute || uri.rawAuthority != null || uri.rawQuery != null || uri.rawFragment != null) return null
    val relative = uri.path?.takeIf { it.isNotEmpty() && !it.startsWith('/') && it.none(Char::isISOControl) } ?: return null
    val folder = config.canonicalFile.parentFile ?: return null
    val file = File(folder, relative).canonicalFile
    return file.takeIf { it.isTvPlaylistPath() && it.toPath().startsWith(folder.toPath()) }
}

internal class LocalTvPathPermissionRequired : IOException("读取该路径需要文件访问权限。你也可以用系统文件选择器重新选择。")

internal fun hasDirectTvFileAccess(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

internal class LocalTvSourceFileReader(context: Context) {
    private val appContext = context.applicationContext

    suspend fun read(path: String): Pair<String, List<LiveChannel>> = withContext(Dispatchers.IO) {
        val file = resolveLocalTvSourceFile(path, sharedStorageRoots())
        val channels = readLocalTvPlaylist(
            openRelativeFile = { url -> resolveRelativeTvPlaylist(file, url)?.let(::openFile) },
        ) { openFile(file) }
        file.name.take(80) to channels
    }

    @Suppress("DEPRECATION")
    private fun sharedStorageRoots(): List<File> = buildList {
        add(Environment.getExternalStorageDirectory())
        // Include removable volumes exposed through Android's external files directories.
        appContext.getExternalFilesDirs(null).mapNotNullTo(this) {
            val data = it?.parentFile?.parentFile ?: return@mapNotNullTo null
            val android = data.parentFile ?: return@mapNotNullTo null
            android.parentFile?.takeIf { data.name == "data" && android.name == "Android" }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            appContext.getSystemService(StorageManager::class.java)?.storageVolumes.orEmpty().mapNotNullTo(this) {
                it.directory
            }
        }
    }.distinct()

    private fun openFile(file: File): InputStream {
        try {
            if (!file.isFile) throw FileNotFoundException()
            return file.inputStream()
        } catch (_: FileNotFoundException) {
            if (!hasDirectTvFileAccess(appContext)) throw LocalTvPathPermissionRequired()
            throw IOException("找不到该文件或无法读取，请检查路径，也可以用系统文件选择器重新选择。")
        } catch (_: SecurityException) {
            if (!hasDirectTvFileAccess(appContext)) throw LocalTvPathPermissionRequired()
            throw IOException("系统限制读取该路径，请使用文件选择器重新选择。")
        }
    }
}
