package com.rainclass.pro.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class ModelDisplayNameParameterizedTest(
    private val rawModelId: String,
    private val expectedDisplayName: String,
) {
    @Test
    fun formatsExpectedDefaultDisplayName() {
        assertEquals(
            "Model ID '$rawModelId' formatted unexpectedly",
            expectedDisplayName,
            formatDefaultModelDisplayName(rawModelId),
        )
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} -> {1}")
        fun cases(): Collection<Array<String>> = listOf(
            // Spec Section 07 exact samples
            arrayOf("deepseek-v4-pro", "DeepSeek V4 Pro"),
            arrayOf("gpt-4o-mini", "GPT 4o Mini"),
            arrayOf("o3-mini", "o3 Mini"),
            arrayOf("gemini-2.5-flash", "Gemini 2.5 Flash"),
            arrayOf("claude-sonnet-4-5-20250929", "Claude Sonnet 4.5 20250929"),
            arrayOf("qwen2.5-turbo", "Qwen2.5 Turbo"),
            arrayOf("qwq-32b", "QwQ 32B"),
            arrayOf("kimi-k2.5", "Kimi K2.5"),
            arrayOf("doubao-seed-1-6-flash", "Doubao Seed 1.6 Flash"),
            arrayOf("my-new-model-v2", "My New Model V2"),
            arrayOf("local-vl-7b", "Local VL 7B"),
            // Additional edge cases required by Section 07
            arrayOf("deepseek---v4__pro", "DeepSeek V4 Pro"),
            arrayOf("openai/gpt-4o-mini", "OpenAI / GPT 4o Mini"),
            arrayOf("anthropic/claude-sonnet-4-5-20250929", "Anthropic / Claude Sonnet 4.5 20250929"),
            arrayOf("ep-20250301123456-abcde", "ep-20250301123456-abcde"),
            arrayOf("customModelX", "customModelX"),
            arrayOf("通义-qwen2.5", "通义 Qwen2.5"),
            arrayOf("my-model-12-34", "My Model 12 34"),
            arrayOf("o1-pro", "o1 Pro"),
            arrayOf("o4-mini", "o4 Mini"),
            arrayOf("", ""),
        )
    }
}

class ModelDisplayNameAndReorderTest {

    @Test
    fun customAliasTakesPrecedenceAndClearingRestoresAutoFormatWithoutMutatingRawId() {
        val rawId = "claude-sonnet-4-5-20250929"
        val withAlias = AiProfile(
            id = "p1",
            name = "Anthropic",
            baseUrl = "https://api.example.com/v1",
            model = rawId,
            models = listOf(rawId, "gpt-4o-mini"),
            modelDisplayNames = mapOf(rawId to "我的主力模型"),
        )
        assertEquals("我的主力模型", withAlias.activeModelDisplayName)
        assertEquals(rawId, withAlias.effectiveModel)
        assertEquals("GPT 4o Mini", withAlias.displayNameForModel("gpt-4o-mini"))
        assertFalse("Auto-formatted name must not pollute modelDisplayNames", "gpt-4o-mini" in withAlias.modelDisplayNames)

        // Clearing alias restores formatted auto-name immediately
        val cleared = withAlias.copy(modelDisplayNames = emptyMap())
        assertEquals("Claude Sonnet 4.5 20250929", cleared.activeModelDisplayName)
        assertEquals(rawId, cleared.effectiveModel)

        // Empty model ID falls back to profile name
        val emptyModel = cleared.copy(model = "", models = emptyList())
        assertEquals("Anthropic", emptyModel.displayNameForModel(""))
    }

    @Test
    fun nonReasoningOpenAiModelIsUnsupportedWithZeroLevels() {
        val spec = AiReasoningCapabilities.resolve(
            baseUrl = "https://api.openai.com/v1",
            model = "gpt-4o-mini",
            providerId = "openai",
        )
        assertEquals(emptyList<AiReasoningEffort>(), spec.availableLevels)
        assertEquals(AiReasoningSupportStatus.UNSUPPORTED, spec.status)
    }

    @Test
    fun providerAndInProviderModelReorderPreserveSelectionAliasesEffortAndBoundaries() {
        val p1 = AiProfile(
            id = "p1",
            name = "DeepSeek",
            baseUrl = "https://api.deepseek.com/v1",
            model = "deepseek-reasoner",
            models = listOf("deepseek-chat", "deepseek-reasoner", "deepseek-v4-pro"),
            modelDisplayNames = mapOf("deepseek-reasoner" to "主力推理"),
            reasoningEffort = AiReasoningEffort.HIGH,
            hasApiKey = true,
        )
        val p2 = AiProfile(
            id = "p2",
            name = "OpenAI",
            baseUrl = "https://api.openai.com/v1",
            model = "o3-mini",
            models = listOf("o3-mini", "gpt-4o-mini"),
            reasoningEffort = AiReasoningEffort.MEDIUM,
            hasApiKey = true,
        )
        val p3 = AiProfile(
            id = "p3",
            name = "DeepSeek", // duplicate provider display name must still key by profile.id
            baseUrl = "https://relay.example.com/v1",
            model = "deepseek-v4-pro",
            models = listOf("deepseek-v4-pro"),
            hasApiKey = true,
        )

        val reorderedProviders = reorderAiProfileList(listOf(p1, p2, p3), listOf("p3", "p1", "unknown_id"))
        assertEquals(listOf("p3", "p1", "p2"), reorderedProviders.map { it.id })
        assertEquals("deepseek-reasoner", reorderedProviders[1].effectiveModel)
        assertEquals("主力推理", reorderedProviders[1].activeModelDisplayName)
        assertEquals(AiReasoningEffort.HIGH, reorderedProviders[1].reasoningEffort)

        // In-provider reorder must ignore foreign models from other providers and preserve active model/alias/effort
        val reorderedP1 = reorderModelsWithinProfile(
            profile = p1,
            orderedModelIds = listOf("deepseek-v4-pro", "o3-mini", "deepseek-chat"),
        )
        assertEquals(listOf("deepseek-v4-pro", "deepseek-chat", "deepseek-reasoner"), reorderedP1.configuredModels)
        assertEquals("deepseek-reasoner", reorderedP1.effectiveModel)
        assertEquals("主力推理", reorderedP1.activeModelDisplayName)
        assertEquals(AiReasoningEffort.HIGH, reorderedP1.reasoningEffort)
        assertTrue("Foreign model must never enter provider", "o3-mini" !in reorderedP1.configuredModels)
    }
}
