package com.rainclass.pro.core.database.vault

import com.rainclass.pro.core.model.AccountCredentials
import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AiReasoningEffort
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.StoredCookie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CredentialCodecTest {
    @Test
    fun legacyInferredNegativeExpiresButNewExplicitNegativeSurvives() {
        val profile = AiProfile(id = "a", name = "test", baseUrl = "https://example.org", model = "o3",
            modelCapabilities = mapOf("o3" to com.rainclass.pro.core.model.AiModelCapabilityMeta(reasoningSupported = false)))
        val encoded = AiProfileCodec.encodeList(listOf(profile))
        fun restored(raw: String) = AiProfileCodec.decodeList(raw) { true }.single().resolvedReasoningSpec()
        assertTrue(!restored(encoded).isSupported)
        assertTrue(restored(encoded.replace(""""explicitNegative":true,""", "")).isAdjustable)
    }


    @Test
    fun roundTripsAccountCredentialsCleanly() {
        val original = AccountCredentials(
            accountId = "changjiang.yuketang.cn:90000002",
            host = RainHost.CHANGJIANG,
            cookies = listOf(
                StoredCookie(
                    name = "sessionid",
                    value = "sess_secret_xyz",
                    domain = "changjiang.yuketang.cn",
                    path = "/",
                    expiresAtMs = Long.MAX_VALUE,
                    secure = true,
                    httpOnly = true,
                ),
                StoredCookie(
                    name = "csrftoken",
                    value = "csrf_abc",
                    domain = ".yuketang.cn",
                ),
            ),
            authorizationToken = "Bearer token_123",
            csrfToken = "csrf_abc",
            universityId = "9901",
            updatedAtMs = 1_760_000_000_000L,
        )

        val encoded = CredentialCodec.encode(original)
        val decoded = CredentialCodec.decode(encoded)

        assertNotNull(decoded)
        assertEquals(original, decoded)
        assertTrue(decoded!!.hasSessionCookie(nowMs = 1_760_000_000_000L))
    }

    @Test
    fun roundTripsMultiModelAiProfileAndCustomDisplayNames() {
        val profile = AiProfile(
            id = "prof_ds",
            name = "DeepSeek",
            baseUrl = "https://api.deepseek.com/v1",
            model = "deepseek-reasoner",
            models = listOf("deepseek-chat", "deepseek-reasoner"),
            modelDisplayNames = mapOf("deepseek-reasoner" to "DeepSeek R1 深度版"),
            hasApiKey = true,
            providerId = "deepseek",
            reasoningEffort = AiReasoningEffort.HIGH,
        )
        val encoded = AiProfileCodec.encodeList(listOf(profile))
        val decoded = AiProfileCodec.decodeList(encoded) { it == "prof_ds" }

        assertEquals(1, decoded.size)
        val restored = decoded.first()
        assertEquals(listOf("deepseek-chat", "deepseek-reasoner"), restored.configuredModels)
        assertEquals("DeepSeek R1 深度版", restored.activeModelDisplayName)
        assertEquals("DeepSeek Chat", restored.displayNameForModel("deepseek-chat"))
        assertTrue("Auto-formatted name must not be written into modelDisplayNames", "deepseek-chat" !in restored.modelDisplayNames)
        assertEquals(AiReasoningEffort.HIGH, restored.reasoningEffort)
    }

    @Test
    fun roundTripsReorderedProvidersAndModelsWithoutMutatingActiveModel() {
        val original = listOf(
            AiProfile(
                id = "prof_a",
                name = "OpenAI",
                baseUrl = "https://api.openai.com/v1",
                model = "o3-mini",
                models = listOf("gpt-5.4-mini", "o3-mini", "gpt-4o"),
                modelDisplayNames = mapOf("o3-mini" to "我的 o3"),
                hasApiKey = true,
                providerId = "openai",
                reasoningEffort = AiReasoningEffort.MEDIUM,
            ),
            AiProfile(
                id = "prof_b",
                name = "DeepSeek",
                baseUrl = "https://api.deepseek.com/v1",
                model = "deepseek-chat",
                models = listOf("deepseek-reasoner", "deepseek-chat"),
                hasApiKey = true,
                providerId = "deepseek",
                reasoningEffort = AiReasoningEffort.HIGH,
            ),
        )
        val reordered = com.rainclass.pro.core.model.reorderAiProfileList(original, listOf("prof_b", "prof_a"))
            .map { prof ->
                if (prof.id == "prof_a") {
                    com.rainclass.pro.core.model.reorderModelsWithinProfile(
                        prof,
                        listOf("gpt-4o", "gpt-5.4-mini", "o3-mini"),
                    )
                } else {
                    prof
                }
            }

        val encoded = AiProfileCodec.encodeList(reordered)
        val decoded = AiProfileCodec.decodeList(encoded) { true }

        assertEquals(listOf("prof_b", "prof_a"), decoded.map { it.id })
        assertEquals("deepseek-chat", decoded.first().effectiveModel)
        val profA = decoded.last()
        assertEquals(listOf("gpt-4o", "gpt-5.4-mini", "o3-mini"), profA.configuredModels)
        assertEquals("Active model must NOT be forced to index 0", "o3-mini", profA.effectiveModel)
        assertEquals("我的 o3", profA.displayNameForModel("o3-mini"))
        assertEquals(AiReasoningEffort.MEDIUM, profA.reasoningEffort)
    }
}
