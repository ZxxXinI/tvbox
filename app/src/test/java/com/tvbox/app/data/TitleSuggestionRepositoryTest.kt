package com.tvbox.app.data

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TitleSuggestionRepositoryTest {
    @Test
    fun sendsOnlyTheKeywordAndReturnsAtMostFiveUniqueTitles() = runBlocking {
        var seen: Request? = null
        val repo = repository(
            """{"code":"A00000","data":[{"name":" 阿甘正传 ","link":"not-a-playback-url"},{"name":"阿甘正传"},{"name":123},{"name":"阿贵正传"},{"name":"片名一"},{"name":"片名二"},{"name":"片名三"},{"name":"片名四"}]}""",
        ) { seen = it }
        assertEquals(
            listOf("阿甘正传", "阿贵正传", "片名一", "片名二", "片名三"),
            repo.suggest(" AGZZ&阿 "),
        )
        val request = checkNotNull(seen)
        assertEquals("suggest.video.iqiyi.com", request.url.host)
        assertEquals(setOf("if", "key"), request.url.queryParameterNames)
        assertEquals("AGZZ&阿", request.url.queryParameter("key"))
        assertNull(request.header("Cookie"))
    }

    @Test
    fun ignoresPosterAndLinkFieldsInTheSuggestionResponse() = runBlocking {
        val repo = repository(
            """{"code":"A00000","data":[
                {"name":"有封面的影片","picture_url":"https://example.test/cover.jpg","link":"https://example.test/watch"},
                {"name":"无封面的影片"},
                {"picture_url":"https://example.test/image.jpg"}
            ]}""",
        )
        assertEquals(listOf("有封面的影片", "无封面的影片"), repo.suggest("title"))
    }

    @Test
    fun unavailableOrMalformedResponsesReturnNoSuggestions() = runBlocking {
        assertEquals(emptyList<String>(), repository("not JSON").suggest("A"))
        assertEquals(emptyList<String>(), repository("""{"code":"A00000","data":[]}""", 503).suggest("A"))
        assertEquals(emptyList<String>(), repository("""{"code":"error","data":[{"name":"不显示"}]}""").suggest("A"))
        assertEquals(emptyList<String>(), repository("x".repeat(128 * 1024 + 1)).suggest("A"))
    }

    private fun repository(
        body: String,
        status: Int = 200,
        onRequest: (Request) -> Unit = {},
    ) = OnlineTitleSuggestionRepository(OkHttpClient.Builder().addInterceptor { chain ->
        onRequest(chain.request())
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("Test response")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }.build())
}
