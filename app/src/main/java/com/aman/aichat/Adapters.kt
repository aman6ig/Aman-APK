package com.aman.aichat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView

class ChatAdapter(
    private val items: List<ChatMessage>,
    private val onCopy: (ChatMessage) -> Unit,
    private val onRemember: (ChatMessage) -> Unit,
    private val onSpeak: (ChatMessage) -> Unit
) : RecyclerView.Adapter<ChatAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val root: LinearLayout = v.findViewById(R.id.msgRoot)
        val tvSender: TextView = v.findViewById(R.id.tvSender)
        val tvMeta: TextView = v.findViewById(R.id.tvMeta)
        val tvMessage: TextView = v.findViewById(R.id.tvMessage)
        val tvCopy: TextView = v.findViewById(R.id.tvCopyMsg)
        val tvRemember: TextView = v.findViewById(R.id.tvRememberMsg)
        val tvSpeak: TextView = v.findViewById(R.id.tvSpeakMsg)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_chat_message, parent, false)
        return VH(v)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val msg = items[position]
        val ctx = holder.itemView.context
        holder.tvSender.text = msg.sender
        holder.tvMeta.text = msg.meta
        holder.tvMessage.text = msg.text

        when {
            msg.isUser -> {
                holder.root.setBackgroundResource(R.drawable.bg_msg_user)
                holder.tvSender.setTextColor(ContextCompat.getColor(ctx, R.color.neon_green))
            }
            msg.tag == "ALPHA" -> {
                holder.root.setBackgroundResource(R.drawable.bg_msg_alpha)
                holder.tvSender.setTextColor(ContextCompat.getColor(ctx, R.color.neon_cyan))
            }
            msg.tag == "BETA" -> {
                holder.root.setBackgroundResource(R.drawable.bg_msg_beta)
                holder.tvSender.setTextColor(ContextCompat.getColor(ctx, R.color.neon_pink))
            }
            else -> {
                holder.root.setBackgroundResource(R.drawable.bg_msg_ai)
                holder.tvSender.setTextColor(ContextCompat.getColor(ctx, R.color.neon_cyan))
            }
        }

        holder.tvCopy.setOnClickListener { onCopy(msg) }
        holder.tvRemember.setOnClickListener { onRemember(msg) }
        holder.tvSpeak.setOnClickListener { onSpeak(msg) }
    }
}

class PromptFileAdapter(
    private val items: List<PromptFile>,
    private val getActiveId: () -> String?,
    private val onAttach: (PromptFile) -> Unit,
    private val onEdit: (PromptFile) -> Unit,
    private val onDelete: (PromptFile) -> Unit
) : RecyclerView.Adapter<PromptFileAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvName: TextView = v.findViewById(R.id.tvFileName)
        val tvBadge: TextView = v.findViewById(R.id.tvFileActiveBadge)
        val tvPreview: TextView = v.findViewById(R.id.tvFilePreview)
        val btnAttach: Button = v.findViewById(R.id.btnAttachFile)
        val btnEdit: Button = v.findViewById(R.id.btnEditFile)
        val btnDelete: Button = v.findViewById(R.id.btnDeleteFile)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_prompt_file, parent, false)
        return VH(v)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val file = items[position]
        val isActive = file.id == getActiveId()
        holder.tvName.text = file.name
        holder.tvPreview.text = file.content
        holder.tvBadge.visibility = if (isActive) View.VISIBLE else View.GONE
        holder.btnAttach.text = if (isActive) "DETACH" else "ATTACH"
        holder.btnAttach.setOnClickListener { onAttach(file) }
        holder.btnEdit.setOnClickListener { onEdit(file) }
        holder.btnDelete.setOnClickListener { onDelete(file) }
    }
}

class MemoryAdapter(
    private val items: List<MemoryItem>,
    private val onToggle: (MemoryItem, Boolean) -> Unit,
    private val onDelete: (MemoryItem) -> Unit
) : RecyclerView.Adapter<MemoryAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val cb: CheckBox = v.findViewById(R.id.cbMemoryEnabled)
        val tvFact: TextView = v.findViewById(R.id.tvMemoryFact)
        val tvDel: TextView = v.findViewById(R.id.tvDeleteMemory)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_memory, parent, false)
        return VH(v)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.cb.setOnCheckedChangeListener(null)
        holder.cb.isChecked = item.enabled
        holder.tvFact.text = item.fact
        holder.cb.setOnCheckedChangeListener { _, checked -> onToggle(item, checked) }
        holder.tvDel.setOnClickListener { onDelete(item) }
    }
}
