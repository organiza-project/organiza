package org.organiza.ai

/** Protocol shape used by a BYOK AI vendor. */
public enum class AiProtocol {
    OPENAI_COMPAT,
    ANTHROPIC,
}

/**
 * Supported BYOK AI providers (ADR-0046), covering both free-tier and paid vendors.
 * Every outbound text prompt still passes the on-device PII sanitizer before leaving the device.
 */
public enum class AiVendor(
    public val displayName: String,
    public val tierLabel: String,
    public val consoleUrl: String,
    public val chatUrl: String,
    public val defaultModel: String,
    public val chatModel: String,
    public val protocol: AiProtocol = AiProtocol.OPENAI_COMPAT,
    public val transcriptionUrl: String? = null,
    public val transcriptionModel: String? = null,
) {
    GROQ(
        displayName = "Groq",
        tierLabel = "Free tier · Voice",
        consoleUrl = "console.groq.com",
        chatUrl = "https://api.groq.com/openai/v1/chat/completions",
        defaultModel = "openai/gpt-oss-20b",
        chatModel = "openai/gpt-oss-120b",
        transcriptionUrl = "https://api.groq.com/openai/v1/audio/transcriptions",
        transcriptionModel = "whisper-large-v3-turbo",
    ),
    GEMINI(
        displayName = "Google Gemini",
        tierLabel = "Free tier",
        consoleUrl = "aistudio.google.com",
        chatUrl = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        defaultModel = "gemini-2.5-flash",
        chatModel = "gemini-2.5-flash",
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        tierLabel = "Free & paid models",
        consoleUrl = "openrouter.ai/keys",
        chatUrl = "https://openrouter.ai/api/v1/chat/completions",
        defaultModel = "openrouter/free",
        chatModel = "openrouter/free",
    ),
    CEREBRAS(
        displayName = "Cerebras",
        tierLabel = "Free tier",
        consoleUrl = "cloud.cerebras.ai",
        chatUrl = "https://api.cerebras.ai/v1/chat/completions",
        defaultModel = "llama-3.3-70b",
        chatModel = "llama-3.3-70b",
    ),
    MISTRAL(
        displayName = "Mistral",
        tierLabel = "Free tier & paid",
        consoleUrl = "console.mistral.ai",
        chatUrl = "https://api.mistral.ai/v1/chat/completions",
        defaultModel = "mistral-small-latest",
        chatModel = "mistral-medium-latest",
    ),
    OPENAI(
        displayName = "OpenAI",
        tierLabel = "Paid · Voice",
        consoleUrl = "platform.openai.com",
        chatUrl = "https://api.openai.com/v1/chat/completions",
        defaultModel = "gpt-4o-mini",
        chatModel = "gpt-4o",
        transcriptionUrl = "https://api.openai.com/v1/audio/transcriptions",
        transcriptionModel = "whisper-1",
    ),
    ANTHROPIC(
        displayName = "Anthropic Claude",
        tierLabel = "Paid",
        consoleUrl = "console.anthropic.com",
        chatUrl = "https://api.anthropic.com/v1/messages",
        defaultModel = "claude-haiku-4-5",
        chatModel = "claude-sonnet-4-5",
        protocol = AiProtocol.ANTHROPIC,
    ),
    DEEPSEEK(
        displayName = "DeepSeek",
        tierLabel = "Paid (low-cost)",
        consoleUrl = "platform.deepseek.com",
        chatUrl = "https://api.deepseek.com/v1/chat/completions",
        defaultModel = "deepseek-chat",
        chatModel = "deepseek-chat",
    ),
    TOGETHER(
        displayName = "Together AI",
        tierLabel = "Paid",
        consoleUrl = "api.together.xyz",
        chatUrl = "https://api.together.xyz/v1/chat/completions",
        defaultModel = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
        chatModel = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
    ),
    ;

    public val supportsVoice: Boolean get() = transcriptionUrl != null && transcriptionModel != null

    public companion object {
        public fun fromKey(raw: String?): AiVendor =
            raw?.let { name -> entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) } } ?: GROQ
    }
}
