package com.rainclass.pro.core.database.vault

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.rainclass.pro.core.model.AccountAuthStore
import com.rainclass.pro.core.model.AccountCredentials
import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AiProfileStore
import com.rainclass.pro.core.model.AiProviderPreset
import com.rainclass.pro.core.model.AiReasoningEffort
import com.rainclass.pro.core.model.AppVisualStyle
import com.rainclass.pro.core.model.ClassroomAlertTone
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.SimulatorConfig
import com.rainclass.pro.core.model.StoredCookie
import com.rainclass.pro.core.model.ThemeMode
import com.rainclass.pro.core.model.ThemePreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class StoredCookieDto(
    val name: String,
    val value: String,
    val domain: String,
    val path: String = "/",
    val expiresAtMs: Long = Long.MAX_VALUE,
    val secure: Boolean = false,
    val httpOnly: Boolean = false,
    val hostOnly: Boolean = false,
)

@Serializable
internal data class AccountCredentialsDto(
    val accountId: String,
    val host: String,
    val cookies: List<StoredCookieDto> = emptyList(),
    val authorizationToken: String = "",
    val csrfToken: String = "",
    val universityId: String = "",
    val updatedAtMs: Long = 0L,
)

@Serializable
internal data class AiModelCapabilityMetaDto(
    // Legacy false also meant a partial supported_parameters list. Only trust explicit negatives.
    val explicitNegative: Boolean = false,
    val reasoningSupported: Boolean? = null,
    val supportedReasoningLevels: List<String> = emptyList(),
    val supportsVision: Boolean? = null,
    val fetchFailed: Boolean = false,
)

@Serializable
internal data class AiProfileDto(
    val id: String,
    val name: String,
    val baseUrl: String,
    val model: String,
    val supportsVision: Boolean = true,
    val thinkingEnabled: Boolean = true,
    val providerId: String = "custom",
    val useToolCalling: Boolean = true,
    val reasoningEffort: String = AiReasoningEffort.AUTO.id,
    val temperature: Float = 0.2f,
    val maxTokens: Int = 0,
    val models: List<String> = emptyList(),
    val modelDisplayNames: Map<String, String> = emptyMap(),
    val modelCapabilities: Map<String, AiModelCapabilityMetaDto> = emptyMap(),
)

