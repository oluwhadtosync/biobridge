package com.example.biobridge.data.ai

object AiModels {
    /**
     * Default Google AI Gemini Flash model, dynamically verified and resolved at runtime.
     */
    const val DEFAULT_CLOUD_MODEL = "gemini-flash-latest"

    /**
     * Ordered candidates tried at runtime to resolve active cloud Gemini model.
     * Tried in order: remote config value -> "gemini-flash-latest" -> "gemini-3.6-flash" -> "gemini-3.7-flash" -> "gemini-3.5-flash" -> "gemini-2.5-flash" -> "gemini-3.8-flash".
     */
    val CANDIDATE_CLOUD_MODELS = listOf(
        "gemini-flash-latest",
        "gemini-3.6-flash",
        "gemini-3.7-flash",
        "gemini-3.5-flash",
        "gemini-2.5-flash",
        "gemini-3.8-flash"
    )

    fun getCandidateList(configuredModel: String?): List<String> {
        val list = mutableListOf<String>()
        val trimmed = configuredModel?.trim()
        if (!trimmed.isNullOrBlank() && trimmed != "gemini-2.0-flash") {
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

/**
 * Walks e.cause up to 5 levels and returns "Class: message <- CauseClass: message ...".
 * For ServerException and other FirebaseAIException subclasses, includes the class name.
 */
fun describeError(e: Throwable): String {
    val chain = mutableListOf<String>()
    var current: Throwable? = e
    var depth = 0
    while (current != null && depth < 5) {
        val className = current.javaClass.simpleName.ifBlank { current.javaClass.name }
        val msg = current.message?.trim()?.ifBlank { "No message" } ?: "No message"
        chain.add("$className: $msg")
        current = current.cause
        depth++
    }
    return chain.joinToString(" <- ")
}
