package com.jetbrains.kmpapp

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.video.VideoCapture
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.max
import kotlin.math.min
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors

@Composable
actual fun CameraView() {
    val context = LocalContext.current
    val lifeCycleOwner = LocalLifecycleOwner.current

    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val previewView = remember { PreviewView(context) }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize(),
        update = {
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build()
            preview.setSurfaceProvider(previewView.surfaceProvider)
            val cameraSelector =
                CameraSelector.Builder().requireLensFacing(CameraSelector.LENS_FACING_BACK)
                    .build()
            cameraProvider.bindToLifecycle(lifeCycleOwner, cameraSelector, preview)
        })
}

@Composable
actual fun EnhancedCameraView(
    onPhotoTaken: (Boolean, String) -> Unit,
    onVideoRecorded: (Boolean, String, String?) -> Unit,
    onRecordingStarted: () -> Unit,
    onRecordingStopped: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    
    var isRecording by remember { mutableStateOf(false) }
    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var zoomRatio by remember { mutableStateOf(1f) }
    var flashMode by remember { mutableStateOf(ImageCapture.FLASH_MODE_OFF) }
    var recordingStartTime by remember { mutableStateOf(0L) }
    var recordingDuration by remember { mutableStateOf(0L) }
    
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val previewView = remember { PreviewView(context) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    
    // 监听变焦变化
    LaunchedEffect(zoomRatio) {
        camera?.cameraControl?.setZoomRatio(zoomRatio)
    }
    
    // 录像时长计时器
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingStartTime = System.currentTimeMillis()
            while (isRecording) {
                recordingDuration = System.currentTimeMillis() - recordingStartTime
                kotlinx.coroutines.delay(100) // 每100ms更新一次
            }
        } else {
            recordingDuration = 0L
        }
    }

    DisposableEffect(lensFacing, flashMode) {
        val cameraProvider = cameraProviderFuture.get()
        
        // 解绑所有用例
        cameraProvider.unbindAll()
        
        Log.d("CameraView", "重新配置相机")
        
        // 创建预览用例
        val preview = Preview.Builder()
            .setTargetAspectRatio(AspectRatio.RATIO_16_9)
            .build()
        preview.setSurfaceProvider(previewView.surfaceProvider)
        
        // 创建图像捕获用例
        imageCapture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setTargetAspectRatio(AspectRatio.RATIO_16_9)
            .setFlashMode(flashMode)
            .build()
        
        // 创建视频捕获用例
        val recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.from(Quality.HD))
            .build()
        videoCapture = VideoCapture.withOutput(recorder)
        
        try {
            // 创建相机选择器
            val cameraSelector = CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build()
            
            // 统一绑定所有用例
            val useCases = mutableListOf<UseCase>().apply {
                add(preview)
                add(imageCapture!!)
                videoCapture?.let { add(it) }
            }
            
            camera = cameraProvider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                *useCases.toTypedArray()
            )
            
            Log.d("CameraView", "所有用例绑定成功")
            
            // 设置变焦
            camera?.cameraControl?.setZoomRatio(zoomRatio)
            
        } catch (exc: Exception) {
            Log.e("CameraView", "相机绑定失败", exc)
        }
        
        onDispose {
            cameraExecutor.shutdown()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 相机预览 - 添加缩放手势支持
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            val newZoom = zoomRatio * zoom
                            zoomRatio = max(1f, min(10f, newZoom))
                        }
                    }
            )
        }
        
        // 变焦信息显示（仅在变焦时显示）
        if (zoomRatio > 1.1f) {
            Card(
                backgroundColor = Color.Black.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp)
            ) {
                Text(
                    text = "%.1fx".format(zoomRatio),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    fontSize = 14.sp
                )
            }
        }
        
        // 底部控制按钮
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(32.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 闪光灯按钮
            FloatingActionButton(
                onClick = {
                    flashMode = when (flashMode) {
                        ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
                        ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
                        else -> ImageCapture.FLASH_MODE_OFF
                    }
                },
                modifier = Modifier.size(48.dp),
                backgroundColor = Color.White.copy(alpha = 0.8f)
            ) {
                Text(
                    when (flashMode) {
                        ImageCapture.FLASH_MODE_ON -> "⚡"
                        ImageCapture.FLASH_MODE_AUTO -> "🔆"
                        else -> "🌙"
                    },
                    fontSize = 20.sp,
                    color = Color.Black
                )
            }
            
            // 拍照按钮
            FloatingActionButton(
                onClick = {
                    takePhoto(context, imageCapture, onPhotoTaken)
                },
                modifier = Modifier.size(72.dp),
                backgroundColor = Color.White
            ) {
                Text("📷", fontSize = 28.sp)
            }

            // 录像按钮
            FloatingActionButton(
                onClick = {
                    if (isRecording) {
                        stopRecording(recording, onVideoRecorded, onRecordingStopped) {
                            isRecording = false
                            recording = null
                        }
                    } else {
                        if (videoCapture != null) {
                            startRecording(context, videoCapture, onRecordingStarted) { newRecording ->
                                isRecording = true
                                recording = newRecording
                            }
                        } else {
                            onVideoRecorded(false, "录像功能不可用", null)
                        }
                    }
                },
                modifier = Modifier.size(64.dp),
                backgroundColor = if (isRecording) Color.Red else if (videoCapture != null) Color.White else Color.Gray
            ) {
                Text(
                    if (isRecording) "⏹️" else "🎥",
                    fontSize = 24.sp,
                    color = if (isRecording) Color.White else Color.Black
                )
            }

            // 切换摄像头按钮
            FloatingActionButton(
                onClick = {
                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                        CameraSelector.LENS_FACING_FRONT
                    } else {
                        CameraSelector.LENS_FACING_BACK
                    }
                },
                modifier = Modifier.size(48.dp),
                backgroundColor = Color.White.copy(alpha = 0.8f)
            ) {
                Text("🔄", fontSize = 20.sp, color = Color.Black)
            }
        }
        
        // 录像时长显示
        if (isRecording) {
            Card(
                backgroundColor = Color.Red.copy(alpha = 0.8f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 录像指示灯
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Color.White, androidx.compose.foundation.shape.CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatRecordingTime(recordingDuration),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun takePhoto(
    context: Context,
    imageCapture: ImageCapture?,
    onPhotoTaken: (Boolean, String) -> Unit
) {
    val imageCapture = imageCapture ?: return

    // 创建更友好的文件名 - 类似系统相机
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
        .format(System.currentTimeMillis())
    val name = "IMG_${timestamp}"
    
    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ 使用相对路径
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Camera")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        // 添加更多元数据
        put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
        put(MediaStore.Images.Media.DATE_ADDED, System.currentTimeMillis() / 1000)
        put(MediaStore.Images.Media.DATE_MODIFIED, System.currentTimeMillis() / 1000)
    }

    // 创建输出选项对象，包含文件 + 元数据
    val outputOptions = ImageCapture.OutputFileOptions.Builder(
        context.contentResolver,
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        contentValues
    ).build()

    // 设置图像捕获监听器，在照片拍摄后触发
    imageCapture.takePicture(
        outputOptions,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onError(exception: ImageCaptureException) {
                Log.e("CameraView", "拍照失败: ${exception.message}", exception)
                onPhotoTaken(false, "拍照失败: ${exception.message}")
            }

            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                // 如果是Android 10+，需要清除pending状态
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    output.savedUri?.let { uri ->
                        val updateValues = ContentValues().apply {
                            put(MediaStore.Images.Media.IS_PENDING, 0)
                        }
                        context.contentResolver.update(uri, updateValues, null, null)
                    }
                }
                
                Log.d("CameraView", "拍照成功: ${output.savedUri}")
                onPhotoTaken(true, "照片已保存到相册")
            }
        }
    )
}

