package com.example.notebook.utils

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

// 将选中的图片复制到 App 私有目录，并返回本地文件路径
fun copyUriToInternalStorage(context: Context, uri: Uri): String? {
    try {
        // 1. 获取输入流
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null

        // 2. 创建本地文件 (使用 UUID 防止重名)
        val fileName = "img_${UUID.randomUUID()}.jpg"
        val file = File(context.filesDir, fileName)

        // 3. 将输入流写入文件
        val outputStream = FileOutputStream(file)
        inputStream.use { input ->
            outputStream.use { output ->
                input.copyTo(output)
            }
        }

        // 4. 返回绝对路径
        return file.absolutePath
    } catch (e: Exception) {
        e.printStackTrace()
        return null
    }
}