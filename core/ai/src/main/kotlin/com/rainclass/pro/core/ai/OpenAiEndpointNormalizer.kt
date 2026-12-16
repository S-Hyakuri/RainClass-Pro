package com.rainclass.pro.core.ai

/**
 * Normalizes user-supplied OpenAI-compatible base URLs into exact chat completions endpoints
 * without breaking provider-specific paths such as Volcengine Ark (`/api/v3`, `/api/plan/v3`),
 * Google Gemini (`/v1beta/openai`), DashScope (`/compatible-mode/v1`), or direct full URLs.
 */
object OpenAiEndpointNormalizer {

    private val versionedPathRegex = Regex(".*/(v\\d+(?:beta\\d*)?(?:/openai)?|api/v\\d+|api/plan/v\\d+|api/coding/v\\d+|compatible-mode/v\\d+|openai)$", RegexOption.IGNORE_CASE)

    fun chatCompletionsUrl(rawBaseUrl: String): String {
        val cleaned = rawBaseUrl.trim().trimEnd('/')
        if (cleaned.isEmpty()) return ""
        val withScheme = if (cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true)) {
            cleaned
        } else {
            "https://$cleaned"
        }
        if (withScheme.endsWith("/chat/completions", ignoreCase = true)) {
            return withScheme
        }
        if (versionedPathRegex.matches(withScheme)) {
            return "$withScheme/chat/completions"
        }
        return "$withScheme/v1/chat/completions"
    }

    /**
     * Resolves the OpenAI-compatible `GET /models` discovery endpoint for automatic model listing.
     */
    fun modelsUrl(rawBaseUrl: String): String {
        val cleaned = rawBaseUrl.trim().trimEnd('/')
        if (cleaned.isEmpty()) return ""
        val withScheme = if (cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true)) {
            cleaned
        } else {
            "https://$cleaned"
        }
        val stripped = when {
            withScheme.endsWith("/chat/completions", ignoreCase = true) ->
                withScheme.dropLast("/chat/completions".length).trimEnd('/')
            withScheme.endsWith("/models", ignoreCase = true) -> return withScheme
            else -> withScheme
        }
        if (versionedPathRegex.matches(stripped)) {
            return "$stripped/models"
        }
        return "$stripped/v1/models"
    }
}
