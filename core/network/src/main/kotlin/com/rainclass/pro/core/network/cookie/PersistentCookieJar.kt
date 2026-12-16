package com.rainclass.pro.core.network.cookie

import com.rainclass.pro.core.model.AccountAuthStore
import com.rainclass.pro.core.model.AccountCredentials
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.StoredCookie
import com.rainclass.pro.core.model.WebLoginCapture
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * Multi-account persistent OkHttp CookieJar backed by [AccountAuthStore].
 *
 * Every account keeps an isolated cookie partition so switching accounts never leaks
 * `sessionid` or `csrftoken` across identities.
 */
class PersistentCookieJar(
    private val authStore: AccountAuthStore,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : CookieJar {

    private val lock = Any()
    private var cachedAccountId: String? = null
    private var cachedCredentials: AccountCredentials? = null

    fun invalidateCache() {
        synchronized(lock) {
            cachedAccountId = null
            cachedCredentials = null
        }
    }

    fun currentCredentials(): AccountCredentials? = synchronized(lock) {
        val activeId = authStore.getActiveAccountId() ?: return null
        if (cachedAccountId == activeId && cachedCredentials != null) {
            return cachedCredentials
        }
        val loaded = authStore.loadCredentials(activeId)
        cachedAccountId = activeId
        cachedCredentials = loaded
        loaded
    }

    fun getCookieValue(name: String): String? = synchronized(lock) {
        val now = nowProvider()
        currentCredentials()?.cookies
            ?.firstOrNull { it.name.equals(name, ignoreCase = true) && !it.isExpired(now) }
            ?.value
            ?.takeIf { it.isNotBlank() }
    }

    fun updateAuthorizationToken(token: String) {
        val cleaned = token.trim()
        if (cleaned.isEmpty()) return
        synchronized(lock) {
            val active = currentCredentials() ?: return
            if (active.authorizationToken == cleaned) return
            val updated = active.copy(
                authorizationToken = cleaned,
                updatedAtMs = nowProvider(),
            )
            authStore.saveCredentials(updated)
            cachedAccountId = updated.accountId
            cachedCredentials = updated
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        synchronized(lock) {
            val activeId = authStore.getActiveAccountId() ?: return
            val now = nowProvider()
            val existing = currentCredentials() ?: AccountCredentials(
                accountId = activeId,
                host = RainHost.fromHost(url.host),
                updatedAtMs = now,
            )

            val merged = existing.cookies
                .filterNot { it.isExpired(now) }
                .associateBy { cookieKey(it.name, it.domain, it.path) }
                .toMutableMap()

            cookies.forEach { cookie ->
                val stored = cookie.toStoredCookie()
                val key = cookieKey(stored.name, stored.domain, stored.path)
                if (stored.isExpired(now) || stored.value.isEmpty()) {
                    merged.remove(key)
                } else {
                    merged[key] = stored
                }
            }

            val updatedCookies = merged.values.toList()
            val nextCsrf = updatedCookies.firstOrNull {
                it.name.equals("csrftoken", ignoreCase = true)
            }?.value ?: existing.csrfToken
            val nextUniversityId = updatedCookies.firstOrNull {
                it.name.equals("uv_id", ignoreCase = true) ||
                    it.name.equals("university_id", ignoreCase = true)
            }?.value ?: existing.universityId

            val updated = existing.copy(
                cookies = updatedCookies,
                csrfToken = nextCsrf,
                universityId = nextUniversityId,
                updatedAtMs = now,
            )
            authStore.saveCredentials(updated)
            cachedAccountId = activeId
            cachedCredentials = updated
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(lock) {
        val credentials = currentCredentials() ?: return emptyList()
        val now = nowProvider()
        val valid = credentials.cookies.filterNot { it.isExpired(now) }

        if (valid.size != credentials.cookies.size) {
            val pruned = credentials.copy(cookies = valid, updatedAtMs = now)
            authStore.saveCredentials(pruned)
            cachedCredentials = pruned
        }

        valid.mapNotNull { stored ->
            if (!matchesUrl(stored, url)) return@mapNotNull null
            stored.toOkHttpCookie()
        }
    }

    companion object {
        private fun cookieKey(name: String, domain: String, path: String): String =
            "${name.lowercase()}|${domain.lowercase().trimStart('.')}|$path"

        fun matchesUrl(cookie: StoredCookie, url: HttpUrl): Boolean {
            if (cookie.secure && !url.isHttps) return false
            val requestHost = url.host.lowercase()
            val cookieDomain = cookie.domain.lowercase().trimStart('.')
            val domainMatches = if (cookie.hostOnly) {
                requestHost == cookieDomain
            } else {
                requestHost == cookieDomain || requestHost.endsWith(".$cookieDomain")
            }
            if (!domainMatches) return false

            val requestPath = url.encodedPath
            val cookiePath = cookie.path.ifBlank { "/" }
            return requestPath == cookiePath ||
                requestPath.startsWith(if (cookiePath.endsWith("/")) cookiePath else "$cookiePath/")
        }

        /**
         * Parses `CookieManager.getCookie(url)` (`k1=v1; k2=v2`) into durable [StoredCookie] entries.
         */
        fun parseRawCookieHeader(
            host: RainHost,
            rawCookieHeader: String,
            nowMs: Long = System.currentTimeMillis(),
            explicitDomain: String? = null,
            hostOnly: Boolean = false,
        ): List<StoredCookie> {
            if (rawCookieHeader.isBlank()) return emptyList()
            val defaultExpiry = nowMs + 30L * 24L * 60L * 60L * 1000L
            val seen = LinkedHashMap<String, StoredCookie>()
            rawCookieHeader.split(';').forEach { segment ->
                val trimmed = segment.trim()
                val eqIdx = trimmed.indexOf('=')
                if (eqIdx <= 0) return@forEach
                val name = trimmed.substring(0, eqIdx).trim()
                val value = trimmed.substring(eqIdx + 1).trim()
                if (name.isEmpty() || value.isEmpty()) return@forEach
                // Scope to `.yuketang.cn` for yuketang subdomains so CDN/API subdomains work cleanly.
                val domain = explicitDomain?.trim()?.takeIf { it.isNotBlank() }
                    ?: if (host.host.endsWith("yuketang.cn", ignoreCase = true)) {
                        "yuketang.cn"
                    } else {
                        host.host
                    }
                seen[name.lowercase()] = StoredCookie(
                    name = name,
                    value = value,
                    domain = domain,
                    path = "/",
                    expiresAtMs = defaultExpiry,
                    secure = false,
                    httpOnly = false,
                    hostOnly = hostOnly,
                )
            }
            return seen.values.toList()
        }

        fun buildCredentialsFromCapture(
            accountId: String,
            capture: WebLoginCapture,
            nowMs: Long = System.currentTimeMillis(),
            explicitDomain: String? = null,
            hostOnly: Boolean = false,
        ): AccountCredentials {
            val cookies = parseRawCookieHeader(
                host = capture.host,
                rawCookieHeader = capture.rawCookieHeader,
                nowMs = nowMs,
                explicitDomain = explicitDomain,
                hostOnly = hostOnly,
            )
            val csrf = cookies.firstOrNull { it.name.equals("csrftoken", ignoreCase = true) }?.value.orEmpty()
            val uvId = cookies.firstOrNull {
                it.name.equals("uv_id", ignoreCase = true) ||
                    it.name.equals("university_id", ignoreCase = true)
            }?.value.orEmpty()
            return AccountCredentials(
                accountId = accountId,
                host = capture.host,
                cookies = cookies,
                authorizationToken = capture.authorizationToken.trim(),
                csrfToken = csrf,
                universityId = uvId,
                updatedAtMs = nowMs,
            )
        }
    }
}

internal fun Cookie.toStoredCookie(): StoredCookie = StoredCookie(
    name = name,
    value = value,
    domain = domain,
    path = path,
    expiresAtMs = expiresAt,
    secure = secure,
    httpOnly = httpOnly,
    hostOnly = hostOnly,
)

internal fun StoredCookie.toOkHttpCookie(): Cookie? = runCatching {
    val builder = Cookie.Builder()
        .name(name)
        .value(value)
        .path(path.ifBlank { "/" })
        .expiresAt(expiresAtMs)
    val cleanDomain = domain.trimStart('.')
    if (hostOnly) {
        builder.hostOnlyDomain(cleanDomain)
    } else {
        builder.domain(cleanDomain)
    }
    if (secure) builder.secure()
    if (httpOnly) builder.httpOnly()
    builder.build()
}.getOrNull()
