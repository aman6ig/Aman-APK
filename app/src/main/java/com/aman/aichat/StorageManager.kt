package com.aman.aichat

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID

class StorageManager(context: Context) {
    private val prefs = context.getSharedPreferences("aman_ai_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun loadConfig(): AppConfig {
        val json = prefs.getString("app_config", null) ?: return AppConfig()
        return try {
            gson.fromJson(json, AppConfig::class.java) ?: AppConfig()
        } catch (_: Exception) {
            AppConfig()
        }
    }

    fun saveConfig(config: AppConfig) {
        prefs.edit().putString("app_config", gson.toJson(config)).apply()
    }

    fun loadMemories(): MutableList<MemoryItem> {
        val json = prefs.getString("memories", null) ?: return mutableListOf()
        val type = object : TypeToken<MutableList<MemoryItem>>() {}.type
        return try {
            gson.fromJson(json, type) ?: mutableListOf()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun saveMemories(items: List<MemoryItem>) {
        prefs.edit().putString("memories", gson.toJson(items)).apply()
    }

    fun loadPromptFiles(): MutableList<PromptFile> {
        val json = prefs.getString("prompt_files", null)
        if (json == null) {
            val defaults = mutableListOf(
                PromptFile(
                    id = UUID.randomUUID().toString(),
                    name = "01_hinglish_architect.md",
                    content = "# ROLE\nYou are a genius Hinglish AI strategist.\n\n# RULES\n- Keep answers sharp, practical, and zero-fluff.\n- Use bullet points for action steps.",
                    updatedAt = System.currentTimeMillis()
                ),
                PromptFile(
                    id = UUID.randomUUID().toString(),
                    name = "02_cyber_roleplay.md",
                    content = "# ROLE\nYou are Ghost-09, a rogue AI operative in Neo-Delhi 2088.\n\n# STYLE\n- Speak in gritty noir Hinglish/English.\n- Drive the plot forward with choices.",
                    updatedAt = System.currentTimeMillis()
                ),
                PromptFile(
                    id = UUID.randomUUID().toString(),
                    name = "03_viral_script_lab.md",
                    content = "# ROLE\nShort-form viral content & hook engineer.\n\n# FORMAT\n1. 3-second Hook\n2. Tension/Story\n3. Punchline + CTA",
                    updatedAt = System.currentTimeMillis()
                )
            )
            savePromptFiles(defaults)
            return defaults
        }
        val type = object : TypeToken<MutableList<PromptFile>>() {}.type
        return try {
            gson.fromJson(json, type) ?: mutableListOf()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun savePromptFiles(files: List<PromptFile>) {
        prefs.edit().putString("prompt_files", gson.toJson(files)).apply()
    }

    fun loadMessages(room: RoomType): MutableList<ChatMessage> {
        val json = prefs.getString("chat_${room.name}", null) ?: return mutableListOf()
        val type = object : TypeToken<MutableList<ChatMessage>>() {}.type
        return try {
            gson.fromJson(json, type) ?: mutableListOf()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun saveMessages(room: RoomType, messages: List<ChatMessage>) {
        prefs.edit().putString("chat_${room.name}", gson.toJson(messages)).apply()
    }
}