internal object AiProfileCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeList(profiles: List<AiProfile>): String = json.encodeToString(
        profiles.map {
            AiProfileDto(
                id = it.id,
                name = it.name,
                baseUrl = it.baseUrl,
                model = it.effectiveModel,
                supportsVision = it.supportsVision,
                thinkingEnabled = it.thinkingEnabled,
                providerId = it.providerId,
                useToolCalling = it.useToolCalling,
                reasoningEffort = it.reasoningEffort.id,
                temperature = it.temperature,
                maxTokens = it.maxTokens,
                models = it.configuredModels,
                modelDisplayNames = it.modelDisplayNames
                    .mapNotNull { (k, v) ->
                        val ck = k.trim()
                        val cv = v.trim()
                        if (ck.isNotEmpty() && cv.isNotEmpty() && cv != ck) ck to cv else null
                    }
                    .toMap(),
                modelCapabilities = it.modelCapabilities
                    .mapNotNull { (k, v) ->
                        val ck = k.trim()
                        if (ck.isNotEmpty()) {
                            ck to AiModelCapabilityMetaDto(
                                explicitNegative = v.reasoningSupported == false,
                                reasoningSupported = v.reasoningSupported,
                                supportedReasoningLevels = v.supportedReasoningLevels.map { lvl -> lvl.id },
                                supportsVision = v.supportsVision,
                                fetchFailed = v.fetchFailed,
                            )
                        } else {
                            null
                        }
                    }
                    .toMap(),
            )
        },
    )

    fun decodeList(raw: String, hasKeyLookup: (String) -> Boolean): List<AiProfile> = runCatching {
        json.decodeFromString<List<AiProfileDto>>(raw).map { dto ->
            val mergedModels = buildList {
                dto.models.forEach { m -> m.trim().takeIf { it.isNotEmpty() && it !in this }?.let { add(it) } }
                dto.model.trim().takeIf { it.isNotEmpty() && it !in this }?.let { add(it) }
            }
            AiProfile(
                id = dto.id,
                name = dto.name,
                baseUrl = dto.baseUrl,
                model = dto.model.trim().ifBlank { mergedModels.firstOrNull().orEmpty() },
                supportsVision = dto.supportsVision,
                thinkingEnabled = dto.thinkingEnabled,
                hasApiKey = hasKeyLookup(dto.id),
                providerId = dto.providerId,
                useToolCalling = dto.useToolCalling,
                reasoningEffort = AiReasoningEffort.fromId(dto.reasoningEffort),
                temperature = dto.temperature,
                // Migrate legacy 0.4.0/0.4.1 hardcoded 4096 cap -> 0 (unbounded native model budget)
                maxTokens = if (dto.maxTokens == 4096) 0 else dto.maxTokens,
                models = mergedModels,
                modelDisplayNames = dto.modelDisplayNames
                    .mapNotNull { (k, v) ->
                        val ck = k.trim()
                        val cv = v.trim()
                        if (ck.isNotEmpty() && cv.isNotEmpty()) ck to cv else null
                    }
                    .toMap(),
                modelCapabilities = dto.modelCapabilities
                    .mapNotNull { (k, v) ->
                        val ck = k.trim()
                        if (ck.isNotEmpty()) {
                            ck to com.rainclass.pro.core.model.AiModelCapabilityMeta(
                                reasoningSupported = v.reasoningSupported?.takeIf { it || v.explicitNegative },
                                supportedReasoningLevels = v.supportedReasoningLevels.mapNotNull { rawId ->
                                    AiReasoningEffort.entries.firstOrNull { e -> e.id.equals(rawId, ignoreCase = true) }
                                }.distinct(),
                                supportsVision = v.supportsVision,
                                fetchFailed = v.fetchFailed,
                            )
                        } else {
                            null
                        }
                    }
                    .toMap(),
            )
        }
    }.getOrDefault(emptyList())
}

internal object CredentialCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(credentials: AccountCredentials): String {
        val dto = AccountCredentialsDto(
            accountId = credentials.accountId,
            host = credentials.host.host,
            cookies = credentials.cookies.map {
                StoredCookieDto(
                    name = it.name,
                    value = it.value,
                    domain = it.domain,
                    path = it.path,
                    expiresAtMs = it.expiresAtMs,
                    secure = it.secure,
                    httpOnly = it.httpOnly,
                    hostOnly = it.hostOnly,
                )
            },
            authorizationToken = credentials.authorizationToken,
            csrfToken = credentials.csrfToken,
            universityId = credentials.universityId,
            updatedAtMs = credentials.updatedAtMs,
        )
        return json.encodeToString(dto)
    }

    fun decode(raw: String): AccountCredentials? = runCatching {
        val dto = json.decodeFromString<AccountCredentialsDto>(raw)
        AccountCredentials(
            accountId = dto.accountId,
            host = RainHost.fromHost(dto.host),
            cookies = dto.cookies.map {
                StoredCookie(
                    name = it.name,
                    value = it.value,
                    domain = it.domain,
                    path = it.path,
                    expiresAtMs = it.expiresAtMs,
                    secure = it.secure,
                    httpOnly = it.httpOnly,
                    hostOnly = it.hostOnly,
                )
            },
            authorizationToken = dto.authorizationToken,
            csrfToken = dto.csrfToken,
            universityId = dto.universityId,
            updatedAtMs = dto.updatedAtMs,
        )
    }.getOrNull()
}

/**
 * Hardware-backed AES-256 EncryptedSharedPreferences vault storing per-account Rain Classroom
 * session cookies, CSRF tokens, and user preferences cleanly outside WebView storage.
 */
