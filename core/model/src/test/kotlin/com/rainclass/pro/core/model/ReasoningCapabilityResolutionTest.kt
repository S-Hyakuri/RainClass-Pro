package com.rainclass.pro.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReasoningCapabilityResolutionTest {

    @Test
    fun resolvesDynamicLevelsAcrossModelFamiliesWithoutFabricatingUnsupportedModels() {
        // 0 levels: standard non-reasoning models
        val gpt4o = AiReasoningCapabilities.resolve(model = "gpt-4o", baseUrl = "https://api.openai.com/v1", providerId = "openai")
        assertFalse(gpt4o.isSupported)
        assertEquals(AiReasoningSupportStatus.UNSUPPORTED, gpt4o.status)
        assertEquals(0, gpt4o.capsuleCount)

        val dsChat = AiReasoningCapabilities.resolve(model = "deepseek-chat", baseUrl = "https://api.deepseek.com/v1", providerId = "deepseek")
        assertFalse(dsChat.isSupported)
        assertEquals(0, dsChat.capsuleCount)

        // Unknown custom model without fetched metadata -> NOT_FETCHED, never fabricates stops
        val customUnknown = AiReasoningCapabilities.resolve(model = "my-custom-llm-7b", baseUrl = "https://my.local/v1", providerId = "custom")
        assertFalse(customUnknown.isSupported)
        assertEquals(AiReasoningSupportStatus.NOT_FETCHED, customUnknown.status)
        assertEquals(0, customUnknown.capsuleCount)

        // Fetch failed explicitly flagged via capabilityMeta -> FETCH_FAILED
        val failedFetch = AiReasoningCapabilities.resolve(
            model = "my-custom-llm-7b",
            baseUrl = "https://my.local/v1",
            providerId = "custom",
            capabilityMeta = AiModelCapabilityMeta(fetchFailed = true),
        )
        assertEquals(AiReasoningSupportStatus.FETCH_FAILED, failedFetch.status)
        assertEquals(0, failedFetch.capsuleCount)

        // 1 level: fixed deep reasoning (DeepSeek R1 / reasoner)
        val dsReasoner = AiReasoningCapabilities.resolve(model = "deepseek-reasoner", baseUrl = "https://api.deepseek.com/v1", providerId = "deepseek")
        assertTrue(dsReasoner.isSupported)
        assertFalse(dsReasoner.isAdjustable)
        assertEquals(1, dsReasoner.capsuleCount)

        // 2 levels: Grok 3 Mini (LOW, HIGH)
        val grokMini = AiReasoningCapabilities.resolve(model = "grok-3-mini", baseUrl = "https://api.x.ai/v1", providerId = "xai")
        assertTrue(grokMini.isAdjustable)
        assertEquals(2, grokMini.capsuleCount)
        assertEquals(listOf(AiReasoningEffort.LOW, AiReasoningEffort.HIGH), grokMini.availableLevels)

        // 3 levels: OpenAI o3-mini (LOW, MEDIUM, HIGH)
        val o3Mini = AiReasoningCapabilities.resolve(model = "o3-mini", baseUrl = "https://api.openai.com/v1", providerId = "openai")
        assertEquals(3, o3Mini.capsuleCount)
        assertEquals(listOf(AiReasoningEffort.LOW, AiReasoningEffort.MEDIUM, AiReasoningEffort.HIGH), o3Mini.availableLevels)

        // 4 levels: GPT-5.4-mini (LOW, MEDIUM, HIGH, XHIGH)
        val gpt54 = AiReasoningCapabilities.resolve(model = "gpt-5.4-mini", baseUrl = "https://api.openai.com/v1", providerId = "openai")
        assertEquals(4, gpt54.capsuleCount)
        assertEquals(
            listOf(AiReasoningEffort.LOW, AiReasoningEffort.MEDIUM, AiReasoningEffort.HIGH, AiReasoningEffort.XHIGH),
            gpt54.availableLevels,
        )

        // 5 levels: Claude Sonnet 4 / Gemini 2.5 Pro
        val claude4 = AiReasoningCapabilities.resolve(model = "claude-sonnet-4", baseUrl = "https://api.anthropic.com/v1", providerId = "anthropic")
        assertEquals(4, claude4.capsuleCount)
        val gemini25 = AiReasoningCapabilities.resolve(model = "gemini-2.5-pro", baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai", providerId = "gemini")
        assertEquals(4, gemini25.capsuleCount)
    }

    @Test
    fun sparseDepthsCountOnlyIntensities() {
        val spec = AiReasoningCapabilities.forChat("", "relay", capabilityMeta = AiModelCapabilityMeta(
            supportedReasoningLevels = listOf(AiReasoningEffort.MAX, AiReasoningEffort.OFF, AiReasoningEffort.LOW,
                AiReasoningEffort.AUTO, AiReasoningEffort.XHIGH, AiReasoningEffort.MAX),
        ))
        assertEquals(3, spec.capsuleCount)
        assertEquals(listOf("off", "auto", "low", "xhigh", "max"), spec.availableLevels.map { it.id })
    }

    @Test
    fun apiCapabilityMetadataTakesPrecedenceOverHeuristics() {
        // Explicit API metadata announcing 2 custom levels overrides default 4-level heuristic
        val api2Levels = AiModelCapabilityMeta(
            reasoningSupported = true,
            supportedReasoningLevels = listOf(AiReasoningEffort.LOW, AiReasoningEffort.HIGH),
        )
        val spec = AiReasoningCapabilities.resolve(
            model = "gpt-5.4-mini",
            baseUrl = "https://api.openai.com/v1",
            providerId = "openai",
            capabilityMeta = api2Levels,
        )
        assertEquals(2, spec.capsuleCount)
        assertEquals(listOf(AiReasoningEffort.LOW, AiReasoningEffort.HIGH), spec.availableLevels)

        // Explicit API metadata announcing reasoningSupported = false disables thinking controls
        val apiDisabled = AiModelCapabilityMeta(
            reasoningSupported = false,
            supportedReasoningLevels = emptyList(),
        )
        val disabledSpec = AiReasoningCapabilities.resolve(
            model = "o3-mini",
            baseUrl = "https://api.openai.com/v1",
            providerId = "openai",
            capabilityMeta = apiDisabled,
        )
        assertFalse(disabledSpec.isSupported)
        assertEquals(AiReasoningSupportStatus.UNSUPPORTED, disabledSpec.status)
    }

    @Test
    fun switchingModelsPreservesValidEffortAndFallsBackWhenUnsupported() {
        val gpt54 = AiReasoningCapabilities.resolve(model = "gpt-5.4-mini", baseUrl = "https://api.openai.com/v1", providerId = "openai")
        val grokMini = AiReasoningCapabilities.resolve(model = "grok-3-mini", baseUrl = "https://api.x.ai/v1", providerId = "xai")

        // HIGH is valid in both -> preserved
        assertEquals(AiReasoningEffort.HIGH, grokMini.resolveEffort(AiReasoningEffort.HIGH))
        // XHIGH is valid in gpt-5.4-mini but NOT in grok-3-mini -> falls back to grok's default
        assertEquals(grokMini.defaultLevel, grokMini.resolveEffort(AiReasoningEffort.XHIGH))
        // MEDIUM is preserved in gpt-5.4-mini
        assertEquals(AiReasoningEffort.MEDIUM, gpt54.resolveEffort(AiReasoningEffort.MEDIUM))
    }
}
