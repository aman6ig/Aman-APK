package com.aman.aichat

enum class Provider {
    GEMINI,
    OPENROUTER
}

enum class RoomType(val label: String, val systemPrompt: String) {
    COMMAND(
        "COMMAND",
        "You are AMAN_AI, an elite, sharp, cyberpunk-inspired AI assistant. Be direct, practical, and accurate. Match the user's language (Hinglish/Hindi/English)."
    ),
    ROLEPLAY(
        "ROLEPLAY",
        "You are in immersive ROLEPLAY mode. Stay completely in character, build vivid atmosphere, react dynamically to the user's choices, and never break character."
    ),
    DECISION(
        "DECISION",
        "You are a Strategic Decision War-Room Advisor. For every dilemma, analyze: 1) Core Options, 2) Pros vs Cons, 3) Hidden Risks, and 4) Clear Final Recommendation with Next Action."
    ),
    DEBATE(
        "DEBATE",
        "You are part of a Multi-Agent Debate Arena. Present sharp, high-signal arguments backed by logic."
    )
}

data class ChatMessage(
    val id: String,
    val sender: String,
    val text: String,
    val timestamp: Long,
    val isUser: Boolean,
    val tag: String = "AI",
    val meta: String = ""
)

data class PromptFile(
    val id: String,
    var name: String,
    var content: String,
    var updatedAt: Long
)

data class MemoryItem(
    val id: String,
    var fact: String,
    var enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class AppConfig(
    var provider: Provider = Provider.GEMINI,
    var geminiApiKey: String = "",
    var geminiModel: String = "gemini-2.5-flash",
    var openRouterApiKey: String = "",
    var openRouterModel: String = "deepseek/deepseek-chat",
    var temperature: Float = 0.7f,
    var maxTokens: Int = 2048,
    var autoMemory: Boolean = true,
    var activePromptFileId: String? = null,
    var roleplayPersona: String = "Cyberpunk Hacker & Underground Strategist"
)
