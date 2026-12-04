package org.skepsun.kototoro.desktop.compat

import eu.kanade.tachiyomi.network.NetworkHelper
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import org.skepsun.kototoro.source.host.HostDomainRewrites

/**
 * Sends requests for an extension's declared host to the address configured in its settings
 * ([HostDomainRewrites]). The host's `HostDomain` writes the target, and this is the desktop counterpart of the iOS
 * `DomainRewriteInterceptor`: first in the chain, so cookies, the web-challenge handler and the source's own
 * interceptors all see the new host. It covers the addresses that no field write reaches — absolute URLs the
 * extension builds itself and library entries saved under the old host.
 *
 * Only `https` targets are used: an address change must never move cookies or a session over plaintext.
 */
internal class DesktopDomainRewriteInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val target = HostDomainRewrites.target(request.url.host)?.toHttpUrlOrNull()
            ?: return chain.proceed(request)
        if (target.scheme != "https") return chain.proceed(request)
        val builder = request.newBuilder().url(request.url.moved(target))
        // A Referer/Origin that named the declared host must name the new one too, or the mirror rejects the request.
        for (name in listOf("Referer", "Origin")) {
            val value = request.header(name)?.toHttpUrlOrNull() ?: continue
            if (value.host.equals(request.url.host, ignoreCase = true)) {
                builder.header(name, value.moved(target).toString().let { if (name == "Origin") it.trimEnd('/') else it })
            }
        }
        return chain.proceed(builder.build())
    }

    /** Replaces the origin only; the path and query stay, and an explicit target port is kept. */
    private fun HttpUrl.moved(target: HttpUrl): HttpUrl = newBuilder()
        .scheme(target.scheme)
        .host(target.host)
        .port(target.port)
        .build()
}

/**
 * Puts [DesktopDomainRewriteInterceptor] at the head of the SDK client and marks the rewrite installed, so `HostDomain`
 * accepts an override whose `baseUrl` field cannot be rewritten. Extensions use `network.client` or derive their own
 * with `newBuilder()`, which keeps the interceptor; `NetworkHelper` exposes no client setter, so the pinned lazy
 * delegates are replaced the same way the proxy and challenge installers do.
 */
internal fun installDesktopDomainRewrite(helper: NetworkHelper): OkHttpClient {
    val builder = helper.client.newBuilder()
    builder.interceptors().add(0, DesktopDomainRewriteInterceptor())
    val client = replaceSdkClient(helper, builder.build())
    HostDomainRewrites.installed = true
    return client
}
