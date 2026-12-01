package com.tvbox.app.data

import kotlinx.coroutines.CoroutineScope

data class PhoneSearchSession(val url: String)

enum class PhoneSearchMode { Search, AiRecommend }

/** 仅在扫码对话框打开时提供一次性手机输入。 */
class PhoneSearchServer(
    parentScope: CoroutineScope,
    onSubmit: suspend (String) -> String?,
    onDelivered: suspend () -> Unit,
    onExpired: suspend () -> Unit = {},
    hostProvider: () -> String = ::phoneFormLocalAddress,
    ttlMillis: Long = PHONE_FORM_TTL_MILLIS,
    mode: PhoneSearchMode = PhoneSearchMode.Search,
) {
    private val aiRecommend = mode == PhoneSearchMode.AiRecommend
    private val title = if (aiRecommend) "在电视上获取 AI 推荐" else "在电视上搜索"
    private val label = if (aiRecommend) "找片需求" else "影片名称"
    private val instructions = if (aiRecommend) "请输入想让 AI 推荐的影片类型或找片需求。"
        else "请输入要在电视上搜索的影片名称。"
    private val example = if (aiRecommend) "例如：适合全家看的喜剧电影" else "例如：西游记"
    private val resultLabel = if (aiRecommend) "AI 推荐结果" else "搜索结果"
    private val maxLength = if (aiRecommend) 200 else 100
    private val server = PhoneFormServer(
        parentScope = parentScope,
        submitPath = "/search",
        renderForm = { token, _, error -> page(token, error) },
        savedPage = {
            phoneFormDocument(
                "<main class=panel><h1>已发送</h1><p>请在电视上查看$resultLabel。</p>" +
                    "<p>再次输入请在电视上重新打开二维码。</p></main>",
            )
        },
        onSubmit = { values ->
            val query = values["query"].orEmpty().trim()
            if (query.isBlank() || query.codePointCount(0, query.length) > maxLength) {
                PhoneFormSubmission.Invalid("请输入 1–$maxLength 个字的$label。")
            } else {
                onSubmit(query)?.let { PhoneFormSubmission.Inactive(it) } ?: PhoneFormSubmission.Accepted
            }
        },
        onDelivered = onDelivered,
        onExpired = onExpired,
        closeAfterDelivery = false,
        hostProvider = hostProvider,
        ttlMillis = ttlMillis,
    )

    val isSessionActive: Boolean get() = server.isSessionActive

    fun start(): PhoneSearchSession = PhoneSearchSession(server.start())

    fun stop() = server.stop()

    private fun page(token: String, error: String?): String = phoneFormDocument("""
        <main class="panel" role="dialog" aria-labelledby="title"><h1 id="title">$title</h1>
        <p>$instructions</p>${error?.let { "<p class=error>${it.phoneFormEscape()}</p>" }.orEmpty()}
        <form method="post" action="/search"><input type="hidden" name="token" value="$token">
        <label for="query">$label</label><input id="query" name="query" placeholder="$example" maxlength="$maxLength" required autofocus autocomplete="off">
        <button type="submit">$title</button></form><p>请保持电视停留在扫码窗口。二维码 5 分钟有效。</p></main>
    """.trimIndent())
}
