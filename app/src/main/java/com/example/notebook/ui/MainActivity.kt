package com.example.notebook.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView // 如果你有搜索栏
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.notebook.data.Note
import com.example.notebook.data.NoteDatabase
import com.example.notebook.databinding.ActivityMainBinding
import com.example.notebook.ui.adapter.NoteAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: NoteAdapter
    // 维护两份列表：一份是所有数据，一份是展示数据（用于搜索筛选）
    private val allNotes = mutableListOf<Note>()
    private val displayNotes = mutableListOf<Note>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupListeners()
    }

    override fun onResume() {
        super.onResume()
        loadNotes() // 每次回到主页都刷新数据
    }

    private fun setupRecyclerView() {
        // 初始化 Adapter，点击跳转到详情
        adapter = NoteAdapter(
            notes = displayNotes,
            onClick = { note ->
                // 点击跳转详情
                val intent = Intent(this, NoteDetailActivity::class.java)
                intent.putExtra("note_id", note.id)
                startActivity(intent)
            },
            onLongClick = { note ->
                // 长按弹出删除确认框
                showDeleteDialog(note)
            }
        )

        binding.rvNotes.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = this@MainActivity.adapter
            // addItemDecoration(SpaceItemDecoration(16))
        }
    }
    private fun showDeleteDialog(note: Note) {
        AlertDialog.Builder(this)
            .setTitle("删除笔记")
            .setMessage("确定要删除 \"${note.title}\" 吗？此操作无法撤销。")
            .setPositiveButton("删除") { dialog, _ ->
                deleteNote(note) // 执行删除
                dialog.dismiss()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    // 新增：执行数据库删除和列表刷新
    private fun deleteNote(note: Note) {
        lifecycleScope.launch {
            // 1. 从数据库删除
            withContext(Dispatchers.IO) {
                NoteDatabase.getInstance(this@MainActivity).noteDao().delete(note)
            }

            // 2. 从内存列表中移除
            allNotes.remove(note)
            displayNotes.remove(note)

            // 3. 刷新界面
            adapter.notifyDataSetChanged()

            // 4. 更新空状态显示 (如果你之前加了 updateEmptyState 方法)
            // updateEmptyState()

            Toast.makeText(this@MainActivity, "删除成功", Toast.LENGTH_SHORT).show()
        }
    }
    private fun setupListeners() {
        binding.fabAddNote.setOnClickListener {
            val intent = Intent(this, NoteDetailActivity::class.java)
            startActivity(intent)
        }


        binding.svSearch.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean = false

            override fun onQueryTextChange(newText: String?): Boolean {
                filterNotes(newText)
                return true
            }
        })
    }

    private fun loadNotes() {
        lifecycleScope.launch {
            // 在 IO 线程读取数据库
            val notesFromDb = withContext(Dispatchers.IO) {
                NoteDatabase.getInstance(this@MainActivity).noteDao().getAll()
            }

            // 更新内存数据
            allNotes.clear()
            allNotes.addAll(notesFromDb)

            // 默认显示所有
            filterNotes(null)
        }
    }

    // 搜索/筛选逻辑
    private fun filterNotes(query: String?) {
        displayNotes.clear()
        if (query.isNullOrEmpty()) {
            displayNotes.addAll(allNotes)
        } else {
            val lowerQuery = query.lowercase()
            displayNotes.addAll(allNotes.filter {
                it.title.lowercase().contains(lowerQuery) ||
                        it.content.lowercase().contains(lowerQuery)
            })
        }

        adapter.notifyDataSetChanged()
        updateEmptyState()
    }

    // 处理“空状态”显示
    private fun updateEmptyState() {
        if (displayNotes.isEmpty()) {
            binding.rvNotes.visibility = View.GONE
        } else {
            binding.rvNotes.visibility = View.VISIBLE

        }
    }
}