class EncryptedAccountVault(
    context: Context,
) : AccountAuthStore, AiProfileStore {

    private val lock = Any()
    private val prefs: SharedPreferences = openEncryptedPrefs(context.applicationContext)

    override fun getActiveAccountId(): String? = synchronized(lock) {
        prefs.getString(KEY_ACTIVE_ACCOUNT_ID, null)?.takeIf { it.isNotBlank() }
    }

    override fun setActiveAccountId(accountId: String?) {
        synchronized(lock) {
            prefs.edit().apply {
                if (accountId.isNullOrBlank()) {
                    remove(KEY_ACTIVE_ACCOUNT_ID)
                } else {
                    putString(KEY_ACTIVE_ACCOUNT_ID, accountId)
                }
            }.apply()
        }
    }

    override fun loadCredentials(accountId: String): AccountCredentials? = synchronized(lock) {
        val raw = prefs.getString(credKey(accountId), null) ?: return null
        CredentialCodec.decode(raw)
    }

    override fun saveCredentials(credentials: AccountCredentials) {
        synchronized(lock) {
            val encoded = CredentialCodec.encode(credentials)
            val ids = (prefs.getStringSet(KEY_ACCOUNT_IDS, emptySet()) ?: emptySet()) + credentials.accountId
            prefs.edit()
                .putString(credKey(credentials.accountId), encoded)
                .putStringSet(KEY_ACCOUNT_IDS, ids)
                .apply()
        }
    }

    override fun clearCredentials(accountId: String) {
        synchronized(lock) {
            val ids = (prefs.getStringSet(KEY_ACCOUNT_IDS, emptySet()) ?: emptySet()) - accountId
            val active = prefs.getString(KEY_ACTIVE_ACCOUNT_ID, null)
            prefs.edit().apply {
                remove(credKey(accountId))
                putStringSet(KEY_ACCOUNT_IDS, ids)
                if (active == accountId) {
                    remove(KEY_ACTIVE_ACCOUNT_ID)
                }
            }.apply()
        }
    }

    override fun loadAllAccountIds(): Set<String> = synchronized(lock) {
        (prefs.getStringSet(KEY_ACCOUNT_IDS, emptySet()) ?: emptySet()).toSet()
    }

    // One encrypted bookmark per account. No course content or attachment URLs.
    fun loadReadingPosition(owner: String): Pair<String, Int>? = synchronized(lock) {
        val revision = prefs.getString("reader_revision:$owner", null) ?: return@synchronized null
        revision to prefs.getInt("reader_page:$owner", 1)
    }

    fun saveReadingPosition(owner: String, revision: String, page: Int) = synchronized(lock) {
        prefs.edit().putString("reader_revision:$owner", revision).putInt("reader_page:$owner", page).apply()
    }

    fun clearReadingPosition(owner: String) = synchronized(lock) {
        prefs.edit().remove("reader_revision:$owner").remove("reader_page:$owner").apply()
    }

    fun loadThemePreferences(): ThemePreferences = synchronized(lock) {
        val styleId = prefs.getString(KEY_THEME_STYLE, AppVisualStyle.DEFAULT.id)
        val modeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        val dynamicColor = prefs.getBoolean(KEY_THEME_DYNAMIC, true)
        val mode = runCatching { ThemeMode.valueOf(modeName ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
        ThemePreferences(mode = mode, dynamicColor = dynamicColor)
            .selectTheme(styleId ?: AppVisualStyle.DEFAULT.id)
    }

    fun saveThemePreferences(preferences: ThemePreferences) {
        synchronized(lock) {
            prefs.edit()
                .putString(KEY_THEME_STYLE, preferences.effectiveThemeId)
                .putString(KEY_THEME_MODE, preferences.mode.name)
                .putBoolean(KEY_THEME_DYNAMIC, preferences.dynamicColor)
                .apply()
        }
    }

    fun loadNotifyEnabled(): Boolean = synchronized(lock) {
        prefs.getBoolean(KEY_NOTIFY_ENABLED, true)
    }

    fun saveNotifyEnabled(enabled: Boolean) {
        synchronized(lock) {
            prefs.edit().putBoolean(KEY_NOTIFY_ENABLED, enabled).apply()
        }
    }

    fun loadNotifyVolume(): Float = synchronized(lock) {
        prefs.getFloat(KEY_NOTIFY_VOLUME, 0.7f)
    }

    fun saveNotifyVolume(volume: Float) {
        synchronized(lock) {
            prefs.edit().putFloat(KEY_NOTIFY_VOLUME, volume).apply()
        }
    }

    fun loadAlertTone(): ClassroomAlertTone = synchronized(lock) {
        ClassroomAlertTone.fromId(prefs.getString(KEY_ALERT_TONE, ClassroomAlertTone.CRYSTAL_CHIME.id))
    }

    fun saveAlertTone(tone: ClassroomAlertTone) {
        synchronized(lock) {
            prefs.edit().putString(KEY_ALERT_TONE, tone.id).apply()
        }
    }

    fun loadBackgroundMonitorEnabled(): Boolean = synchronized(lock) {
        prefs.getBoolean(KEY_BG_MONITOR_ENABLED, false)
    }

    fun saveBackgroundMonitorEnabled(enabled: Boolean) {
        synchronized(lock) {
            prefs.edit().putBoolean(KEY_BG_MONITOR_ENABLED, enabled).apply()
        }
    }

    fun loadProtocolDebugLogEnabled(): Boolean = synchronized(lock) {
        prefs.getBoolean(KEY_PROTOCOL_LOG_ENABLED, false)
    }

    fun saveProtocolDebugLogEnabled(enabled: Boolean) {
        synchronized(lock) {
            prefs.edit().putBoolean(KEY_PROTOCOL_LOG_ENABLED, enabled).apply()
        }
    }

    fun loadSimulatorConfig(): SimulatorConfig = synchronized(lock) {
        SimulatorConfig(
            enabled = prefs.getBoolean(KEY_SIM_ENABLED, false),
            baseUrl = prefs.getString(KEY_SIM_URL, SimulatorConfig.DEFAULT_SIMULATOR_URL)
                ?.takeIf { it.isNotBlank() }
                ?: SimulatorConfig.DEFAULT_SIMULATOR_URL,
        )
    }

    fun saveSimulatorConfig(config: SimulatorConfig) {
        synchronized(lock) {
            prefs.edit()
                .putBoolean(KEY_SIM_ENABLED, config.enabled)
                .putString(KEY_SIM_URL, config.baseUrl)
                .apply()
        }
    }

    fun loadCollapseThinkingEnabled(): Boolean = synchronized(lock) {
        prefs.getBoolean(KEY_COLLAPSE_THINKING, true)
    }

    fun saveCollapseThinkingEnabled(enabled: Boolean) {
        synchronized(lock) {
            prefs.edit().putBoolean(KEY_COLLAPSE_THINKING, enabled).apply()
        }
    }

    fun loadPdfDedupEnabled(): Boolean = synchronized(lock) {
        prefs.getBoolean(KEY_PDF_DEDUP_ENABLED, true)
    }

    fun savePdfDedupEnabled(enabled: Boolean) {
        synchronized(lock) {
            prefs.edit().putBoolean(KEY_PDF_DEDUP_ENABLED, enabled).apply()
        }
    }

    // --- 0.4.1 Multi-AI Profile Encrypted Storage (Default Empty; Clean Legacy Unconfigured Starters) ---

    override fun loadProfiles(): List<AiProfile> = synchronized(lock) {
        val raw = prefs.getString(KEY_AI_PROFILES, null)
        val decoded = if (!raw.isNullOrBlank()) {
            AiProfileCodec.decodeList(raw) { id -> !prefs.getString(aiKeyName(id), null).isNullOrBlank() }
        } else {
            emptyList()
        }
        // One-time cleanup: remove unconfigured 0.4.0 starter templates while preserving any user-configured profiles
        if (!prefs.getBoolean(KEY_AI_STARTERS_CLEANED_V2, false)) {
            val cleaned = decoded.filter { profile ->
                profile.hasApiKey || profile.id !in LEGACY_STARTER_IDS
            }
            prefs.edit()
                .putString(KEY_AI_PROFILES, AiProfileCodec.encodeList(cleaned))
                .putBoolean(KEY_AI_STARTERS_CLEANED_V2, true)
                .apply()
            if (cleaned.none { it.id == prefs.getString(KEY_ACTIVE_AI_PROFILE_ID, null) }) {
                prefs.edit().apply {
                    val nextId = cleaned.firstOrNull()?.id
                    if (nextId == null) remove(KEY_ACTIVE_AI_PROFILE_ID) else putString(KEY_ACTIVE_AI_PROFILE_ID, nextId)
                }.apply()
            }
            return cleaned
        }
        decoded
    }

    override fun saveProfiles(profiles: List<AiProfile>) {
        synchronized(lock) {
            prefs.edit().putString(KEY_AI_PROFILES, AiProfileCodec.encodeList(profiles)).apply()
        }
    }

    override fun getActiveProfileId(): String? = synchronized(lock) {
        prefs.getString(KEY_ACTIVE_AI_PROFILE_ID, null)?.takeIf { it.isNotBlank() }
    }

    override fun setActiveProfileId(profileId: String?) {
        synchronized(lock) {
            prefs.edit().apply {
                if (profileId.isNullOrBlank()) remove(KEY_ACTIVE_AI_PROFILE_ID)
                else putString(KEY_ACTIVE_AI_PROFILE_ID, profileId)
            }.apply()
        }
    }

    override fun loadApiKey(profileId: String): String? = synchronized(lock) {
        prefs.getString(aiKeyName(profileId), null)?.takeIf { it.isNotBlank() }
    }

    override fun saveApiKey(profileId: String, apiKey: String) {
        synchronized(lock) {
            val trimmed = apiKey.trim()
            prefs.edit().apply {
                if (trimmed.isEmpty()) remove(aiKeyName(profileId))
                else putString(aiKeyName(profileId), trimmed)
            }.apply()
        }
    }

    override fun deleteApiKey(profileId: String) {
        synchronized(lock) {
            prefs.edit().remove(aiKeyName(profileId)).apply()
        }
    }

    private fun aiKeyName(profileId: String): String = "$KEY_AI_APIKEY_PREFIX$profileId"

    private fun credKey(accountId: String): String = "$KEY_CRED_PREFIX$accountId"

    companion object {
        private const val PREFS_FILE = "rainclass_pro_secure_vault"
        private const val KEY_ACTIVE_ACCOUNT_ID = "active_account_id"
        private const val KEY_ACCOUNT_IDS = "account_ids"
        private const val KEY_CRED_PREFIX = "cred_"
        private const val KEY_THEME_STYLE = "pref_theme_style"
        private const val KEY_THEME_MODE = "pref_theme_mode"
        private const val KEY_THEME_DYNAMIC = "pref_theme_dynamic"
        private const val KEY_NOTIFY_ENABLED = "pref_notify_enabled"
        private const val KEY_NOTIFY_VOLUME = "pref_notify_volume"
        private const val KEY_ALERT_TONE = "pref_alert_tone"
        private const val KEY_BG_MONITOR_ENABLED = "pref_bg_monitor_enabled"
        private const val KEY_PROTOCOL_LOG_ENABLED = "pref_protocol_log_enabled"
        private const val KEY_SIM_ENABLED = "pref_sim_enabled"
        private const val KEY_SIM_URL = "pref_sim_url"
        private const val KEY_AI_PROFILES = "pref_ai_profiles_v1"
        private const val KEY_AI_STARTERS_CLEANED_V2 = "pref_ai_starters_cleaned_v2"
        private const val KEY_ACTIVE_AI_PROFILE_ID = "pref_active_ai_profile_id"
        private const val KEY_AI_APIKEY_PREFIX = "ai_apikey_"
        private const val KEY_COLLAPSE_THINKING = "pref_ai_collapse_thinking"
        private const val KEY_PDF_DEDUP_ENABLED = "pref_pdf_dedup_enabled"
        private val LEGACY_STARTER_IDS = setOf("prof_deepseek", "prof_gemini", "prof_kimi", "prof_ark")

        @Suppress("DEPRECATION")
        private fun openEncryptedPrefs(context: Context): SharedPreferences {
            fun createEncrypted(): SharedPreferences {
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                return EncryptedSharedPreferences.create(
                    context,
                    PREFS_FILE,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                )
            }

            return try {
                createEncrypted()
            } catch (_: Throwable) {
                // Recover gracefully if Android Keystore key was invalidated (e.g. after backup restore)
                runCatching { context.deleteSharedPreferences(PREFS_FILE) }
                runCatching { createEncrypted() }.getOrElse {
                    context.getSharedPreferences("${PREFS_FILE}_fallback", Context.MODE_PRIVATE)
                }
            }
        }
    }
}
