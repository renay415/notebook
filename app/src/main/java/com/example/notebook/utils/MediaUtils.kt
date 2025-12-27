package com.example.notebook.utils

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import java.io.File

object MediaUtils {

    fun recordAudio(file: File): MediaRecorder {
        return MediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(file.absolutePath)
            prepare()
        }
    }

    fun getFilePath(context: Context, name: String, type: String): File {
        val dir = File(context.filesDir, type)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, name)
    }

    // 图片、视频保存可同理，返回 File 对象
}
