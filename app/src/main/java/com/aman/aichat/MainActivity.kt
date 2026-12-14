package com.aman.aichat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var storage: StorageManager
    private lateinit var config: AppConfig
    private var currentRoom = RoomType.COMMAND
    private val messages = mutableListOf<ChatMessage>()
    private val promptFiles = mutableListOf<PromptFile>()
    private val memories = mutableListOf<MemoryItem>()

    private lateinit var chatAdapter: ChatAdapter
    private lateinit var filesAdapter: PromptFileAdapter
    private lateinit var memoryAdapter: MemoryAdapter

    private lateinit var rvChat: RecyclerView
    private lateinit var etMessage: EditText
    private lateinit var btnSend: Button
    private lateinit var tvStatusLine: TextView
    private lateinit var tvContextBanner: TextView

    private lateinit var layoutChat: LinearLayout
    private lateinit var layoutFiles: LinearLayout
    private lateinit var layoutMemory: LinearLayout

    private lateinit var btnRoomCommand: Button
    private lateinit var btnRoomRoleplay: Button
    private lateinit var btnRoomDecision: Button
    private lateinit var btnRoomDebate: Button

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val uiScope = CoroutineScope(Dispatchers.Main + Job())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        storage = StorageManager(this)
        config = storage.loadConfig()
        promptFiles.addAll(storage.loadPromptFiles())
        memories.addAll(storage.loadMemories())
        tts = TextToSpeech(this, this)

        bindViews()
        setupAdapters()
        switchRoom(RoomType.COMMAND)
        refreshHud()
    }

    private fun bindViews() {
        rvChat = findViewById(R.id.rvChat)
        etMessage = findViewById(R.id.etMessage)
        btnSend = findViewById(R.id.btnSend)
        tvStatusLine = findViewById(R.id.tvStatusLine)
        tvContextBanner = findViewById(R.id.tvContextBanner)

        layoutChat = findViewById(R.id.layoutChatContainer)
        layoutFiles = findViewById(R.id.layoutFilesContainer)
        layoutMemory = findViewById(R.id.layoutMemoryContainer)

        btnRoomCommand = findViewById(R.id.btnRoomCommand)
        btnRoomRoleplay = findViewById(R.id.btnRoomRoleplay)
        btnRoomDecision = findViewById(R.id.btnRoomDecision)
        btnRoomDebate = findViewById(R.id.btnRoomDebate)

        btnRoomCommand.setOnClickListener { showTab("CHAT"); switchRoom(RoomType.COMMAND) }
        btnRoomRoleplay.setOnClickListener { showTab("CHAT"); switchRoom(RoomType.ROLEPLAY) }
        btnRoomDecision.setOnClickListener { showTab("CHAT"); switchRoom(RoomType.DECISION) }
        btnRoomDebate.setOnClickListener { showTab("CHAT"); switchRoom(RoomType.DEBATE) }

        findViewById<Button>(R.id.btnNavFiles).setOnClickListener {
            showTab(if (layoutFiles.visibility == View.VISIBLE) "CHAT" else "FILES")
        }
        findViewById<Button>(R.id.btnNavMemory).setOnClickListener {
            showTab(if (layoutMemory.visibility == View.VISIBLE) "CHAT" else "MEMORY")
        }
        findViewById<Button>(R.id.btnNavSettings).setOnClickListener { showSettingsDialog() }

        findViewById<TextView>(R.id.tvClearChat).setOnClickListener {
            messages.clear()
            storage.saveMessages(currentRoom, messages)
            chatAdapter.notifyDataSetChanged()
            toast("Room cleared")
        }

        findViewById<TextView>(R.id.tvExportChat).setOnClickListener { exportCurrentChat() }

        findViewById<Button>(R.id.btnNewPromptFile).setOnClickListener { showPromptEditor(null) }

        val etNewMem = findViewById<EditText>(R.id.etNewMemory)
        findViewById<Button>(R.id.btnAddMemory).setOnClickListener {
            val fact = etNewMem.text.toString().trim()
            if (fact.isNotEmpty()) {
                addMemoryFact(fact)
                etNewMem.setText("")
            }
        }

        btnSend.setOnClickListener { handleSend() }
    }

    private fun setupAdapters() {
        chatAdapter = ChatAdapter(
            items = messages,
            onCopy = { msg ->
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("AMAN_MSG", msg.text))
                toast("Copied to clipboard")
            },
            onRemember = { msg ->
                val snippet = msg.text.take(180).replace("\n", " ")
                addMemoryFact(snippet)
                toast("Saved to AI Memory")
            },
            onSpeak = { msg ->
                if (ttsReady) {
                    tts?.speak(msg.text, TextToSpeech.QUEUE_FLUSH, null, msg.id)
                } else {
                    toast("TTS initializing...")
                }
            }
        )
        rvChat.layoutManager = LinearLayoutManager(this)
        rvChat.adapter = chatAdapter

        filesAdapter = PromptFileAdapter(
            items = promptFiles,
            getActiveId = { config.activePromptFileId },
            onAttach = { file ->
                config.activePromptFileId = if (config.activePromptFileId == file.id) null else file.id
                storage.saveConfig(config)
                filesAdapter.notifyDataSetChanged()
                refreshHud()
                toast(if (config.activePromptFileId == file.id) "Attached ${file.name}" else "Detached ${file.name}")
            },
            onEdit = { file -> showPromptEditor(file) },
            onDelete = { file ->
                promptFiles.removeAll { it.id == file.id }
                if (config.activePromptFileId == file.id) {
                    config.activePromptFileId = null
                    storage.saveConfig(config)
                }
                storage.savePromptFiles(promptFiles)
                filesAdapter.notifyDataSetChanged()
                refreshHud()
            }
        )
        val rvFiles = findViewById<RecyclerView>(R.id.rvPromptFiles)
        rvFiles.layoutManager = LinearLayoutManager(this)
        rvFiles.adapter = filesAdapter

        memoryAdapter = MemoryAdapter(
            items = memories,
            onToggle = { item, enabled ->
                item.enabled = enabled
                storage.saveMemories(memories)
                refreshHud()
            },
            onDelete = { item ->
                memories.removeAll { it.id == item.id }
                storage.saveMemories(memories)
                memoryAdapter.notifyDataSetChanged()
                refreshHud()
            }
        )
        val rvMem = findViewById<RecyclerView>(R.id.rvMemories)
        rvMem.layoutManager = LinearLayoutManager(this)
        rvMem.adapter = memoryAdapter
    }

    private fun showTab(tab: String) {
        layoutChat.visibility = if (tab == "CHAT") View.VISIBLE else View.GONE
        layoutFiles.visibility = if (tab == "FILES") View.VISIBLE else View.GONE
        layoutMemory.visibility = if (tab == "MEMORY") View.VISIBLE else View.GONE
    }

    private fun switchRoom(room: RoomType) {
        currentRoom = room
        messages.clear()
        messages.addAll(storage.loadMessages(room))
        if (messages.isEmpty()) {
            val welcome = when (room) {
                RoomType.COMMAND -> "AMAN_AI ONLINE. Type a prompt, attach a .md file in [FILES], or use /remember <fact>."
                RoomType.ROLEPLAY -> "ROLEPLAY NEXUS READY. Persona: ${config.roleplayPersona}. Set the scene!"
                RoomType.DECISION -> "DECISION WAR ROOM. Drop your dilemma—I'll break down Options, Risks & Final Verdict."
                RoomType.DEBATE -> "AGENT DEBATE ARENA. Enter any topic! AGENT_ALPHA (Pro) vs AGENT_BETA (Critic) + JUDGE will debate it."
            }
            messages.add(ChatMessage(UUID.randomUUID().toString(), "SYSTEM // ${room.label}", welcome, System.currentTimeMillis(), false))
        }
        chatAdapter.notifyDataSetChanged()
        rvChat.scrollToPosition((messages.size - 1).coerceAtLeast(0))
        refreshHud()
    }

    private fun refreshHud() {
        val modelName = if (config.provider == Provider.GEMINI) config.geminiModel else config.openRouterModel
        tvStatusLine.text = "[ONLINE] ${config.provider.name} :: $modelName"
        val activeFile = promptFiles.find { it.id == config.activePromptFileId }?.name ?: "DEFAULT"
        val activeMemCount = memories.count { it.enabled }
        tvContextBanner.text = "ROOM: ${currentRoom.label} | FILE: $activeFile | MEM: $activeMemCount"

        val activeColor = ContextCompat.getColor(this, R.color.neon_green)
        val inactiveColor = ContextCompat.getColor(this, R.color.bg_panel)
        val darkText = ContextCompat.getColor(this, R.color.bg_obsidian)
        val lightText = ContextCompat.getColor(this, R.color.text_primary)

        val map = mapOf(
            RoomType.COMMAND to btnRoomCommand,
            RoomType.ROLEPLAY to btnRoomRoleplay,
            RoomType.DECISION to btnRoomDecision,
            RoomType.DEBATE to btnRoomDebate
        )
        map.forEach { (r, btn) ->
            if (r == currentRoom) {
                btn.setBackgroundColor(activeColor)
                btn.setTextColor(darkText)
            } else {
                btn.setBackgroundColor(inactiveColor)
                btn.setTextColor(lightText)
            }
        }
    }

    private fun buildSystemPrompt(): String {
        val sb = StringBuilder()
        sb.append(currentRoom.systemPrompt).append("\n\n")
        if (currentRoom == RoomType.ROLEPLAY) {
            sb.append("Active Roleplay Persona: ").append(config.roleplayPersona).append("\n\n")
        }
        val activeFile = promptFiles.find { it.id == config.activePromptFileId }
        if (activeFile != null) {
            sb.append("### ATTACHED PROMPT FILE (${activeFile.name}):\n")
            sb.append(activeFile.content).append("\n\n")
        }
        val activeMems = memories.filter { it.enabled }
        if (activeMems.isNotEmpty()) {
            sb.append("### PERSISTENT USER MEMORY (Remember and use naturally):\n")
            activeMems.forEach { sb.append("- ").append(it.fact).append("\n") }
        }
        return sb.toString()
    }

    private fun handleSend() {
        val input = etMessage.text.toString().trim()
        if (input.isEmpty()) return

        if (input.startsWith("/clear")) {
            etMessage.setText("")
            messages.clear()
            storage.saveMessages(currentRoom, messages)
            chatAdapter.notifyDataSetChanged()
            return
        }
        if (input.startsWith("/remember ")) {
            val fact = input.removePrefix("/remember ").trim()
            if (fact.isNotEmpty()) {
                addMemoryFact(fact)
                appendMessage(ChatMessage(UUID.randomUUID().toString(), "MEMORY_VAULT", "Saved: $fact", System.currentTimeMillis(), false))
            }
            etMessage.setText("")
            return
        }
        if (input.startsWith("/export")) {
            etMessage.setText("")
            exportCurrentChat()
            return
        }

        etMessage.setText("")
        val userMsg = ChatMessage(UUID.randomUUID().toString(), "AMAN >", input, System.currentTimeMillis(), true)
        appendMessage(userMsg)

        if (currentRoom == RoomType.DEBATE) {
            runDebateArena(input)
        } else {
            runStandardChat(input)
        }
    }

    private fun runStandardChat(userInput: String) {
        btnSend.isEnabled = false
        btnSend.text = "..."
        val sysPrompt = buildSystemPrompt()
        val historySnapshot = messages.dropLast(1)

        uiScope.launch {
            val result = AiClient.sendChat(config, sysPrompt, historySnapshot, userInput)
            btnSend.isEnabled = true
            btnSend.text = "RUN"

            result.onSuccess { reply ->
                appendMessage(
                    ChatMessage(
                        id = UUID.randomUUID().toString(),
                        sender = "AMAN_AI // ${config.provider.name}",
                        text = reply.text,
                        timestamp = System.currentTimeMillis(),
                        isUser = false,
                        meta = "${reply.latencyMs}ms"
                    )
                )
                if (config.autoMemory && userInput.length > 15) {
                    autoExtractMemory(userInput)
                }
            }.onFailure { err ->
                appendMessage(
                    ChatMessage(
                        id = UUID.randomUUID().toString(),
                        sender = "SYS_ERROR",
                        text = err.message ?: "Request failed",
                        timestamp = System.currentTimeMillis(),
                        isUser = false,
                        tag = "BETA"
                    )
                )
            }
        }
    }

    private fun runDebateArena(topic: String) {
        btnSend.isEnabled = false
        btnSend.text = "..."
        val memContext = buildSystemPrompt()

        uiScope.launch {
            // Agent Alpha (Pro / Architect)
            val alphaRes = AiClient.sendChat(
                config,
                "$memContext\nYou are AGENT_ALPHA (Pro / Architect). Make a sharp, compelling case FOR this topic in 4-5 punchy lines.",
                emptyList(),
                "Topic: $topic"
            )
            alphaRes.onSuccess { r ->
                appendMessage(ChatMessage(UUID.randomUUID().toString(), "AGENT_ALPHA [PRO]", r.text, System.currentTimeMillis(), false, tag = "ALPHA", meta = "${r.latencyMs}ms"))
            }.onFailure { e ->
                appendMessage(ChatMessage(UUID.randomUUID().toString(), "ALPHA_ERR", e.message ?: "Error", System.currentTimeMillis(), false, tag = "BETA"))
                btnSend.isEnabled = true
                btnSend.text = "RUN"
                return@launch
            }

            val alphaText = alphaRes.getOrNull()?.text.orEmpty()

            // Agent Beta (Red-Team Critic)
            val betaRes = AiClient.sendChat(
                config,
                "$memContext\nYou are AGENT_BETA (Red-Team Critic). Attack the flaws, hidden risks, and counter-arguments against AGENT_ALPHA's take in 4-5 punchy lines.",
                emptyList(),
                "Topic: $topic\n\nAGENT_ALPHA argued:\n$alphaText"
            )
            betaRes.onSuccess { r ->
                appendMessage(ChatMessage(UUID.randomUUID().toString(), "AGENT_BETA [CRITIC]", r.text, System.currentTimeMillis(), false, tag = "BETA", meta = "${r.latencyMs}ms"))
            }

            val betaText = betaRes.getOrNull()?.text.orEmpty()

            // Judge Synthesizer
            val judgeRes = AiClient.sendChat(
                config,
                "$memContext\nYou are JUDGE_CORE. Weigh both agents' arguments and deliver a clear, actionable final verdict.",
                emptyList(),
                "Topic: $topic\n\nALPHA:\n$alphaText\n\nBETA:\n$betaText"
            )
            judgeRes.onSuccess { r ->
                appendMessage(ChatMessage(UUID.randomUUID().toString(), "JUDGE_CORE [VERDICT]", r.text, System.currentTimeMillis(), false, tag = "AI", meta = "${r.latencyMs}ms"))
            }

            btnSend.isEnabled = true
            btnSend.text = "RUN"
        }
    }

    private fun autoExtractMemory(userInput: String) {
        uiScope.launch {
            val res = AiClient.sendChat(
                config,
                "Extract at most ONE short enduring personal fact/preference about the user from this message (e.g., 'User prefers Hinglish' or 'User is building a YouTube channel'). If there is no enduring personal fact, reply strictly with NONE.",
                emptyList(),
                userInput
            )
            res.onSuccess { r ->
                val clean = r.text.trim()
                if (clean.isNotEmpty() && !clean.equals("NONE", ignoreCase = true) && clean.length < 160) {
                    if (memories.none { it.fact.equals(clean, ignoreCase = true) }) {
                        addMemoryFact(clean)
                    }
                }
            }
        }
    }

    private fun appendMessage(msg: ChatMessage) {
        messages.add(msg)
        storage.saveMessages(currentRoom, messages)
        chatAdapter.notifyItemInserted(messages.size - 1)
        rvChat.scrollToPosition(messages.size - 1)
    }

    private fun addMemoryFact(fact: String) {
        memories.add(0, MemoryItem(UUID.randomUUID().toString(), fact))
        storage.saveMemories(memories)
        memoryAdapter.notifyDataSetChanged()
        refreshHud()
    }

    private fun showSettingsDialog() {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_settings, null)
        val rbGemini = v.findViewById<RadioButton>(R.id.rbGemini)
        val rbOpenRouter = v.findViewById<RadioButton>(R.id.rbOpenRouter)
        val etGeminiKey = v.findViewById<EditText>(R.id.etGeminiKey)
        val etGeminiModel = v.findViewById<EditText>(R.id.etGeminiModel)
        val etOrKey = v.findViewById<EditText>(R.id.etOpenRouterKey)
        val etOrModel = v.findViewById<EditText>(R.id.etOpenRouterModel)
        val etPersona = v.findViewById<EditText>(R.id.etRoleplayPersona)
        val cbAutoMem = v.findViewById<CheckBox>(R.id.cbAutoMemory)
        val sbTemp = v.findViewById<SeekBar>(R.id.sbTemperature)
        val tvTemp = v.findViewById<TextView>(R.id.tvTempLabel)

        rbGemini.isChecked = config.provider == Provider.GEMINI
        rbOpenRouter.isChecked = config.provider == Provider.OPENROUTER
        etGeminiKey.setText(config.geminiApiKey)
        etGeminiModel.setText(config.geminiModel)
        etOrKey.setText(config.openRouterApiKey)
        etOrModel.setText(config.openRouterModel)
        etPersona.setText(config.roleplayPersona)
        cbAutoMem.isChecked = config.autoMemory
        sbTemp.progress = (config.temperature * 10).toInt().coerceIn(0, 15)
        tvTemp.text = "TEMPERATURE: ${config.temperature}"

        sbTemp.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvTemp.text = "TEMPERATURE: ${progress / 10f}"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        AlertDialog.Builder(this)
            .setTitle("AMAN // API & ENGINE CONFIG")
            .setView(v)
            .setPositiveButton("SAVE") { _, _ ->
                config.provider = if (rbOpenRouter.isChecked) Provider.OPENROUTER else Provider.GEMINI
                config.geminiApiKey = etGeminiKey.text.toString().trim()
                config.geminiModel = etGeminiModel.text.toString().trim().ifEmpty { "gemini-2.5-flash" }
                config.openRouterApiKey = etOrKey.text.toString().trim()
                config.openRouterModel = etOrModel.text.toString().trim().ifEmpty { "deepseek/deepseek-chat" }
                config.roleplayPersona = etPersona.text.toString().trim().ifEmpty { "Cyberpunk Hacker" }
                config.autoMemory = cbAutoMem.isChecked
                config.temperature = sbTemp.progress / 10f
                storage.saveConfig(config)
                refreshHud()
                toast("Config saved")
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun showPromptEditor(existing: PromptFile?) {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_prompt_editor, null)
        val etName = v.findViewById<EditText>(R.id.etPromptFileName)
        val etContent = v.findViewById<EditText>(R.id.etPromptFileContent)

        if (existing != null) {
            etName.setText(existing.name)
            etContent.setText(existing.content)
        }

        v.findViewById<Button>(R.id.btnChipRole).setOnClickListener {
            etContent.append("\n# ROLE\n")
        }
        v.findViewById<Button>(R.id.btnChipConstraints).setOnClickListener {
            etContent.append("\n# RULES\n- Be concise\n")
        }
        v.findViewById<Button>(R.id.btnChipOutput).setOnClickListener {
            etContent.append("\n# OUTPUT FORMAT\nMarkdown\n")
        }

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "NEW PROMPT FILE" else "EDIT PROMPT FILE")
            .setView(v)
            .setPositiveButton("SAVE") { _, _ ->
                val name = etName.text.toString().trim().ifEmpty { "prompt_${System.currentTimeMillis()}.md" }
                val content = etContent.text.toString()
                if (existing == null) {
                    promptFiles.add(0, PromptFile(UUID.randomUUID().toString(), name, content, System.currentTimeMillis()))
                } else {
                    existing.name = name
                    existing.content = content
                    existing.updatedAt = System.currentTimeMillis()
                }
                storage.savePromptFiles(promptFiles)
                filesAdapter.notifyDataSetChanged()
                refreshHud()
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun exportCurrentChat() {
        val md = messages.joinToString("\n\n") { "### ${it.sender}\n${it.text}" }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "AMAN_${currentRoom.label}_EXPORT.md")
            putExtra(Intent.EXTRA_TEXT, md)
        }
        startActivity(Intent.createChooser(intent, "Export Chat"))
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("en", "IN")
            ttsReady = true
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
