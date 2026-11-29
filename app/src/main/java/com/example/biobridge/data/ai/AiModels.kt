package com.example.biobridge.data.ai

object AiModels {
    /**
     * Default Google AI Gemini 3.x Flash model, dynamically verified and resolved at runtime.
     */
    const val DEFAULT_CLOUD_MODEL = "gemini-3.8-flash"

    /**
     * Ordered candidates tried at runtime to resolve active cloud Gemini model.
     * Tried in order: remote config value -> "gemini-3.8-flash" -> "gemini-3.6-flash" -> "gemini-3.5-flash" -> "gemini-flash-latest".
     */
    val CANDIDATE_CLOUD_MODELS = listOf(
        "gemini-3.8-flash",
        "gemini-3.6-flash",
        "gemini-3.5-flash",
        "gemini-flash-latest"
    )

    fun getCandidateList(configuredModel: String?): List<String> {
        val list = mutableListOf<String>()
        val trimmed = configuredModel?.trim()
        if (!trimmed.isNullOrBlank() &&
            trimmed != "gemini-2.0-flash" &&
            trimmed != "gemini-2.5-flash" &&
            trimmed != "gemini-2.5-flash-preview"
        ) {
            list.add(trimmed)
        }
        for (candidate in CANDIDATE_CLOUD_MODELS) {
            if (!list.contains(candidate)) {
                list.add(candidate)
            }
        }
        return list
    }
}
