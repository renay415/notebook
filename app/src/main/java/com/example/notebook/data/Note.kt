package com.example.notebook.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    var title: String,
    var content: String,
    val imagePath: String? = null, // 存储图片路径
    val videoPath: String? = null, // 存储视频路径
    val audioPath: String? = null  // 存储音频路径
)
