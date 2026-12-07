package com.tvbox.app.data

import kotlinx.coroutines.CoroutineScope

internal fun tvSourcePhoneForm(
    scope: CoroutineScope,
    onSubmit: suspend (String) -> PhoneFormSubmission,
    onExpired: suspend () -> Unit,
    hostProvider: () -> String = ::phoneFormLocalAddress,
    localFile: Boolean = false,
): PhoneFormServer {
    val field = if (localFile) "path" else "address"
    val title = if (localFile) "导入本地电视源" else "添加电视源"
    val instructions = if (localFile) "请输入文件在电视上的完整路径。"
        else "请输入 M3U、TXT 或 FongMi JSON 电视频道列表地址。"
    val label = if (localFile) "文件路径" else "订阅地址"
    val inputType = if (localFile) "text" else "url"
    val example = if (localFile) {
        "<p>路径示例<br><code style=\"overflow-wrap:anywhere\">$LOCAL_TV_SOURCE_PATH_EXAMPLE</code></p>"
    } else ""
    val confirmation = if (localFile) "请在电视上查看读取结果。" else "请在电视上查看验证结果并选择分组。"
    return PhoneFormServer(
        parentScope = scope,
        submitPath = "/tv-source",
        renderForm = { token, fields, error ->
            phoneFormDocument(
                """
                <main class="panel" role="dialog" aria-labelledby="title">
                  <h1 id="title">$title</h1>
                  <p>$instructions</p>
                  ${error?.let { "<p class=error>${it.phoneFormEscape()}</p>" }.orEmpty()}
                  <form method="post" action="/tv-source">
                    <input type="hidden" name="token" value="$token">
                    <label for="$field">$label</label>
                    <input id="$field" name="$field" type="$inputType" autocapitalize="off" autocomplete="off" spellcheck="false"
                           value="${fields[field].orEmpty().phoneFormEscape()}" maxlength="2048" required>
                    $example
                    <button type="submit">发送到电视</button>
                  </form>
                </main>
                """.trimIndent(),
            )
        },
        savedPage = {
            phoneFormDocument("<main class=panel><h1>已发送</h1><p>$confirmation</p></main>")
        },
        onSubmit = { fields ->
            val value = fields[field].orEmpty().trim()
            if (localFile) {
                if (normalizeLocalTvSourcePath(value) == null) PhoneFormSubmission.Invalid(LOCAL_TV_SOURCE_PATH_HINT)
                else onSubmit(value)
            } else {
                val url = normalizeTvSubscriptionUrl(value)
                if (url == null) PhoneFormSubmission.Invalid("请输入有效的 HTTP(S) 订阅地址。")
                else onSubmit(url)
            }
        },
        onExpired = onExpired,
        hostProvider = hostProvider,
    )
}
