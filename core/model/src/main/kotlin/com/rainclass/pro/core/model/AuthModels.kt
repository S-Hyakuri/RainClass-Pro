package com.rainclass.pro.core.model

/**
 * Authenticated Rain Classroom user identity stored in Room (non-secret metadata).
 * Secret session cookies and tokens are kept exclusively in EncryptedSharedPreferences.
 */
data class AccountProfile(
    val accountId: String,
    val userId: String,
    val host: RainHost = RainHost.CHANGJIANG,
    val displayName: String,
    val schoolName: String = "",
    val studentNumber: String = "",
    val avatarUrl: String = "",
    val universityId: String = "",
    val isActive: Boolean = false,
    val sessionValid: Boolean = true,
    val lastVerifiedAtMs: Long = 0L,
) {
    val secondaryLine: String
        get() = listOf(schoolName, studentNumber)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { host.displayName }

    companion object {
        fun buildAccountId(host: RainHost, userId: String): String = "${host.host}:$userId"
    }
}

/**
 * Pure Kotlin serializable representation of an HTTP Cookie stored per account.
 */
data class StoredCookie(
    val name: String,
    val value: String,
    val domain: String,
    val path: String = "/",
    val expiresAtMs: Long = Long.MAX_VALUE,
    val secure: Boolean = false,
    val httpOnly: Boolean = false,
    val hostOnly: Boolean = false,
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = expiresAtMs <= nowMs
}

/**
 * Encrypted per-account credential bundle persisted in EncryptedSharedPreferences.
 */
data class AccountCredentials(
    val accountId: String,
    val host: RainHost = RainHost.CHANGJIANG,
    val cookies: List<StoredCookie> = emptyList(),
    val authorizationToken: String = "",
    val csrfToken: String = "",
    val universityId: String = "",
    val updatedAtMs: Long = 0L,
) {
    fun hasSessionCookie(nowMs: Long = System.currentTimeMillis()): Boolean =
        cookies.any {
            it.name.equals("sessionid", ignoreCase = true) &&
                it.value.isNotBlank() &&
                !it.isExpired(nowMs)
        }
}

/**
 * Pure Kotlin vault contract decoupling :core:network from Android's EncryptedSharedPreferences
 * implementation in :core:database.
 */
interface AccountAuthStore {
    fun getActiveAccountId(): String?
    fun setActiveAccountId(accountId: String?)
    fun loadCredentials(accountId: String): AccountCredentials?
    fun saveCredentials(credentials: AccountCredentials)
    fun clearCredentials(accountId: String)
    fun loadAllAccountIds(): Set<String>
}

/**
 * Raw credential payload captured from the one-shot disposable login WebView before destruction.
 */
data class WebLoginCapture(
    val host: RainHost,
    val rawCookieHeader: String,
    val authorizationToken: String = "",
)
