package com.tvbox.app.data

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

class FeedbackRepositoryTest {
    @Test fun feedbackUsesHttpsOutsideLocalDebug() {
        assertNull(feedbackBaseUrl("", false))
        assertNull(feedbackBaseUrl("http://10.0.2.2:8870/feedback/", false))
        assertNull(feedbackBaseUrl("http://203.0.113.5/feedback/", true))
        assertEquals("http://10.0.2.2:8870/feedback/",
            feedbackBaseUrl("http://10.0.2.2:8870/feedback", true).toString())
    }

    @Test fun feedbackAcceptsOnlyBareFormBaseAndSharesItsOriginWithApi() {
        assertNull(feedbackBaseUrl("https://user@feedback.example/feedback/", false))
        assertNull(feedbackBaseUrl("https://feedback.example/feedback/?a=1", false))
        assertNull(feedbackBaseUrl("https://feedback.example/private/", false))
        val base = feedbackBaseUrl("https://feedback.example/feedback", false)
        assertEquals("https://feedback.example/feedback/api/submit", base?.resolve("api/submit").toString())
        val repository = FeedbackRepository(base)
        assertEquals("https://feedback.example/feedback/?version=1.5.3&mode=tv",
            repository.formUrl(FeedbackMetadata("1.5.3", "tv")))
    }

    @Test fun feedbackSendsOnlyTheDisplayedMetadataAndFormFields() = runBlocking {
        val token = "a".repeat(24)
        val base = feedbackBaseUrl("https://feedback.example/feedback/", false)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val (code, body) = when (request.url.encodedPath) {
                "/feedback/api/captcha" -> {
                    assertEquals("GET", request.method)
                    200 to """{"token":"$token","image":"mock-image"}"""
                }
                else -> {
                    assertEquals("/feedback/api/submit", request.url.encodedPath)
                    assertEquals("POST", request.method)
                    val buffer = Buffer()
                    requireNotNull(request.body).writeTo(buffer)
                    val payload = Json.parseToJsonElement(buffer.readUtf8()).jsonObject
                    assertEquals(setOf("type", "body", "contact", "token", "answer", "version", "mode"), payload.keys)
                    assertEquals("\"tv\"", payload["type"].toString())
                    assertEquals("\"1.5.3\"", payload["version"].toString())
                    201 to """{"ticket":"FB-1234567890ABCDEF"}"""
                }
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("Test")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val repository = FeedbackRepository(base, client)
        val challenge = repository.captcha()
        assertEquals(token, challenge.token)
        assertEquals("FB-1234567890ABCDEF", repository.submit(
            FeedbackType.Television, "No sound", "", challenge, "23456", FeedbackMetadata("1.5.3", "tv"),
        ))
    }

    @Test fun feedbackRateLimitHasARecognizableFailure() = runBlocking {
        val base = feedbackBaseUrl("https://feedback.example/feedback/", false)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(429).message("Too many")
                .body("".toResponseBody()).build()
        }.build()
        try {
            FeedbackRepository(base, client).captcha()
            fail("Expected rate limit failure")
        } catch (error: FeedbackFailure) {
            assertEquals("rate", error.error)
        }
    }
}
