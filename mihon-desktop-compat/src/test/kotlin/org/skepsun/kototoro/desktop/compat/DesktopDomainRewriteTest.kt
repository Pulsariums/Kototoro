package org.skepsun.kototoro.desktop.compat

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.skepsun.kototoro.source.host.HostDomainRewrites

class DesktopDomainRewriteTest {

    private val hosts = listOf("old.example", "legacy.example", "mirror.example")

    @AfterEach
    fun clearTargets() {
        hosts.forEach { HostDomainRewrites.set(it, null) }
    }

    /** The request as the chain after the rewrite interceptor receives it. */
    private fun sent(url: String, headers: Map<String, String> = emptyMap()): Request {
        val client = OkHttpClient.Builder()
            .addInterceptor(DesktopDomainRewriteInterceptor())
            .addInterceptor { chain ->
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK").body("fixture".toResponseBody()).build()
            }
            .build()
        val request = Request.Builder().url(url).apply { headers.forEach { (name, value) -> header(name, value) } }.build()
        return client.newCall(request).execute().use { it.request }
    }

    @Test
    fun `declared host follows the override with its path and query`() {
        HostDomainRewrites.set("old.example", "https://mirror.example")
        val request = sent("https://old.example/en/title/1?page=2")
        assertEquals("https", request.url.scheme)
        assertEquals("mirror.example", request.url.host)
        assertEquals(443, request.url.port)
        assertEquals("/en/title/1", request.url.encodedPath)
        assertEquals("page=2", request.url.encodedQuery)
    }

    @Test
    fun `explicit target port is kept`() {
        HostDomainRewrites.set("old.example", "https://mirror.example:8443")
        val request = sent("https://old.example/en")
        assertEquals("mirror.example", request.url.host)
        assertEquals(8443, request.url.port)
    }

    @Test
    fun `plain http target is not used`() {
        // HostDomain only ever stores an https target; this guards the interceptor if that changes.
        HostDomainRewrites.set("old.example", "http://mirror.example")
        val request = sent("https://old.example/en")
        assertEquals("old.example", request.url.host)
    }

    @Test
    fun `host without an override is untouched`() {
        HostDomainRewrites.set("legacy.example", "https://mirror.example")
        val request = sent("https://old.example/en")
        assertEquals("old.example", request.url.host)
    }

    @Test
    fun `referer and origin naming the declared host move with it`() {
        HostDomainRewrites.set("old.example", "https://mirror.example")
        val request = sent(
            "https://old.example/img/1.jpg",
            mapOf(
                "Referer" to "https://old.example/en/title/1",
                "Origin" to "https://old.example",
            ),
        )
        assertEquals("https://mirror.example/img/1.jpg", request.url.toString())
        assertEquals("https://mirror.example/en/title/1", request.header("Referer"))
        assertEquals("https://mirror.example", request.header("Origin"))
    }

    @Test
    fun `foreign referer is left alone`() {
        HostDomainRewrites.set("old.example", "https://mirror.example")
        val request = sent(
            "https://old.example/img/1.jpg",
            mapOf("Referer" to "https://elsewhere.example/page"),
        )
        assertEquals("https://elsewhere.example/page", request.header("Referer"))
    }

    @Test
    fun `cleared override restores the declared host`() {
        HostDomainRewrites.set("old.example", "https://mirror.example")
        HostDomainRewrites.set("old.example", null)
        assertNull(HostDomainRewrites.target("old.example"))
        val request = sent("https://old.example/en")
        assertEquals("old.example", request.url.host)
    }
}