private fun startRecording(
    context: Context,
    videoCapture: VideoCapture<Recorder>?,
    onRecordingStarted: () -> Unit,
    onRecordingCreated: (Recording) -> Unit
) {
    val videoCapture = videoCapture ?: return

    // 创建更友好的视频文件名 - 类似系统相机
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
        .format(System.currentTimeMillis())
    val name = "VID_${timestamp}"
    
    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ 使用相对路径
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Camera")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        // 添加更多元数据
        put(MediaStore.Video.Media.DATE_TAKEN, System.currentTimeMillis())
        put(MediaStore.Video.Media.DATE_ADDED, System.currentTimeMillis() / 1000)
        put(MediaStore.Video.Media.DATE_MODIFIED, System.currentTimeMillis() / 1000)
    }

    val mediaStoreOutputOptions = MediaStoreOutputOptions
        .Builder(context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        .setContentValues(contentValues)
        .build()

    val recording = videoCapture.output
        .prepareRecording(context, mediaStoreOutputOptions)
        .apply {
            if (PermissionChecker.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PermissionChecker.PERMISSION_GRANTED) {
                withAudioEnabled()
            }
        }
        .start(ContextCompat.getMainExecutor(context)) { recordEvent ->
            when (recordEvent) {
                is VideoRecordEvent.Start -> {
                    Log.d("CameraView", "开始录像")
                    onRecordingStarted()
                }
                is VideoRecordEvent.Finalize -> {
                    // 如果是Android 10+，需要清除pending状态
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        recordEvent.outputResults.outputUri?.let { uri ->
                            val updateValues = ContentValues().apply {
                                put(MediaStore.Video.Media.IS_PENDING, 0)
                            }
                            context.contentResolver.update(uri, updateValues, null, null)
                        }
                    }
                    
                    if (!recordEvent.hasError()) {
                        Log.d("CameraView", "录像成功: ${recordEvent.outputResults.outputUri}")
                    } else {
                        Log.e("CameraView", "录像失败: ${recordEvent.error}")
                    }
                }
            }
        }
    
    onRecordingCreated(recording)
}

private fun stopRecording(
    recording: Recording?,
    onVideoRecorded: (Boolean, String, String?) -> Unit,
    onRecordingStopped: () -> Unit,
    onRecordingCleared: () -> Unit
) {
    recording?.stop()
    onRecordingStopped()
    onRecordingCleared()
    onVideoRecorded(true, "视频已保存到相册", null)
}

/**
 * 格式化录像时长显示
 */
private fun formatRecordingTime(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%02d:%02d", minutes, seconds)
}