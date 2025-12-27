package com.example.notebook.ui

import android.Manifest
import android.app.Dialog
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.MediaController
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.example.notebook.R
import com.example.notebook.data.Note
import com.example.notebook.data.NoteDatabase
import com.example.notebook.databinding.ActivityNoteDetailBinding
import com.example.notebook.utils.copyUriToInternalStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class NoteDetailActivity : AppCompatActivity() {

    // ====================================================================================
    // 1. 变量定义区
    // ====================================================================================
    private lateinit var binding: ActivityNoteDetailBinding
    private var noteId: Long? = null
    private var note: Note? = null

    // 媒体路径 (存储本地文件的绝对路径)
    private var currentImagePath: String? = null
    private var currentVideoPath: String? = null

    // 音频相关对象
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var audioFile: File? = null
    private var isPlayingAudio = false
    private var isUserSeeking = false

    // 拍照/录像临时变量
    private var tempCameraUri: Uri? = null
    private var tempCameraFilePath: String? = null

    // 进度条更新 Handler
    private val handler = Handler(Looper.getMainLooper())
    private val updateSeekBarRunnable = object : Runnable {
        override fun run() {
            player?.let { mp ->
                if (mp.isPlaying && !isUserSeeking) {
                    binding.sbAudioProgress.progress = mp.currentPosition
                    updateTimeLabel(mp.currentPosition, mp.duration)
                }
                handler.postDelayed(this, 100)
            }
        }
    }

    // ====================================================================================
    // 2. Activity Result Launchers (回调处理)
    // ====================================================================================

    // 图片选择回调
    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { processSelectedMedia(it, isVideo = false, isAudio = false) }
    }

    // 视频选择回调
    private val pickVideoLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { processSelectedMedia(it, isVideo = true, isAudio = false) }
    }

    // 音频选择回调
    private val pickAudioLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { processSelectedMedia(it, isVideo = false, isAudio = true) }
    }

    // 拍照回调
    private val takePhotoLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { isSuccess ->
        if (isSuccess && tempCameraFilePath != null) {
            currentImagePath = tempCameraFilePath
            binding.ivPhoto.setImageURI(tempCameraUri)
            binding.ivPhoto.visibility = View.VISIBLE
        }
    }

    // 录像回调
    private val takeVideoLauncher = registerForActivityResult(ActivityResultContracts.CaptureVideo()) { isSuccess ->
        if (isSuccess && tempCameraFilePath != null) {
            currentVideoPath = tempCameraFilePath
            binding.vvVideo.setVideoURI(tempCameraUri)
            binding.vvVideo.visibility = View.VISIBLE
            binding.vvVideo.start()
        }
    }

    // 权限请求回调
    private val requestCameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) Toast.makeText(this, "权限已获取，请重试", Toast.LENGTH_SHORT).show()
        else Toast.makeText(this, "需要相机权限", Toast.LENGTH_SHORT).show()
    }

    private val requestAudioPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) startRecording()
        else Toast.makeText(this, "需要录音权限", Toast.LENGTH_SHORT).show()
    }

    // ====================================================================================
    // 3. 生命周期方法
    // ====================================================================================
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNoteDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initActionBar()
        initViews()
        initListeners()
        loadNoteData()
    }

    override fun onDestroy() {
        super.onDestroy()
        // 释放资源，防止内存泄漏
        recorder?.release()
        player?.release()
        binding.vvVideo.stopPlayback()
        handler.removeCallbacksAndMessages(null) // 停止进度条更新
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    // ====================================================================================
    // 4. 初始化相关方法
    // ====================================================================================
    private fun initActionBar() {
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            title = "编辑笔记"
        }
    }

    private fun initViews() {
        // 初始隐藏所有媒体控件
        binding.ivPhoto.visibility = View.GONE
        binding.vvVideo.visibility = View.GONE
        binding.btnPlayAudio.visibility = View.GONE
        binding.sbAudioProgress.visibility = View.GONE
        binding.tvAudioTime.visibility = View.GONE

        // 配置视频控制器
        val mediaController = MediaController(this)
        binding.vvVideo.setMediaController(mediaController)
        mediaController.setAnchorView(binding.vvVideo)
    }

    private fun initListeners() {
        // 返回按钮
        binding.ivBack.setOnClickListener { finish() }

        // 保存按钮
        binding.btnSave.setOnClickListener { saveNote() }

        // --- 图片交互 ---
        binding.btnAddImage.setOnClickListener {
            showMediaSelectDialog("添加图片",
                onCamera = { checkCameraPermissionAndLaunch(isPhoto = true) },
                onGallery = { pickImageLauncher.launch("image/*") }
            )
        }
        binding.ivPhoto.setOnClickListener { currentImagePath?.let { showFullImageDialog(it) } }
        binding.ivPhoto.setOnLongClickListener {
            showDeleteConfirmDialog("图片") {
                currentImagePath = null
                binding.ivPhoto.setImageURI(null)
                binding.ivPhoto.visibility = View.GONE
            }
            true
        }

        // --- 视频交互 ---
        binding.btnAddVideo.setOnClickListener {
            showMediaSelectDialog("添加视频",
                onCamera = { checkCameraPermissionAndLaunch(isPhoto = false) },
                onGallery = { pickVideoLauncher.launch("video/*") }
            )
        }
        binding.vvVideo.setOnClickListener {
            if (isPlayingAudio) { stopAudio() }
            binding.vvVideo.start()
        }
        binding.vvVideo.setOnLongClickListener {
            showDeleteConfirmDialog("视频") {
                currentVideoPath = null
                binding.vvVideo.stopPlayback()
                binding.vvVideo.visibility = View.GONE
            }
            true
        }

        // --- 音频/录音交互 ---
        binding.btnRecordAudio.setOnClickListener {
            if (recorder != null) {
                stopRecording()
            } else {
                showAudioSelectDialog()
            }
        }
        binding.btnPlayAudio.setOnClickListener { toggleAudioPlayback() }
        binding.btnPlayAudio.setOnLongClickListener {
            showDeleteConfirmDialog("录音") {
                stopAudio()
                audioFile = null
                binding.btnPlayAudio.visibility = View.GONE
                updateSeekBarVisibility(false) // 隐藏进度条
            }
            true
        }

        // --- 进度条拖动 ---
        binding.sbAudioProgress.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    player?.let { updateTimeLabel(progress, it.duration) }
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = true
            }
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                seekBar?.let {
                    player?.seekTo(it.progress)
                }
                isUserSeeking = false
            }
        })
    }

    private fun loadNoteData() {
        noteId = intent.getLongExtra("note_id", -1L).takeIf { it != -1L }
        noteId?.let { id ->
            lifecycleScope.launch {
                note = withContext(Dispatchers.IO) {
                    NoteDatabase.getInstance(this@NoteDetailActivity).noteDao().getById(id)
                }
                note?.let { n ->
                    binding.etTitle.setText(n.title)
                    binding.etContent.setText(n.content)

                    // 恢复图片
                    n.imagePath?.let { path ->
                        currentImagePath = path
                        if (File(path).exists()) {
                            binding.ivPhoto.setImageURI(Uri.fromFile(File(path)))
                            binding.ivPhoto.visibility = View.VISIBLE
                        }
                    }
                    // 恢复视频
                    n.videoPath?.let { path ->
                        currentVideoPath = path
                        if (File(path).exists()) {
                            binding.vvVideo.setVideoURI(Uri.fromFile(File(path)))
                            binding.vvVideo.visibility = View.VISIBLE
                        }
                    }
                    // 恢复音频
                    n.audioPath?.let { path ->
                        val file = File(path)
                        if (file.exists()) {
                            audioFile = file
                            binding.btnPlayAudio.visibility = View.VISIBLE
                            updateSeekBarVisibility(true) // 显示进度条
                        }
                    }
                }
            }
        }
    }

    // ====================================================================================
    // 5. 媒体处理逻辑 (复制、拍照、录音、播放)
    // ====================================================================================

    // 统一处理从相册/文件管理器选择的媒体文件
    private fun processSelectedMedia(uri: Uri, isVideo: Boolean, isAudio: Boolean) {
        lifecycleScope.launch {
            val localPath = withContext(Dispatchers.IO) {
                copyUriToInternalStorage(this@NoteDetailActivity, uri)
            }
            if (localPath != null) {
                when {
                    isAudio -> {
                        audioFile = File(localPath)
                        stopRecording()
                        stopAudio()
                        binding.vvVideo.stopPlayback()
                        stopAudio() // 重置音频状态
                        binding.btnPlayAudio.visibility = View.VISIBLE
                        updateSeekBarVisibility(true) // 显示进度条
                        Toast.makeText(this@NoteDetailActivity, "音频导入成功", Toast.LENGTH_SHORT).show()
                    }
                    isVideo -> {
                        currentVideoPath = localPath
                        stopAudio()
                        binding.vvVideo.setVideoURI(uri)
                        binding.vvVideo.visibility = View.VISIBLE
                        binding.vvVideo.start()
                    }
                    else -> { // Image
                        currentImagePath = localPath
                        binding.ivPhoto.setImageURI(uri)
                        binding.ivPhoto.visibility = View.VISIBLE
                    }
                }
            } else {
                Toast.makeText(this@NoteDetailActivity, "文件加载失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 准备文件并启动相机/摄像机
    private fun prepareFileAndLaunchCamera(isPhoto: Boolean) {
        try {
            val fileName = if (isPhoto) "img_${System.currentTimeMillis()}.jpg" else "vid_${System.currentTimeMillis()}.mp4"
            val file = File(filesDir, fileName)
            // ⚠️注意：applicationContext.packageName 自动获取包名，防止硬编码出错
            val uri = FileProvider.getUriForFile(this, "${applicationContext.packageName}.fileprovider", file)

            tempCameraUri = uri
            tempCameraFilePath = file.absolutePath

            if (isPhoto) takePhotoLauncher.launch(uri) else takeVideoLauncher.launch(uri)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "启动失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // 开始录音
    private fun startRecording() {
        try {
            val file = File(filesDir, "audio_${System.currentTimeMillis()}.3gp")
            recorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            audioFile = file
            binding.btnRecordAudio.text = "停止录音"
            Toast.makeText(this, "开始录音", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "录音失败，请检查权限", Toast.LENGTH_SHORT).show()
        }
    }

    // 停止录音
    private fun stopRecording() {
        try {
            recorder?.stop()
        } catch (e: Exception) {
            // 录音时间太短可能导致崩溃，忽略
        } finally {
            recorder?.release()
            recorder = null
        }
        binding.btnRecordAudio.text = "录音"

        // 录音成功后
        if (audioFile != null && audioFile!!.exists()) {
            binding.btnPlayAudio.visibility = View.VISIBLE
            updateSeekBarVisibility(true) // 显示进度条
            Toast.makeText(this, "录音完成", Toast.LENGTH_SHORT).show()
        }
    }

    // 切换音频播放状态
    private fun toggleAudioPlayback() {
        audioFile?.let { file ->
            if (!file.exists()) {
                Toast.makeText(this, "文件不存在", Toast.LENGTH_SHORT).show()
                return
            }
            if (isPlayingAudio) stopAudio() else playAudio(file)
        }
    }

    // 播放音频
    // 播放音频
    private fun playAudio(file: File) {
        if (binding.vvVideo.isPlaying) {
            binding.vvVideo.stopPlayback()
        }
        binding.vvVideo.suspend()

        try {
            player?.release()
            player = MediaPlayer().apply {
                setDataSource(file.path)

                setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .build()
                )

                prepare()
                binding.sbAudioProgress.max = this.duration
                start()
                setOnCompletionListener { stopAudio() }
            }

            isPlayingAudio = true
            binding.btnPlayAudio.text = "停止播放"
            binding.btnPlayAudio.setCompoundDrawablesWithIntrinsicBounds(android.R.drawable.ic_media_pause, 0, 0, 0)

            handler.post(updateSeekBarRunnable)
        } catch (e: Exception) {
            e.printStackTrace() // 打印错误日志以便调试
            Toast.makeText(this, "播放失败", Toast.LENGTH_SHORT).show()
            stopAudio()
        }
    }

    // 停止音频
    private fun stopAudio() {
        try {
            player?.stop()
            player?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        player = null
        isPlayingAudio = false

        // 停止更新进度条并重置
        handler.removeCallbacks(updateSeekBarRunnable)
        binding.sbAudioProgress.progress = 0
        updateTimeLabel(0, 0)

        binding.btnPlayAudio.text = "播放录音"
        binding.btnPlayAudio.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0)
    }

    // ====================================================================================
    // 6. 辅助方法与权限检查
    // ====================================================================================

    private fun checkCameraPermissionAndLaunch(isPhoto: Boolean) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            prepareFileAndLaunchCamera(isPhoto)
        } else {
            requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun checkAudioPermissionAndRecord() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startRecording()
        } else {
            requestAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // 显示媒体选择弹窗
    private fun showMediaSelectDialog(title: String, onCamera: () -> Unit, onGallery: () -> Unit) {
        val options = arrayOf("拍摄", "从相册选择")
        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(options) { _, which ->
                if (which == 0) onCamera() else onGallery()
            }
            .show()
    }

    // 显示音频选择弹窗
    private fun showAudioSelectDialog() {
        val options = arrayOf("录制新音频", "从文件导入")
        AlertDialog.Builder(this)
            .setTitle("添加音频")
            .setItems(options) { _, which ->
                if (which == 0) checkAudioPermissionAndRecord() else pickAudioLauncher.launch("audio/*")
            }
            .show()
    }

    // 显示全屏大图
    private fun showFullImageDialog(path: String) {
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val fullScreenImageView = ImageView(this).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.FIT_CENTER
            try {
                setImageURI(Uri.parse(path))
            } catch (e: Exception) { e.printStackTrace() }
        }
        fullScreenImageView.setOnClickListener { dialog.dismiss() }
        dialog.setContentView(fullScreenImageView)
        dialog.show()
    }

    // 删除确认弹窗
    private fun showDeleteConfirmDialog(title: String, onConfirm: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle("删除$title")
            .setMessage("确定要移除这个${title}吗？")
            .setPositiveButton("移除") { _, _ ->
                onConfirm()
                Toast.makeText(this, "已移除", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    // 更新进度条和时间文本的可见性
    private fun updateSeekBarVisibility(visible: Boolean) {
        val v = if (visible) View.VISIBLE else View.GONE
        binding.sbAudioProgress.visibility = v
        binding.tvAudioTime.visibility = v
        if (!visible) {
            updateTimeLabel(0, 0)
            binding.sbAudioProgress.progress = 0
        }
    }

    // 更新时间标签文本 (格式 00:00 / 00:00)
    private fun updateTimeLabel(current: Int, total: Int) {
        val currentStr = formatTime(current)
        val totalStr = formatTime(total)
        binding.tvAudioTime.text = "$currentStr / $totalStr"
    }

    // 格式化毫秒为 mm:ss
    private fun formatTime(millis: Int): String {
        val seconds = (millis / 1000) % 60
        val minutes = (millis / (1000 * 60)) % 60
        return String.format("%02d:%02d", minutes, seconds)
    }

    // 保存笔记
    private fun saveNote() {
        val title = binding.etTitle.text.toString()
        val content = binding.etContent.text.toString()

        if (title.isBlank() && content.isBlank()) {
            Toast.makeText(this, "请输入标题或内容", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val db = NoteDatabase.getInstance(this@NoteDetailActivity)
            val newNote = note?.copy(
                title = title,
                content = content,
                imagePath = currentImagePath,
                videoPath = currentVideoPath,
                audioPath = audioFile?.absolutePath
            ) ?: Note(
                title = title,
                content = content,
                imagePath = currentImagePath,
                videoPath = currentVideoPath,
                audioPath = audioFile?.absolutePath
            )

            if (noteId == null) db.noteDao().insert(newNote)
            else db.noteDao().update(newNote)

            withContext(Dispatchers.Main) {
                Toast.makeText(this@NoteDetailActivity, "保存成功", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }
}