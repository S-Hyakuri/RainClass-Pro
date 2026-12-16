package com.rainclass.pro.core.network.interceptor

import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.network.clock.ServerClockSynchronizer
import com.rainclass.pro.core.network.cookie.PersistentCookieJar
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Rewrites API request host to the currently active [RainHost] so switching between
 * Changjiang / Pro / Standard Rain Classroom accounts works without rebuilding Retrofit.
 * When a Debug local simulator override URL is configured (e.g. `http://127.0.0.1:8787/`),
 * rewrites scheme, host, and port transparently to the simulator server.
 * Localhost test servers (`127.0.0.1` / `localhost` / `10.0.2.2`) are never rewritten to remote hosts.
 */
class DynamicHostInterceptor(
    private val activeHostProvider: () -> RainHost,
    private val endpointOverrideProvider: () -> String? = { null },
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val host = original.url.host
        val isLocalTest = host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2"
        if (isLocalTest) return chain.proceed(original)

        val isRainHost = RainHost.entries.any { it.host.equals(host, ignoreCase = true) }
        if (!isRainHost) return chain.proceed(original)

        val overrideUrl = endpointOverrideProvider()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.toHttpUrlOrNull()
        if (overrideUrl != null) {
            val rewritten = original.url.newBuilder()
                .scheme(overrideUrl.scheme)
                .host(overrideUrl.host)
                .port(overrideUrl.port)
                .build()
            return chain.proceed(original.newBuilder().url(rewritten).build())
        }

        val targetHost = activeHostProvider().host
        if (host.equals(targetHost, ignoreCase = true)) return chain.proceed(original)

        val rewrittenUrl = original.url.newBuilder()
            .host(targetHost)
            .build()
        return chain.proceed(original.newBuilder().url(rewrittenUrl).build())
    }
}

/**
 * Injects Rain Classroom web headers (`xtbz`, `X-CSRFToken`, `Origin`, `Referer`, `university-id`,
 * optional `Authorization`) while strictly keeping `POST /api/v3/activities/received/` pure Web Cookie
 * (never sending `x-client: app`). Also captures `Set-Auth` response headers into encrypted vault.
 */
class ChangjiangHeaderInterceptor(
    private val cookieJar: PersistentCookieJar,
    private val activeHostProvider: () -> RainHost,
    private val endpointOverrideProvider: () -> String? = { null },
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath
        val overrideUrl = endpointOverrideProvider()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.toHttpUrlOrNull()
        val origin = if (overrideUrl != null) {
            "${overrideUrl.scheme}://${overrideUrl.host}:${overrideUrl.port}"
        } else {
            "https://${activeHostProvider().host}"
        }

        val isReceivedFeed = path.contains("/api/v3/activities/received", ignoreCase = true)
        val isApiPath = path.startsWith("/api/") || path.startsWith("/v2/api/") || path.startsWith("/mooc-api/")

        val builder = original.newBuilder()
            .header("User-Agent", DESKTOP_CHROME_UA)
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("Referer", "$origin/v2/web/index")

        if (isApiPath) {
            builder.header("Origin", origin)
            if (original.header("xtbz").isNullOrBlank()) {
                builder.header("xtbz", "ykt")
            }
        }

        // Strict protocol rule: /api/v3/activities/received/ must NOT carry `x-client`
        if (isReceivedFeed) {
            builder.removeHeader("x-client")
        }

        val credentials = cookieJar.currentCredentials()
        val csrf = cookieJar.getCookieValue("csrftoken") ?: credentials?.csrfToken.orEmpty()
        if (csrf.isNotBlank() && original.method in MUTATING_METHODS) {
            builder.header("X-CSRFToken", csrf)
        }

        val uvId = cookieJar.getCookieValue("uv_id")
            ?: cookieJar.getCookieValue("university_id")
            ?: credentials?.universityId.orEmpty()
        if (uvId.isNotBlank() && isApiPath) {
            builder.header("university-id", uvId)
            builder.header("uv-id", uvId)
        }

        val authToken = credentials?.authorizationToken.orEmpty()
        if (authToken.isNotBlank() && original.header("Authorization").isNullOrBlank() && !isReceivedFeed && isApiPath) {
            val headerVal = if (authToken.startsWith("Bearer ", ignoreCase = true)) {
                authToken
            } else {
                "Bearer $authToken"
            }
            builder.header("Authorization", headerVal)
        }

        val response = chain.proceed(builder.build())
        val setAuth = response.header("Set-Auth")
        if (!setAuth.isNullOrBlank()) {
            cookieJar.updateAuthorizationToken(setAuth)
        }
        return response
    }

    companion object {
        const val DESKTOP_CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private val MUTATING_METHODS = setOf("POST", "PUT", "PATCH", "DELETE")
    }
}

/**
 * Intercepts non-cached 2xx API responses and feeds their HTTP `Date` header into
 * [ServerClockSynchronizer].
 */
class ServerClockInterceptor(
    private val clockSynchronizer: ServerClockSynchronizer,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val sentAt = nowProvider()
        val response = chain.proceed(request)
        val receivedAt = nowProvider()

        val path = request.url.encodedPath
        val isApiPath = path.startsWith("/api/") || path.startsWith("/v2/api/") || path.startsWith("/mooc-api/")
        val isCacheOnly = response.cacheResponse != null && response.networkResponse == null
        if (isApiPath && response.isSuccessful && !isCacheOnly) {
            clockSynchronizer.recordHttpDateHeader(
                httpDateHeader = response.header("Date"),
                requestSentAtMs = sentAt,
                responseReceivedAtMs = receivedAt,
            )
        }
        return response
    }
}
