package com.example.notebook.ui.adapter

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.notebook.data.Note
import com.example.notebook.databinding.ItemNoteBinding
import java.io.File

class NoteAdapter(
    private val notes: MutableList<Note>,
    private val onClick: (Note) -> Unit,
    private val onLongClick: (Note) -> Unit
) : RecyclerView.Adapter<NoteAdapter.NoteViewHolder>() {

    inner class NoteViewHolder(val binding: ItemNoteBinding) :

        RecyclerView.ViewHolder(binding.root) {

        fun bind(note: Note) {
            // 1. 设置文本
            binding.tvTitle.text = note.title
            binding.tvContent.text = note.content

            // 2. 安全加载图片 (修复闪退的关键部分)
            if (note.imagePath.isNullOrEmpty()) {
                binding.ivImage.visibility = View.GONE
            } else {
                binding.ivImage.visibility = View.VISIBLE
                try {
                    val uri = Uri.parse(note.imagePath)
                    // 判断是否是本地文件路径（修复后的逻辑）还是旧的 Content URI
                    // 建议使用 Glide 加载，如果没有引入 Glide，使用下面的原生方法：
                    binding.ivImage.setImageURI(uri)
                } catch (e: Exception) {
                    // 如果发生 SecurityException 或文件找不到，捕获异常防止 APP 崩溃
                    e.printStackTrace()
                    // 加载失败时隐藏图片，或者显示一张默认的错误图
                    binding.ivImage.visibility = View.GONE
                    // binding.ivImage.setImageResource(R.drawable.ic_error) // 可选
                }
            }

            // 3. 设置视频图标可见性
            // 假设你的 Note 实体类里有 videoPath 字段，如果没有请删除这段
            if (!note.videoPath.isNullOrEmpty()) {
                binding.ivVideo.visibility = View.VISIBLE
            } else {
                binding.ivVideo.visibility = View.GONE
            }

            // 4. 设置音频图标可见性
            // 假设你的 Note 实体类里有 audioPath 字段，如果没有请删除这段
            if (!note.audioPath.isNullOrEmpty()) {
                binding.ivAudio.visibility = View.VISIBLE
            } else {
                binding.ivAudio.visibility = View.GONE
            }

            // 5. 点击跳转
            binding.root.setOnClickListener { onClick(note) }
            // 6. 设置长按事件
            binding.root.setOnLongClickListener {
                onLongClick(note) // 触发回调
                true // 返回 true 表示事件已被消费，不会再触发普通点击
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NoteViewHolder {
        // 加载 Item 布局
        val binding = ItemNoteBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return NoteViewHolder(binding)
    }

    override fun onBindViewHolder(holder: NoteViewHolder, position: Int) {
        holder.bind(notes[position])
    }

    override fun getItemCount(): Int = notes.size
}