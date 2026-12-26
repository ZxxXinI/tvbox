package com.tvbox.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal class PublicMedia(val url: String, val agent: String)

/** Resolve an anonymous room through its own player. Never expose native APIs to page scripts. */
internal class PublicRoomPlayer(private val context: Context) {
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun lookup(site: String, id: String): PublicMedia? = withContext(Dispatchers.Main.immediate) {
        val origin = roomPlayerOrigin(site) ?: return@withContext null
        if (!id.matches(Regex("[0-9]{1,20}"))) return@withContext null
        val result = CompletableDeferred<PublicMedia?>()
        val view = try {
            WebView(context)
        } catch (_: RuntimeException) {
            // Some TV firmware does not ship a working WebView provider.
            return@withContext null
        }
        var gone = false
        try {
            view.settings.apply {
                allowFileAccess = false
                allowContentAccess = false
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                if (site == "douyu") userAgentString = DEVICE_LIVE_AGENT
            }
            val agent = view.settings.userAgentString
            view.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    // Douyu redirects numeric room IDs to a public alias on the same origin.
                    val allowed = site == "douyu" && request.isForMainFrame && request.isRedirect &&
                        isDouyuRoomRedirect(request.url.toString())
                    if (request.isForMainFrame && !allowed) result.complete(null)
                    return !allowed
                }

                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    gone = true
                    result.complete(null)
                    return true
                }

                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    val uri = request.url
                    val path = uri.path.orEmpty()
                    val media = path.endsWith(".flv", true) || path.endsWith(".m3u8", true)
                    if (media && request.method == "GET" && !request.isForMainFrame &&
                        validRoomMedia(site, id, uri.toString())) {
                        result.complete(PublicMedia(uri.toString(), agent))
                    }
                    // Only the native player should open a media connection. No file/custom schemes.
                    if (media || uri.scheme != "https" || result.isCompleted) {
                        return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(byteArrayOf()))
                    }
                    return null
                }
            }
            view.layout(0, 0, 1280, 720)
            view.loadUrl("$origin/$id")
            withTimeoutOrNull(12_000L) { result.await() }
        } finally {
            result.cancel()
            if (!gone) view.stopLoading()
            view.destroy()
        }
    }
}

internal fun roomPlayerOrigin(site: String) = when (site) {
    "huya" -> "https://m.huya.com"
    "douyu" -> "https://www.douyu.com"
    else -> null
}

internal fun isDouyuRoomRedirect(url: String): Boolean {
    val address = url.toHttpUrlOrNull() ?: return false
    return address.scheme == "https" && address.host == "www.douyu.com" && address.port == 443 &&
        address.encodedUsername.isEmpty() && address.encodedPassword.isEmpty() &&
        address.encodedPath.matches(Regex("/[a-zA-Z0-9_-]{1,80}"))
}

internal fun validRoomMedia(site: String, id: String, url: String): Boolean {
    if (url.length !in 1..8192) return false
    val address = url.toHttpUrlOrNull() ?: return false
    if (address.scheme != "https" || address.port != 443 || address.fragment != null ||
        address.encodedUsername.isNotEmpty() || address.encodedPassword.isNotEmpty()) return false
    val name = address.pathSegments.last()
    if (!name.endsWith(".flv", true) && !name.endsWith(".m3u8", true)) return false
    return when (site) {
        "douyu" -> name.startsWith(id) && name.getOrNull(id.length)?.isDigit() == false &&
            listOf(".douyu.com", ".douyucdn.cn", ".douyucdn.com", ".edgesrv.com").any { address.host.endsWith(it) }
        "huya" -> address.host.endsWith(".huya.com") && address.encodedPath.startsWith("/src/")
        else -> false
    }
}
