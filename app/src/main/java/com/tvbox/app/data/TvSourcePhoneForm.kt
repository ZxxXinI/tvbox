package com.tvbox.app.data

import kotlinx.coroutines.CoroutineScope

internal fun tvSourcePhoneForm(
    scope: CoroutineScope,
    onSubmit: suspend (String) -> PhoneFormSubmission,
    onExpired: suspend () -> Unit,
    hostProvider: () -> String = ::phoneFormLocalAddress,
): PhoneFormServer = PhoneFormServer(
    parentScope = scope,
    submitPath = "/tv-source",
    renderForm = { token, fields, error ->
        phoneFormDocument(
            """
            <main class="panel" role="dialog" aria-labelledby="title">
              <h1 id="title">添加电视源</h1>
              <p>请输入用于电视直播的 M3U 频道列表地址。</p>
              ${error?.let { "<p class=error>${it.phoneFormEscape()}</p>" }.orEmpty()}
              <form method="post" action="/tv-source">
                <input type="hidden" name="token" value="$token">
                <label for="address">订阅地址</label>
                <input id="address" name="address" type="url" inputmode="url" autocapitalize="off"
                       value="${fields["address"].orEmpty().phoneFormEscape()}" maxlength="2048" required>
                <button type="submit">发送到电视</button>
              </form>
            </main>
            """.trimIndent(),
        )
    },
    savedPage = {
        phoneFormDocument("<main class=panel><h1>已发送</h1><p>请在电视上查看验证结果并选择分组。</p></main>")
    },
    onSubmit = { fields ->
        val url = normalizeTvSubscriptionUrl(fields["address"].orEmpty())
        if (url == null) PhoneFormSubmission.Invalid("请输入有效的 HTTP(S) 订阅地址。")
        else onSubmit(url)
    },
    onExpired = onExpired,
    hostProvider = hostProvider,
)
